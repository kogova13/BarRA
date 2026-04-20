package com.barra.core.math

/**
 * True while |a| is at or above [thresholdMps2] (instantaneous spike).
 */
fun isAccelerationSpike(magnitudeMps2: Double, thresholdMps2: Double): Boolean =
    magnitudeMps2 >= thresholdMps2

/**
 * After a spike, keeps reporting [isContaminated] = true until [holdMillis] have passed since the last spike end.
 * Use timestamps from the same clock as sensor events (e.g. [System.currentTimeMillis]).
 */
class ShockContaminationTracker(
    private val thresholdMps2: Double,
    private val holdMillis: Long = 150L,
) {
    private var contaminatedUntilMillis: Long = Long.MIN_VALUE

    /**
     * @param timeMillis event time
     * @param magnitudeMps2 Euclidean norm of acceleration (m/s²)
     * @return whether samples should be treated as shock-contaminated at this time
     */
    fun step(timeMillis: Long, magnitudeMps2: Double): Boolean {
        if (magnitudeMps2 >= thresholdMps2) {
            contaminatedUntilMillis = timeMillis + holdMillis
        }
        return timeMillis <= contaminatedUntilMillis
    }

    fun reset() {
        contaminatedUntilMillis = Long.MIN_VALUE
    }
}

/**
 * Approximate jerk magnitude from acceleration magnitude timeline (m/s^3).
 */
fun jerkFromMagnitude(
    prevMagnitudeMps2: Double?,
    prevTimeMillis: Long?,
    currentMagnitudeMps2: Double,
    currentTimeMillis: Long,
): Double {
    if (prevMagnitudeMps2 == null || prevTimeMillis == null) return 0.0
    val dtSec = (currentTimeMillis - prevTimeMillis).coerceAtLeast(1L) / 1000.0
    return kotlin.math.abs(currentMagnitudeMps2 - prevMagnitudeMps2) / dtSec
}

/**
 * Jerk on linear acceleration along device Z (m/s³) — preferred for tap / screen‑normal shocks.
 */
fun jerkFromLinearZ(
    prevLinearZMps2: Double?,
    prevTimeMillis: Long?,
    currentLinearZMps2: Double,
    currentTimeMillis: Long,
): Double {
    if (prevLinearZMps2 == null || prevTimeMillis == null) return 0.0
    val dtSec = (currentTimeMillis - prevTimeMillis).coerceAtLeast(1L) / 1000.0
    return kotlin.math.abs(currentLinearZMps2 - prevLinearZMps2) / dtSec
}

/**
 * Marks samples contaminated after jerk spikes.
 */
class JerkContaminationTracker(
    private val thresholdMps3: Double,
    private val holdMillis: Long = 500L,
) {
    private var contaminatedUntilMillis: Long = Long.MIN_VALUE

    fun step(timeMillis: Long, jerkMps3: Double): Boolean {
        if (jerkMps3 >= thresholdMps3) {
            contaminatedUntilMillis = timeMillis + holdMillis
        }
        return timeMillis <= contaminatedUntilMillis
    }

    fun reset() {
        contaminatedUntilMillis = Long.MIN_VALUE
    }
}
