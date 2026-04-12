package com.barra.core.math

import com.barra.core.model.AltitudeSample
import kotlin.test.Test
import kotlin.test.assertEquals

class DefaultAltitudeCalculatorTest {

    private val calc = DefaultAltitudeCalculator()

    @Test
    fun verticalSpeed_positiveWhenClimbing() {
        val samples = listOf(
            AltitudeSample(0L, 0.0, 0.0),
            AltitudeSample(10_000L, 10.0, 0.0),
        )
        val v = calc.verticalSpeedMps(samples, windowMillis = 60_000L)
        assertEquals(1.0, v, absoluteTolerance = 1e-9)
    }

    @Test
    fun verticalSpeed_zeroWhenTooShortWindow() {
        val samples = listOf(
            AltitudeSample(0L, 0.0, 0.0),
            AltitudeSample(100L, 1.0, 0.0),
        )
        val v = calc.verticalSpeedMps(samples, windowMillis = 50L)
        assertEquals(0.0, v, absoluteTolerance = 0.0)
    }
}
