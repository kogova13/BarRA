package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface LogRepository {
    fun observeRecentRecords(limit: Int): Flow<List<LogRecord>>
    suspend fun insertBatch(records: List<LogRecord>)
    suspend fun deleteOlderThan(cutoffMillis: Long)
    suspend fun databaseSizeBytes(): Long

    /**
     * Newest [limit] rows by time, returned oldest-first (for CSV / charts).
     */
    suspend fun getRecentRecordsChronological(limit: Int): List<LogRecord>
}
