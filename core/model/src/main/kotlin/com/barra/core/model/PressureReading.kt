package com.barra.core.model

/**
 * Raw barometer sample from [BarometerDataSource].
 * [pressureHpa] is station (absolute) pressure in hectopascals.
 */
data class PressureReading(
    val timestampMillis: Long,
    val pressureHpa: Double,
)
