package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface DiagnosticLogRepository {
    fun observeRecent(limit: Int): Flow<List<DiagnosticLogEntry>>
    suspend fun getRecentChronological(limit: Int): List<DiagnosticLogEntry>
    suspend fun insert(entry: DiagnosticLogEntry)
    suspend fun deleteOlderThan(cutoffMillis: Long)
}

