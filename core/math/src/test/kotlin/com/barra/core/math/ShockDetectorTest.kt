package com.barra.core.math

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShockDetectorTest {

    @Test
    fun spike_whenAboveThreshold() {
        assertFalse(isAccelerationSpike(9.81, 15.0))
        assertTrue(isAccelerationSpike(20.0, 15.0))
    }

    @Test
    fun contamination_holdsAfterSpike() {
        val t = ShockContaminationTracker(thresholdMps2 = 15.0, holdMillis = 100L)
        assertFalse(t.step(1000L, 9.0))
        assertTrue(t.step(1100L, 20.0))
        assertTrue(t.step(1150L, 9.0))
        assertFalse(t.step(1300L, 9.0))
    }

    @Test
    fun contamination_extendsOnRepeatedSpikes() {
        val t = ShockContaminationTracker(thresholdMps2 = 10.0, holdMillis = 50L)
        t.step(0L, 20.0)
        assertTrue(t.step(40L, 9.0))
        t.step(45L, 20.0)
        assertTrue(t.step(80L, 9.0))
        assertFalse(t.step(200L, 9.0))
    }
}
