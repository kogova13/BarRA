package com.barra.core.repository

import com.barra.core.math.IirLowPass
import com.barra.core.math.MedianFilter
import com.barra.core.math.ShockContaminationTracker
import com.barra.core.math.accelerationMagnitudeMps2
import com.barra.core.model.BaroWeatherInputLimiter
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.MotionSample
import com.barra.core.model.PressureReading
import kotlin.math.abs

internal class RunningFilterPipeline {
    private var shockThreshold = 15.0
    private var medianWindowSize = 5
    private var iirAlpha = 0.25
    private var baroSlowAlpha = 0.035
    private var baroLimiter = BaroWeatherInputLimiter.Default

    private var median = MedianFilter(medianWindowSize)
    private var altIir = IirLowPass(iirAlpha)
    private var baroIir = IirLowPass(baroSlowAlpha)
    private var shock = ShockContaminationTracker(shockThreshold)

    private var lastBaroClampedInput: Double? = null
    private var lastBaroClampTimeMillis: Long? = null

    fun reconfigureIfNeeded(
        threshold: Double,
        medianSize: Int,
        altAlpha: Double,
        baroAlpha: Double,
        limiter: BaroWeatherInputLimiter,
    ) {
        if (threshold != shockThreshold) {
            shockThreshold = threshold
            shock = ShockContaminationTracker(threshold)
        }
        if (medianSize != medianWindowSize) {
            medianWindowSize = medianSize
            median = MedianFilter(medianSize)
        }
        if (altAlpha != iirAlpha) {
            iirAlpha = altAlpha
            altIir.setAlpha(altAlpha)
        }
        if (baroAlpha != baroSlowAlpha) {
            baroSlowAlpha = baroAlpha
            baroIir.setAlpha(baroAlpha)
        }
        baroLimiter = limiter
    }

    fun next(pr: PressureReading, motion: MotionSample?): FilteredPressureSample {
        val mag = motion?.let { accelerationMagnitudeMps2(it.x, it.y, it.z) } ?: 0.0
        val contaminated = shock.step(pr.timestampMillis, mag)
        val afterMedian = median.push(pr.pressureHpa) ?: pr.pressureHpa
        val altSmoothed = altIir.next(afterMedian)

        val stationary = motion == null || abs(mag - GRAVITY_MPS2) <= baroLimiter.stationaryAccelToleranceMps2
        val t = pr.timestampMillis

        val baroSmoothed = if (baroLimiter.freezeWhenMoving && !stationary) {
            val hold = lastBaroClampedInput ?: afterMedian
            if (lastBaroClampedInput == null) {
                lastBaroClampedInput = hold
                lastBaroClampTimeMillis = t
            }
            baroIir.next(hold)
        } else {
            val prev = lastBaroClampedInput ?: afterMedian
            val t0 = lastBaroClampTimeMillis ?: t
            val dtSec = ((t - t0).coerceAtLeast(1L)) / 1000.0
            var slope = baroLimiter.maxSlopeHpaPerSec
            if (!stationary) {
                slope *= baroLimiter.movingSlopeFactor.coerceIn(0.02, 1.0)
            }
            val maxStep = slope * dtSec
            val clamped = prev + (afterMedian - prev).coerceIn(-maxStep, maxStep)
            lastBaroClampedInput = clamped
            lastBaroClampTimeMillis = t
            baroIir.next(clamped)
        }

        return FilteredPressureSample(
            timestampMillis = pr.timestampMillis,
            pressureHpa = altSmoothed,
            shockContaminated = contaminated,
            baroWeatherPressureHpa = baroSmoothed,
        )
    }

    private companion object {
        private const val GRAVITY_MPS2 = 9.81
    }
}
