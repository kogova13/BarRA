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
import java.util.concurrent.atomic.AtomicReference

/**
 * Pressure-driven pipeline: one filtered sample per barometer tick, paired with the **latest**
 * motion sample (high-rate IMU). Avoids pushing the same pressure into the median many times
 * when accelerometer runs faster than the barometer.
 */
class DefaultPressureFilter : PressureFilter {

    override fun filteredPressure(
        rawPressure: Flow<PressureReading>,
        motion: Flow<MotionSample>,
        shockThresholdMps2: Flow<Double>,
        jerkThresholdMps3: Flow<Double>,
        jerkHoldMillis: Flow<Int>,
        medianWindowSize: Flow<Int>,
        iirAlpha: Flow<Double>,
        baroSlowIirAlpha: Flow<Double>,
        baroWeatherInputLimiter: Flow<BaroWeatherInputLimiter>,
    ): Flow<FilteredPressureSample> = callbackFlow {
        val pipeline = RunningFilterPipeline()
        val latestMotion = AtomicReference<MotionSample?>(null)
        val motionJob = launch {
            motion.collect { latestMotion.set(it) }
        }
        val job = launch {
            val cfgFlow = combine(
                shockThresholdMps2,
                jerkThresholdMps3,
                jerkHoldMillis,
                medianWindowSize,
                iirAlpha,
            ) { st, jt, jh, mw, ia ->
                FilterTickPartial(
                    st = st,
                    jt = jt,
                    jh = jh,
                    mw = mw,
                    ia = ia,
                )
            }
            combine(
                rawPressure,
                combine(cfgFlow, baroSlowIirAlpha, baroWeatherInputLimiter) { partial, ba, lim ->
                    FilterTickConfig(
                        st = partial.st,
                        jt = partial.jt,
                        jh = partial.jh,
                        mw = partial.mw,
                        ia = partial.ia,
                        ba = ba,
                        lim = lim,
                    )
                },
            ) { pr, cfg ->
                pipeline.reconfigureIfNeeded(cfg.st, cfg.jt, cfg.jh, cfg.mw, cfg.ia, cfg.ba, cfg.lim)
                val m = latestMotion.get() ?: MotionSample(
                    timestampMillis = pr.timestampMillis,
                    x = 0.0,
                    y = 0.0,
                    z = 0.0,
                    isLinearAcceleration = true,
                )
                pipeline.next(pr, m)
            }.collect { sample ->
                send(sample)
            }
        }
        awaitClose {
            motionJob.cancel()
            job.cancel()
        }
    }

    private data class FilterTickConfig(
        val st: Double,
        val jt: Double,
        val jh: Int,
        val mw: Int,
        val ia: Double,
        val ba: Double,
        val lim: BaroWeatherInputLimiter,
    )

    private data class FilterTickPartial(
        val st: Double,
        val jt: Double,
        val jh: Int,
        val mw: Int,
        val ia: Double,
    )
}
