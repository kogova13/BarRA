package com.barra.core.math

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Second-order Butterworth low-pass (single biquad, RBJ cookbook coefficients).
 * [setSampleRateAndCutoff] should be called when [fsHz] changes (barometer rate varies by mode).
 */
class ButterworthBiquadLowpass2 {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    private var lastFs: Double = 0.0
    private var lastFc: Double = 0.0

    /**
     * @param fsHz sample rate (Hz), from barometer tick spacing
     * @param fcHz −3 dB cutoff (Hz); clamped below Nyquist (doc: 5–6 Hz at ~25 Hz Fs)
     */
    fun setSampleRateAndCutoff(fsHz: Double, fcHz: Double) {
        if (fsHz <= 1.0) return
        val nyq = fsHz / 2.0
        val fc = min(fcHz, nyq * 0.95).coerceAtLeast(0.3)
        if (kotlin.math.abs(fsHz - lastFs) < 0.5 && kotlin.math.abs(fc - lastFc) < 0.05) return
        lastFs = fsHz
        lastFc = fc
        val w0 = 2.0 * PI * fc / fsHz
        val cosw0 = cos(w0)
        val sinw0 = sin(w0)
        val q = 1.0 / sqrt(2.0)
        val alpha = sinw0 / (2.0 * q)
        val b0n = (1.0 - cosw0) / 2.0
        val b1n = 1.0 - cosw0
        val b2n = (1.0 - cosw0) / 2.0
        val a0 = 1.0 + alpha
        b0 = b0n / a0
        b1 = b1n / a0
        b2 = b2n / a0
        a1 = (-2.0 * cosw0) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun next(x: Double): Double {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1
        x1 = x
        y2 = y1
        y1 = y
        return y
    }

    fun reset() {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
    }
}
