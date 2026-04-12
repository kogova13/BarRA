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
)
