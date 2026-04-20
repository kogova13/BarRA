package com.barra.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RopeBuildingDao {

    @Query("SELECT COUNT(*) FROM buildings")
    suspend fun countBuildings(): Int

    @Query(
        """
        SELECT buildings.*,
            (SELECT COUNT(*) FROM building_markers WHERE buildingId = buildings.id) AS markerCount,
            (SELECT COUNT(*) FROM building_target_floors WHERE buildingId = buildings.id) AS targetFloorCount
        FROM buildings
        ORDER BY buildings.updatedAtMillis DESC
        """,
    )
    fun observeBuildingSummaries(): Flow<List<BuildingSummaryRow>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBuilding(entity: BuildingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuilding(entity: BuildingEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMarkers(entities: List<BuildingMarkerEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTargetFloors(entities: List<BuildingTargetFloorEntity>)

    @Query("DELETE FROM building_markers WHERE buildingId = :buildingId")
    suspend fun deleteMarkersForBuilding(buildingId: String)

    @Query("DELETE FROM building_target_floors WHERE buildingId = :buildingId")
    suspend fun deleteTargetsForBuilding(buildingId: String)

    @Query("DELETE FROM buildings WHERE id = :buildingId")
    suspend fun deleteBuildingById(buildingId: String)

    @Query(
        """
        UPDATE buildings
        SET useCount = useCount + 1,
            lastUsedAtMillis = :usedAtMillis,
            updatedAtMillis = CASE WHEN updatedAtMillis > :usedAtMillis THEN updatedAtMillis ELSE :usedAtMillis END
        WHERE id = :buildingId
        """,
    )
    suspend fun markBuildingUsed(buildingId: String, usedAtMillis: Long)

    @Query("SELECT * FROM buildings WHERE id = :id LIMIT 1")
    suspend fun getBuildingById(id: String): BuildingEntity?

    @Query("SELECT * FROM building_markers WHERE buildingId = :buildingId")
    suspend fun getMarkersForBuilding(buildingId: String): List<BuildingMarkerEntity>

    @Query("SELECT * FROM building_target_floors WHERE buildingId = :buildingId ORDER BY floorNumber ASC")
    suspend fun getTargetFloorsForBuilding(buildingId: String): List<BuildingTargetFloorEntity>

    @Transaction
    suspend fun insertBuildingGraph(
        building: BuildingEntity,
        markers: List<BuildingMarkerEntity>,
        targetFloors: List<BuildingTargetFloorEntity>,
    ) {
        insertBuilding(building)
        if (markers.isNotEmpty()) insertMarkers(markers)
        if (targetFloors.isNotEmpty()) insertTargetFloors(targetFloors)
    }

    @Transaction
    suspend fun replaceBuildingGraph(
        building: BuildingEntity,
        markers: List<BuildingMarkerEntity>,
        targetFloors: List<BuildingTargetFloorEntity>,
    ) {
        val id = building.id
        deleteMarkersForBuilding(id)
        deleteTargetsForBuilding(id)
        upsertBuilding(building)
        if (markers.isNotEmpty()) insertMarkers(markers)
        if (targetFloors.isNotEmpty()) insertTargetFloors(targetFloors)
    }

    @Transaction
    suspend fun deleteBuildingGraph(buildingId: String) {
        deleteMarkersForBuilding(buildingId)
        deleteTargetsForBuilding(buildingId)
        deleteBuildingById(buildingId)
    }
}
