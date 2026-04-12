package com.barra.core.model

/**
 * Accelerometer sample (typically including gravity). Units: m/s².
 */
data class MotionSample(
    val timestampMillis: Long,
    val x: Double,
    val y: Double,
    val z: Double,
)
