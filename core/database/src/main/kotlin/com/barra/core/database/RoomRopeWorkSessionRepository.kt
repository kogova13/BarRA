package com.barra.core.database

import com.barra.core.model.RopeWorkSessionListItem
import com.barra.core.model.RopeWorkSessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRopeWorkSessionRepository(
    database: BarRaDatabase,
) : RopeWorkSessionRepository {

    private val dao = database.ropeWorkSessionDao()

    override fun observeRecentSessions(limit: Int): Flow<List<RopeWorkSessionListItem>> =
        dao.observeRecentWithBuildingName(limit).map { rows ->
            rows.map { row ->
                val s = row.session
                RopeWorkSessionListItem(
                    id = s.id,
                    buildingId = s.buildingId,
                    buildingName = row.buildingName,
                    startAtMillis = s.startAtMillis,
                    endAtMillis = s.endAtMillis,
                    durationSec = s.durationSec,
                    ropeLengthM = s.ropeLengthM,
                    ropeReserveM = s.ropeReserveM,
                    startMarkerType = s.startMarkerType,
                    startFloorNumber = s.startFloorNumber,
                    notes = s.notes,
                    descentIndexInDay = s.descentIndexInDay,
                )
            }
        }
}
