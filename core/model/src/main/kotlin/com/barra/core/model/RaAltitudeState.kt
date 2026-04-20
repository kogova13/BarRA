package com.barra.core.model

/**
 * Normalized Rope/RA altitude contract for UI and diagnostics.
 *
 * - [rawAltitudeMeters]: input altitude before Rope/RA post-processing.
 * - [kalmanAltitudeMeters]: altitude after Kalman update.
 * - [outputAltitudeMeters]: final value after freeze gate / stationary clamp.
 */
data class RaAltitudeState(
    val timestampMillis: Long,
    val rawAltitudeMeters: Double,
    val clampedInputAltitudeMeters: Double,
    val kalmanAltitudeMeters: Double,
    val outputAltitudeMeters: Double,
    val outputVerticalSpeedMps: Double,
    val isGradientClamped: Boolean,
    val isSpikeFrozen: Boolean,
    val isWatchdogUnfreeze: Boolean,
    val isStrictRealtime: Boolean,
    val shockSpikeDetected: Boolean,
    val shockStreak: Int,
    val freezeUntilMillis: Long,
    val isRebasing: Boolean,
) {
    fun toAltitudeSample(): AltitudeSample = AltitudeSample(
        timestampMillis = timestampMillis,
        altitudeMeters = outputAltitudeMeters,
        verticalSpeedMps = outputVerticalSpeedMps,
    )
}

