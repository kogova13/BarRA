package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface RopeHistoryRepository {
    fun observePastSessions(): Flow<List<RopeSessionSummary>>
}
