package com.barra.core.model

import kotlinx.coroutines.flow.Flow

/**
 * Combines raw pressure with motion to produce de-shocked, smoothed pressure.
 * Implementations keep MED/IIR state internally.
 */
interface PressureFilter {
    fun filteredPressure(
        rawPressure: Flow<PressureReading>,
        motion: Flow<MotionSample>,
        shockThresholdMps2: Flow<Double>,
        jerkThresholdMps3: Flow<Double>,
        jerkHoldMillis: Flow<Int>,
        medianWindowSize: Flow<Int>,
        /** IIR α для ветки Alt (высота / движение). */
        iirAlpha: Flow<Double>,
        /** IIR α для медленной ветки Baro (погода), с того же выхода медианы. */
        baroSlowIirAlpha: Flow<Double>,
        /** Ограничение наклона и гейт по покою на входе Baro (после медианы). */
        baroWeatherInputLimiter: Flow<BaroWeatherInputLimiter>,
    ): Flow<FilteredPressureSample>
}
