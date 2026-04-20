package com.barra.core.repository

import com.barra.core.database.RawDataWriteBuffer
import com.barra.core.database.RopeWorkSessionDao
import com.barra.core.database.RopeWorkSessionEntity
import com.barra.core.model.RopeDescentSessionParams
import com.barra.core.model.RopeSessionController
import com.barra.core.model.RopeWorkStartMarkerType
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MutableRopeSessionController(
    private val rawDataWriteBuffer: RawDataWriteBuffer,
    private val workSessionDao: RopeWorkSessionDao,
) : RopeSessionController {

    private val _activeSessionId = MutableStateFlow<String?>(null)
    override val activeSessionId: Flow<String?> = _activeSessionId.asStateFlow()

    override suspend fun startSession(): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        workSessionDao.insertSession(
            RopeWorkSessionEntity(
                id = id,
                buildingId = null,
                startAtMillis = now,
                endAtMillis = null,
                durationSec = null,
                startMarkerType = RopeWorkStartMarkerType.GROUND.name,
                startFloorNumber = null,
                ropeLengthM = null,
                ropeReserveM = null,
                notes = null,
                descentIndexInDay = null,
            ),
        )
        _activeSessionId.value = id
        return id
    }

    override suspend fun startDescentSession(params: RopeDescentSessionParams): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val dayStart = Instant.ofEpochMilli(now)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val descentIdx = params.buildingId?.let { bid ->
            workSessionDao.countSessionsForBuildingSince(bid, dayStart) + 1
        }
        workSessionDao.insertSession(
            RopeWorkSessionEntity(
                id = id,
                buildingId = params.buildingId,
                startAtMillis = now,
                endAtMillis = null,
                durationSec = null,
                startMarkerType = params.startMarkerType.name,
                startFloorNumber = params.startFloorNumber,
                ropeLengthM = params.ropeLengthM,
                ropeReserveM = params.ropeReserveM,
                notes = params.notes?.trim()?.takeIf { it.isNotEmpty() },
                descentIndexInDay = descentIdx,
            ),
        )
        _activeSessionId.value = id
        return id
    }

    override suspend fun endSession() {
        val id = _activeSessionId.value ?: return
        rawDataWriteBuffer.flush()
        val now = System.currentTimeMillis()
        val row = workSessionDao.getSessionById(id)
        val start = row?.startAtMillis ?: now
        val durSec = ((now - start) / 1000L).toInt().coerceAtLeast(0)
        workSessionDao.markSessionEnded(id, now, durSec)
        _activeSessionId.value = null
    }
}
