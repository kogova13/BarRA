package com.barra.core.model

/**
 * Pure barometric math; no Android types. Used by repository / use cases.
 */
interface AltitudeCalculator {
    /** Standard atmosphere-style height difference between two pressures (meters). */
    fun relativeAltitudeMeters(referencePressureHpa: Double, currentPressureHpa: Double): Double

    /** Vertical speed from recent altitude samples (m/s); positive = up. */
    fun verticalSpeedMps(samples: List<AltitudeSample>, windowMillis: Long): Double
}
