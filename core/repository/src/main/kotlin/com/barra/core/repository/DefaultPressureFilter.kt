package com.barra.core.repository

import com.barra.core.model.BaroWeatherInputLimiter
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.MotionSample
import com.barra.core.model.PressureFilter
import com.barra.core.model.PressureReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DefaultPressureFilter : PressureFilter {

    override fun filteredPressure(
        rawPressure: Flow<PressureReading>,
        motion: Flow<MotionSample>,
        shockThresholdMps2: Flow<Double>,
        medianWindowSize: Flow<Int>,
        iirAlpha: Flow<Double>,
        baroSlowIirAlpha: Flow<Double>,
        baroWeatherInputLimiter: Flow<BaroWeatherInputLimiter>,
    ): Flow<FilteredPressureSample> = callbackFlow {
        val pipeline = RunningFilterPipeline()
        val job = launch {
            combine(
                combine(rawPressure, motion) { pr, m -> pr to m },
                combine(
                    shockThresholdMps2,
                    medianWindowSize,
                    iirAlpha,
                    baroSlowIirAlpha,
                    baroWeatherInputLimiter,
                ) { st, mw, ia, ba, lim ->
                    FilterTickConfig(st, mw, ia, ba, lim)
                },
            ) { prMotion, cfg ->
                val (pr, m) = prMotion
                pipeline.reconfigureIfNeeded(cfg.st, cfg.mw, cfg.ia, cfg.ba, cfg.lim)
                pipeline.next(pr, m)
            }.collect { sample ->
                send(sample)
            }
        }
        awaitClose { job.cancel() }
    }

    private data class FilterTickConfig(
        val st: Double,
        val mw: Int,
        val ia: Double,
        val ba: Double,
        val lim: BaroWeatherInputLimiter,
    )
}
