package com.barra.core.math

import kotlin.test.Test
import kotlin.test.assertEquals

class AccelerationTest {

    @Test
    fun magnitude_atRestRoughlyGravity() {
        val g = accelerationMagnitudeMps2(0.0, 0.0, 9.81)
        assertEquals(9.81, g, absoluteTolerance = 1e-9)
    }

    @Test
    fun magnitude_unitAxes() {
        assertEquals(1.0, accelerationMagnitudeMps2(1.0, 0.0, 0.0), absoluteTolerance = 1e-12)
    }
}
