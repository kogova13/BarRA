package com.barra.core.database

import com.barra.core.model.DiagnosticLogEntry
import com.barra.core.model.DiagnosticLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomDiagnosticLogRepository(
    database: BarRaDatabase,
) : DiagnosticLogRepository {
    private val dao = database.diagnosticLogDao()

    override fun observeRecent(limit: Int): Flow<List<DiagnosticLogEntry>> =
        dao.observeRecent(limit).map { rows -> rows.map { it.toModel() } }

    override suspend fun getRecentChronological(limit: Int): List<DiagnosticLogEntry> =
        dao.getRecent(limit).map { it.toModel() }.asReversed()

    override suspend fun insert(entry: DiagnosticLogEntry) {
        dao.insert(entry.toEntity())
    }

    override suspend fun deleteOlderThan(cutoffMillis: Long) {
        dao.deleteOlderThan(cutoffMillis)
    }
}

