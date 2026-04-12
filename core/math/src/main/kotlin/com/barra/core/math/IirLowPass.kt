package com.barra.core.math

/**
 * First-order low-pass (exponential smoothing): y[n] = α·x[n] + (1−α)·y[n−1].
 * α ∈ (0, 1]; higher α tracks input faster.
 */
class IirLowPass(
    alpha: Double,
) {
    init {
        require(alpha in 0.0..1.0) { "alpha must be in [0, 1], was $alpha" }
    }

    private var alpha: Double = alpha
    private var previousOutput: Double? = null

    fun setAlpha(alpha: Double) {
        require(alpha in 0.0..1.0) { "alpha must be in [0, 1], was $alpha" }
        this.alpha = alpha
    }

    fun next(input: Double): Double {
        val y = if (previousOutput == null) {
            input
        } else {
            alpha * input + (1.0 - alpha) * previousOutput!!
        }
        previousOutput = y
        return y
    }

    fun reset() {
        previousOutput = null
    }
}

/** Single step without instance state (for tests / functional pipelines). */
fun iirStep(input: Double, previousOutput: Double?, alpha: Double): Double {
    require(alpha in 0.0..1.0) { "alpha must be in [0, 1], was $alpha" }
    return if (previousOutput == null) {
        input
    } else {
        alpha * input + (1.0 - alpha) * previousOutput
    }
}
