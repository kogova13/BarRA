package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface RopeWorkSessionRepository {
    fun observeRecentSessions(limit: Int = 80): Flow<List<RopeWorkSessionListItem>>
}
