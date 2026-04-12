package com.barra.core.math

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BarometricFormulaTest {

    @Test
    fun zero_whenPressuresEqual() {
        assertEquals(0.0, relativeAltitudeMetersBarometric(1013.25, 1013.25), absoluteTolerance = 1e-6)
    }

    @Test
    fun climb_whenPressureDrops() {
        val h = relativeAltitudeMetersBarometric(1013.25, 1000.0)
        assertEquals(110.0, h, absoluteTolerance = 15.0)
    }

    @Test
    fun rejectsNonPositivePressure() {
        assertFailsWith<IllegalArgumentException> {
            relativeAltitudeMetersBarometric(0.0, 1000.0)
        }
    }
}
