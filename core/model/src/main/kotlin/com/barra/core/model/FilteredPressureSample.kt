package com.barra.core.model

/**
 * Pressure after anti-shock gating and median in the repository pipeline.
 *
 * @param pressureHpa Быстрый IIR после медианы — ветка **Alt** (высота, калибровки, лог).
 * @param baroWeatherPressureHpa Медленный IIR с того же выхода медианы — ветка **Baro** (погодный тренд на главном экране).
 */
data class FilteredPressureSample(
    val timestampMillis: Long,
    val pressureHpa: Double,
    /** True while accelerometer indicates shock; samples may be held or marked unreliable. */
    val shockContaminated: Boolean,
    val baroWeatherPressureHpa: Double,
    /** Approximate acceleration jerk (m/s^3), for runtime diagnostics/quality. */
    val jerkMps3: Double = 0.0,
    /**
     * Linear acceleration along device Z (m/s²), from [Sensor.TYPE_LINEAR_ACCELERATION] when
     * available — used for RA Kalman short-term velocity assist during tap/shock.
     */
    val linearAccelZMps2: Double = 0.0,
    /**
     * ARMA(1,1) innovation on first differences of Alt pressure (hPa): ε = Δp − φΔp_prev − θε_prev.
     * Used for whitened noise estimates (e.g. RA Kalman R bootstrap).
     */
    val pressureDiffInnovationHpa: Double = 0.0,
)
