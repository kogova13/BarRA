package com.barra.core.model

/**
 * Limits how fast the **Baro** branch can follow the median pressure (reduces squeeze / impulse artifacts).
 *
 * @param maxSlopeHpaPerSec Max |ΔP|/Δt on the input fed to the slow Baro IIR (hPa per second).
 * @param stationaryAccelToleranceMps2 Stationary when ‖a‖ is within this margin of 1g: |‖a‖ − 9.81| ≤ tolerance.
 * @param freezeWhenMoving If true, while not stationary the Baro input is **held** at the last clamped value.
 * @param movingSlopeFactor When not frozen, slope is multiplied by this factor while moving (0…1).
 */
data class BaroWeatherInputLimiter(
    val maxSlopeHpaPerSec: Double,
    val stationaryAccelToleranceMps2: Double,
    val freezeWhenMoving: Boolean,
    val movingSlopeFactor: Double,
) {
    companion object {
        val Default = BaroWeatherInputLimiter(
            maxSlopeHpaPerSec = 1.2,
            stationaryAccelToleranceMps2 = 1.45,
            freezeWhenMoving = true,
            movingSlopeFactor = 0.28,
        )
    }
}
