package com.barra.core.database

import android.content.Context
import com.barra.core.model.LogRecord
import com.barra.core.model.LogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class RoomLogRepository(
    private val database: BarRaDatabase,
    private val context: Context,
) : LogRepository {

    private val dao = database.rawDataDao()

    override fun observeRecentRecords(limit: Int): Flow<List<LogRecord>> =
        dao.observeRecent(limit).map { list -> list.map { it.toLogRecord() } }

    override suspend fun insertBatch(records: List<LogRecord>) {
        if (records.isEmpty()) return
        dao.insertAll(records.map { it.toRawDataEntityForInsert() })
    }

    override suspend fun deleteOlderThan(cutoffMillis: Long) {
        dao.deleteOlderThan(cutoffMillis)
        database.aggregatedDataDao().deleteOlderThan(cutoffMillis)
    }

    override suspend fun databaseSizeBytes(): Long = withContext(Dispatchers.IO) {
        val db = context.getDatabasePath(BarRaDatabase.NAME)
        val wal = File(db.path + "-wal")
        val shm = File(db.path + "-shm")
        var sum = 0L
        if (db.exists()) sum += db.length()
        if (wal.exists()) sum += wal.length()
        if (shm.exists()) sum += shm.length()
        sum
    }

    override suspend fun getRecentRecordsChronological(limit: Int): List<LogRecord> =
        withContext(Dispatchers.IO) {
            dao.getRecentChronological(limit).map { it.toLogRecord() }
        }
}
