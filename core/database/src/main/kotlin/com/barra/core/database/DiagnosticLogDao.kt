package com.barra.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticLogDao {
    @Insert
    suspend fun insert(entity: DiagnosticLogEntity)

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DiagnosticLogEntity>>

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestampMillis DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<DiagnosticLogEntity>

    @Query("DELETE FROM diagnostic_logs WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}

