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
