package com.barra.core.model

/**
 * Derived altitude and vertical speed from calibrated filtered pressure.
 * [altitudeMeters] is relative to current calibration (sea-level or object zero).
 */
data class AltitudeSample(
    val timestampMillis: Long,
    val altitudeMeters: Double,
    /** Positive upward, m/s. */
    val verticalSpeedMps: Double,
)
