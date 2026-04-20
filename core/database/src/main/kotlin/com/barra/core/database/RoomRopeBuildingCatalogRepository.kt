package com.barra.core.database

import com.barra.core.math.estimateBuildingFloorCount
import com.barra.core.model.RopeBuildingCatalogRepository
import com.barra.core.model.RopeBuildingMarkerType
import com.barra.core.model.RopeBuildingProfile
import com.barra.core.model.RopeBuildingSummary
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRopeBuildingCatalogRepository(
    database: BarRaDatabase,
) : RopeBuildingCatalogRepository {

    private val dao = database.ropeBuildingDao()

    override fun observeSummaries(): Flow<List<RopeBuildingSummary>> =
        dao.observeBuildingSummaries().map { rows ->
            rows.map { row ->
                RopeBuildingSummary(
                    id = row.building.id,
                    name = row.building.name,
                    address = row.building.address,
                    createdAtMillis = row.building.createdAtMillis,
                    updatedAtMillis = row.building.updatedAtMillis,
                    lastUsedAtMillis = row.building.lastUsedAtMillis,
                    useCount = row.building.useCount,
                    hasZeroFloor = row.building.hasZeroFloor,
                    gpsLat = row.building.gpsLat,
                    gpsLon = row.building.gpsLon,
                    estHeightM = row.building.estHeightM,
                    estFloorsCount = row.building.estFloorsCount,
                    markerCount = row.markerCount,
                    targetFloorCount = row.targetFloorCount,
                )
            }
        }

    override suspend fun countBuildings(): Int = dao.countBuildings()

    override suspend fun importLegacyProfilesIfEmpty(profiles: List<RopeBuildingProfile>) {
        if (dao.countBuildings() > 0) return
        val now = System.currentTimeMillis()
        val unique = profiles
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.trim() }
        for (p in unique) {
            val id = UUID.randomUUID().toString()
            val building = buildingEntityForProfile(p, id, now, now, null)
            val markers = markersForProfile(p, id, now)
            val targets = targetEntitiesForProfile(p, id)
            dao.insertBuildingGraph(building, markers, targets)
        }
    }

    override suspend fun profileFromBuildingId(buildingId: String): RopeBuildingProfile? {
        val building = dao.getBuildingById(buildingId) ?: return null
        val markers = dao.getMarkersForBuilding(buildingId)
        val targets = dao.getTargetFloorsForBuilding(buildingId)
        var groundM: Double? = null
        var roofM: Double? = null
        var anchorM: Double? = null
        val floorHeights = linkedMapOf<String, Double>()
        var p1: Double? = null
        var p2: Double? = null
        var p3: Double? = null
        for (m in markers) {
            when (m.markerType) {
                RopeBuildingMarkerType.GROUND.name -> groundM = m.heightM
                RopeBuildingMarkerType.ROOF.name -> roofM = m.heightM
                RopeBuildingMarkerType.START_POINT.name -> anchorM = m.heightM
                RopeBuildingMarkerType.ZERO_FLOOR.name,
                RopeBuildingMarkerType.KNOWN_FLOOR.name,
                -> {
                    val key = m.label ?: m.floorNumber?.toString() ?: continue
                    floorHeights[key] = m.heightM
                }
                RopeBuildingMarkerType.CALIBRATION_POINT.name -> {
                    when (m.label) {
                        "P1" -> p1 = m.heightM
                        "P2" -> p2 = m.heightM
                        "P3" -> p3 = m.heightM
                    }
                }
            }
        }
        val targetNums = targets.map { it.floorNumber }
        val targetFloorKey = targetNums.firstOrNull()?.toString()
        return RopeBuildingProfile(
            name = building.name,
            address = building.address,
            roofM = roofM,
            groundM = groundM,
            floorHeights = floorHeights,
            targetFloorKey = targetFloorKey,
            techFloorKey = null,
            points = listOf(p1, p2, p3),
            anchorM = anchorM,
            alarmEnabled = false,
            alarmStartM = 5f,
            catalogBuildingId = building.id,
            hasZeroFloor = building.hasZeroFloor,
            basementFloorsCount = null,
            targetFloorNumbers = targetNums,
        )
    }

    override suspend fun upsertBuildingFromProfile(
        profile: RopeBuildingProfile,
        gpsLat: Double?,
        gpsLon: Double?,
        gpsAccuracyM: Float?,
        gpsTimestampMillis: Long?,
    ): String {
        require(profile.name.isNotBlank()) { "building name required" }
        val groundResolved = resolveGroundForStorage(profile)
        val normalizedProfile = profile.copy(groundM = groundResolved ?: profile.groundM)
        val now = System.currentTimeMillis()
        val id = profile.catalogBuildingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val existing = dao.getBuildingById(id)
        val createdAt = existing?.createdAtMillis ?: now
        val gpsUpdate = gpsLat != null && gpsLon != null
        val building = buildingEntityForProfile(
            profile = normalizedProfile,
            id = id,
            createdAtMillis = createdAt,
            updatedAtMillis = now,
            existing = existing,
            gpsLat = if (gpsUpdate) gpsLat else null,
            gpsLon = if (gpsUpdate) gpsLon else null,
            gpsAccuracyM = if (gpsUpdate) gpsAccuracyM else null,
            gpsTimestampMillis = if (gpsUpdate) (gpsTimestampMillis ?: now) else null,
            preserveGpsWhenNoUpdate = !gpsUpdate,
        )
        val markers = markersForProfile(normalizedProfile, id, now)
        val targets = targetEntitiesForProfile(normalizedProfile, id)
        dao.replaceBuildingGraph(building, markers, targets)
        return id
    }

    override suspend fun deleteBuilding(buildingId: String) {
        dao.deleteBuildingGraph(buildingId)
    }

    override suspend fun markBuildingUsed(buildingId: String) {
        dao.markBuildingUsed(buildingId = buildingId, usedAtMillis = System.currentTimeMillis())
    }

    private fun resolveGroundForStorage(profile: RopeBuildingProfile): Double? {
        profile.groundM?.let { return it }
        val z = profile.floorHeights["0"] ?: return null
        val basement = profile.basementFloorsCount?.coerceAtLeast(0) ?: 0
        return z - basement * 5.0
    }

    private fun buildingEntityForProfile(
        profile: RopeBuildingProfile,
        id: String,
        createdAtMillis: Long,
        updatedAtMillis: Long,
        existing: BuildingEntity?,
        gpsLat: Double? = null,
        gpsLon: Double? = null,
        gpsAccuracyM: Float? = null,
        gpsTimestampMillis: Long? = null,
        preserveGpsWhenNoUpdate: Boolean = true,
    ): BuildingEntity {
        val estH = if (profile.roofM != null && profile.groundM != null) {
            profile.roofM!! - profile.groundM!!
        } else {
            null
        }
        val estFloors = estimateBuildingFloorCount(profile.groundM, profile.roofM, profile.floorHeights)
        val hasZero = profile.hasZeroFloor || profile.floorHeights.containsKey("0")
        val useGps = !preserveGpsWhenNoUpdate || (gpsLat != null && gpsLon != null)
        return BuildingEntity(
            id = id,
            name = profile.name.trim(),
            address = profile.address?.trim()?.ifBlank { null },
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
            lastUsedAtMillis = existing?.lastUsedAtMillis ?: updatedAtMillis,
            useCount = existing?.useCount ?: 0,
            hasZeroFloor = hasZero,
            estHeightM = estH,
            estFloorsCount = estFloors,
            gpsLat = when {
                useGps && gpsLat != null -> gpsLat
                else -> existing?.gpsLat
            },
            gpsLon = when {
                useGps && gpsLon != null -> gpsLon
                else -> existing?.gpsLon
            },
            gpsAccuracyM = when {
                useGps && gpsLat != null && gpsLon != null -> gpsAccuracyM
                else -> existing?.gpsAccuracyM
            },
            gpsTimestampMillis = when {
                useGps && gpsLat != null && gpsLon != null -> gpsTimestampMillis ?: updatedAtMillis
                else -> existing?.gpsTimestampMillis
            },
        )
    }

    /** Initial import: no existing row, no GPS. */
    private fun buildingEntityForProfile(
        profile: RopeBuildingProfile,
        id: String,
        createdAtMillis: Long,
        updatedAtMillis: Long,
        existing: BuildingEntity?,
    ): BuildingEntity = buildingEntityForProfile(
        profile = profile,
        id = id,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        existing = existing,
        gpsLat = null,
        gpsLon = null,
        gpsAccuracyM = null,
        gpsTimestampMillis = null,
        preserveGpsWhenNoUpdate = true,
    )

    private fun markersForProfile(
        profile: RopeBuildingProfile,
        buildingId: String,
        now: Long,
    ): List<BuildingMarkerEntity> {
        val markers = mutableListOf<BuildingMarkerEntity>()
        fun addMarker(type: RopeBuildingMarkerType, floor: Int?, label: String?, h: Double) {
            markers.add(
                BuildingMarkerEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = buildingId,
                    markerType = type.name,
                    floorNumber = floor,
                    label = label,
                    heightM = h,
                    capturedAtMillis = now,
                    pressureHpaSnapshot = null,
                ),
            )
        }
        profile.groundM?.let { addMarker(RopeBuildingMarkerType.GROUND, null, null, it) }
        profile.roofM?.let { addMarker(RopeBuildingMarkerType.ROOF, null, null, it) }
        profile.anchorM?.let { addMarker(RopeBuildingMarkerType.START_POINT, null, "anchor", it) }
        profile.floorHeights.forEach { (k, v) ->
            val floorNum = k.toIntOrNull()
            val type = if (floorNum == 0) {
                RopeBuildingMarkerType.ZERO_FLOOR
            } else {
                RopeBuildingMarkerType.KNOWN_FLOOR
            }
            addMarker(type, floorNum, k, v)
        }
        profile.points.forEachIndexed { i, pm ->
            if (pm != null) {
                addMarker(RopeBuildingMarkerType.CALIBRATION_POINT, null, "P${i + 1}", pm)
            }
        }
        return markers
    }

    private fun targetEntitiesForProfile(profile: RopeBuildingProfile, buildingId: String): List<BuildingTargetFloorEntity> =
        profile.resolvedTargetFloorNumbers().map { fn ->
            BuildingTargetFloorEntity(buildingId = buildingId, floorNumber = fn)
        }
}
