package com.barra.core.math

import com.barra.core.model.AltitudeCalculator
import com.barra.core.model.AltitudeSample

/**
 * Stateless barometric math implementing [AltitudeCalculator].
 */
class DefaultAltitudeCalculator : AltitudeCalculator {

    override fun relativeAltitudeMeters(referencePressureHpa: Double, currentPressureHpa: Double): Double =
        relativeAltitudeMetersBarometric(referencePressureHpa, currentPressureHpa)

    override fun verticalSpeedMps(samples: List<AltitudeSample>, windowMillis: Long): Double {
        if (samples.size < 2 || windowMillis <= 0L) return 0.0
        val last = samples.maxByOrNull { it.timestampMillis } ?: return 0.0
        val windowStart = last.timestampMillis - windowMillis
        val inWindow = samples
            .filter { it.timestampMillis >= windowStart && it.timestampMillis <= last.timestampMillis }
            .sortedBy { it.timestampMillis }
        if (inWindow.size < 2) return 0.0
        val first = inWindow.first()
        val end = inWindow.last()
        val dtSeconds = (end.timestampMillis - first.timestampMillis) / 1000.0
        if (dtSeconds <= 0.0) return 0.0
        return (end.altitudeMeters - first.altitudeMeters) / dtSeconds
    }
}
