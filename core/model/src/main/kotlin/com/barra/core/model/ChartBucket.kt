package com.barra.core.model

/**
 * One time bucket of pressure / altitude stats (maps to Room `aggregated_data`).
 */
data class ChartBucket(
    val bucketStartMillis: Long,
    val bucketEndMillis: Long,
    val avgPressureHpa: Double,
    val minPressureHpa: Double,
    val maxPressureHpa: Double,
    val avgAltitudeMeters: Double,
    val avgVerticalSpeedMps: Double,
)
