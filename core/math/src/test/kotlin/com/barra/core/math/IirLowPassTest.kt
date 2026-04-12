package com.barra.core.math

import kotlin.test.Test
import kotlin.test.assertEquals

class IirLowPassTest {

    @Test
    fun alphaOne_passThrough() {
        val iir = IirLowPass(1.0)
        assertEquals(5.0, iir.next(5.0), absoluteTolerance = 1e-12)
        assertEquals(7.0, iir.next(7.0), absoluteTolerance = 1e-12)
    }

    @Test
    fun alphaHalf_smooths() {
        val iir = IirLowPass(0.5)
        assertEquals(10.0, iir.next(10.0), absoluteTolerance = 1e-12)
        val y = iir.next(0.0)
        assertEquals(5.0, y, absoluteTolerance = 1e-12)
    }

    @Test
    fun iirStep_andInstance_agree() {
        val alpha = 0.3
        val inputs = listOf(1.0, 2.0, 3.0, 0.0)
        var prev: Double? = null
        val fromStep = inputs.map { x ->
            iirStep(x, prev, alpha).also { prev = it }
        }
        val iir = IirLowPass(alpha)
        val fromInstance = inputs.map { iir.next(it) }
        fromStep.zip(fromInstance).forEach { (a, b) ->
            assertEquals(a, b, absoluteTolerance = 1e-12)
        }
    }
}
