package com.barra.core.model

/**
 * Accelerometer sample. Units: m/s².
 *
 * @param isLinearAcceleration `true` for [android.hardware.Sensor.TYPE_LINEAR_ACCELERATION]
 * (gravity removed); `false` for raw [android.hardware.Sensor.TYPE_ACCELEROMETER].
 */
data class MotionSample(
    val timestampMillis: Long,
    val x: Double,
    val y: Double,
    val z: Double,
    val isLinearAcceleration: Boolean = true,
)
