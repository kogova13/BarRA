package com.barra.core.math

import kotlin.math.abs

/**
 * ARMA(1,1) one-step **innovation** on **first differences** of pressure (hPa):
 *
 * `Δp_t = p_t − p_{t−1}`, `ε_t = Δp_t − φ·Δp_{t−1} − θ·ε_{t−1}`.
 *
 * With slowly varying φ, θ, `ε_t` is closer to **white** than raw `Δp_t` (отбеливание
 * остаточной автокорреляции после сглаживания). Coefficients adapt with tiny steps when
 * [adapt] is true (e.g. when the baro path is not shock-contaminated).
 */
class Arma11PressureInnovation(
    private var phi: Double = 0.1,
    private var theta: Double = 0.05,
) {
    private var prevP: Double? = null
    private var prevD: Double? = null
    private var prevEps: Double? = null

    fun reset() {
        prevP = null
        prevD = null
        prevEps = null
    }

    fun next(pressureHpa: Double, adapt: Boolean): Double {
        val p0 = prevP
        prevP = pressureHpa
        if (p0 == null) {
            prevD = null
            prevEps = null
            return 0.0
        }
        val d = pressureHpa - p0
        val dPrev = prevD ?: 0.0
        val epsPrev = prevEps ?: 0.0
        val eps = d - phi * dPrev - theta * epsPrev
        prevD = d
        prevEps = eps

        if (adapt && abs(d) < 2.0) {
            val lr = 1e-4
            phi = (phi + lr * eps * dPrev).coerceIn(-0.92, 0.92)
            theta = (theta + lr * eps * epsPrev).coerceIn(-0.92, 0.92)
        }
        return eps
    }
}
