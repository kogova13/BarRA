package com.barra.core.model

/**
 * One rope recording session derived from [raw_data] rows sharing a non-null [sessionId].
 */
data class RopeSessionSummary(
    val sessionId: String,
    val startMillis: Long,
    val endMillis: Long,
    val sampleCount: Long,
)
