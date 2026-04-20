package com.barra.core.math

import kotlin.test.Test
import kotlin.test.assertTrue

class Arma11PressureInnovationTest {

    @Test
    fun firstSample_returnsZeroInnovation() {
        val a = Arma11PressureInnovation()
        assertTrue(kotlin.math.abs(a.next(1013.0, adapt = false)) < 1e-12)
    }

    @Test
    fun constantPressure_smallInnovations() {
        val a = Arma11PressureInnovation()
        a.next(1013.0, adapt = false)
        repeat(20) {
            val e = a.next(1013.0, adapt = false)
            assertTrue(kotlin.math.abs(e) < 0.02, "eps=$e")
        }
    }
}
