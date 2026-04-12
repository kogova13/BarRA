package com.barra.core.database

import com.barra.core.model.RopeHistoryRepository
import com.barra.core.model.RopeSessionSummary
import kotlinx.coroutines.flow.Flow

class RoomRopeHistoryRepository(
    database: BarRaDatabase,
) : RopeHistoryRepository {

    private val dao = database.rawDataDao()

    override fun observePastSessions(): Flow<List<RopeSessionSummary>> = dao.observeRopeSessions()
}
