package com.barra.core.model

/**
 * One persisted row for history / export (maps to Room `raw_data` in later stages).
 */
data class LogRecord(
    val id: Long,
    val timestampMillis: Long,
    val pressureHpa: Double,
    val filteredPressureHpa: Double,
    val altitudeMeters: Double,
    val verticalSpeedMps: Double,
    val shockFlag: Boolean,
    val sessionId: String?,
)
