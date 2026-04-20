package com.barra.core.repository

import com.barra.core.math.Arma11PressureInnovation
import com.barra.core.math.ButterworthBiquadLowpass2
import com.barra.core.math.IirLowPass
import com.barra.core.math.JerkContaminationTracker
import com.barra.core.math.MedianFilter
import com.barra.core.math.ShockContaminationTracker
import com.barra.core.math.accelerationMagnitudeMps2
import com.barra.core.math.jerkFromLinearZ
import com.barra.core.math.jerkFromMagnitude
import com.barra.core.model.BaroWeatherInputLimiter
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.MotionSample
import com.barra.core.model.PressureReading
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

internal class RunningFilterPipeline {
    private var shockThreshold = 18.0
    private var jerkThresholdMps3 = 14.0
    private var jerkHoldMillis = 500L
    private var medianWindowSize = 5
    private var baroSlowAlpha = 0.035
    private var baroLimiter = BaroWeatherInputLimiter.Default

    private var median = MedianFilter(medianWindowSize)
    private val butterAlt = ButterworthBiquadLowpass2()
    private val armaAlt = Arma11PressureInnovation()
    private var baroIir = IirLowPass(baroSlowAlpha)
    private var shock = ShockContaminationTracker(shockThreshold)
    private var jerk = JerkContaminationTracker(jerkThresholdMps3, jerkHoldMillis)

    private var lastBaroClampedInput: Double? = null
    private var lastBaroClampTimeMillis: Long? = null
    private var prevMotionMagnitude: Double? = null
    private var prevMotionTs: Long? = null
    private var prevLinearZ: Double? = null
    private var prevLinearZTs: Long? = null
    private var lastPressureTs: Long? = null
    private var emaDtSec: Double = 0.1
    fun reconfigureIfNeeded(
        threshold: Double,
        jerkThreshold: Double,
        jerkHoldMs: Int,
        medianSize: Int,
        altAlpha: Double,
        baroAlpha: Double,
        limiter: BaroWeatherInputLimiter,
    ) {
        check(altAlpha in 0.01..0.99)
        if (threshold != shockThreshold) {
            shockThreshold = threshold
            shock = ShockContaminationTracker(threshold)
        }
        val clampedJerkThreshold = jerkThreshold.coerceIn(5.0, 40.0)
        val clampedJerkHoldMs = jerkHoldMs.coerceIn(0, 2_000).toLong()
        if (clampedJerkThreshold != jerkThresholdMps3 || clampedJerkHoldMs != jerkHoldMillis) {
            jerkThresholdMps3 = clampedJerkThreshold
            jerkHoldMillis = clampedJerkHoldMs
            jerk = JerkContaminationTracker(jerkThresholdMps3, jerkHoldMillis)
        }
        if (medianSize != medianWindowSize) {
            medianWindowSize = medianSize
            median = MedianFilter(medianSize)
            armaAlt.reset()
        }
        if (baroAlpha != baroSlowAlpha) {
            baroSlowAlpha = baroAlpha
            baroIir.setAlpha(baroAlpha)
        }
        baroLimiter = limiter
    }

    fun next(pr: PressureReading, motion: MotionSample?): FilteredPressureSample {
        val m = motion
        val linearZ = m?.z ?: 0.0
        val linearX = m?.x ?: 0.0
        val linearY = m?.y ?: 0.0
        val useLinear = m?.isLinearAcceleration != false

        val shockMetric = if (m != null && useLinear) {
            sqrt(linearX * linearX + linearY * linearY + linearZ * linearZ)
        } else {
            m?.let { accelerationMagnitudeMps2(it.x, it.y, it.z) } ?: 0.0
        }

        val jerkZ = if (useLinear) {
            jerkFromLinearZ(
                prevLinearZMps2 = prevLinearZ,
                prevTimeMillis = prevLinearZTs,
                currentLinearZMps2 = linearZ,
                currentTimeMillis = pr.timestampMillis,
            )
        } else {
            0.0
        }
        val jerkMag = jerkFromMagnitude(
            prevMagnitudeMps2 = prevMotionMagnitude,
            prevTimeMillis = prevMotionTs,
            currentMagnitudeMps2 = shockMetric,
            currentTimeMillis = pr.timestampMillis,
        )
        prevMotionMagnitude = shockMetric
        prevMotionTs = pr.timestampMillis
        prevLinearZ = linearZ
        prevLinearZTs = pr.timestampMillis

        val jerkUsed = maxOf(jerkZ, jerkMag)
        val contaminated = shock.step(pr.timestampMillis, shockMetric) ||
            jerk.step(pr.timestampMillis, jerkUsed)

        val afterMedian = median.push(pr.pressureHpa) ?: pr.pressureHpa

        val dtSec = if (lastPressureTs != null) {
            ((pr.timestampMillis - lastPressureTs!!).coerceAtLeast(1L)) / 1000.0
        } else {
            emaDtSec
        }
        lastPressureTs = pr.timestampMillis
        emaDtSec = emaDtSec * 0.85 + dtSec * 0.15
        val fsHz = (1.0 / emaDtSec.coerceIn(1.0 / 30.0, 1.0)).coerceIn(4.0, 40.0)
        val fcHz = when {
            fsHz >= 18.0 -> 5.5
            fsHz >= 12.0 -> 4.5
            else -> min(3.5, fsHz * 0.35)
        }
        butterAlt.setSampleRateAndCutoff(fsHz, fcHz)
        val altSmoothed = butterAlt.next(afterMedian)
        val pressureInnovationHpa = armaAlt.next(altSmoothed, adapt = !contaminated)

        val stationary = if (m == null) {
            true
        } else if (useLinear) {
            abs(shockMetric) <= baroLimiter.stationaryAccelToleranceMps2
        } else {
            val mag = accelerationMagnitudeMps2(m.x, m.y, m.z)
            abs(mag - GRAVITY_MPS2) <= baroLimiter.stationaryAccelToleranceMps2
        }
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
            val dt = ((t - t0).coerceAtLeast(1L)) / 1000.0
            var slope = baroLimiter.maxSlopeHpaPerSec
            if (!stationary) {
                slope *= baroLimiter.movingSlopeFactor.coerceIn(0.02, 1.0)
            }
            val maxStep = slope * dt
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
            jerkMps3 = jerkUsed,
            linearAccelZMps2 = if (useLinear) linearZ else 0.0,
            pressureDiffInnovationHpa = pressureInnovationHpa,
        )
    }

    private companion object {
        private const val GRAVITY_MPS2 = 9.81
    }
}
