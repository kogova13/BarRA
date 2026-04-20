package com.barra.feature.rope

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TargetGuidanceEngineTest {

    @Test
    fun `proximity gate turns on after debounce in zone`() {
        val debounce = 300L
        val t0 = 1_000L

        val s1 = TargetGuidanceEngine.updateProximityGate(
            prev = ProximityGateState(),
            inZone = true,
            nowMs = t0,
            debounceMs = debounce,
        )
        assertFalse(s1.gateOn)
        assertEquals(t0, s1.enterSinceMs)

        val s2 = TargetGuidanceEngine.updateProximityGate(
            prev = s1,
            inZone = true,
            nowMs = t0 + debounce - 1,
            debounceMs = debounce,
        )
        assertFalse(s2.gateOn)

        val s3 = TargetGuidanceEngine.updateProximityGate(
            prev = s2,
            inZone = true,
            nowMs = t0 + debounce,
            debounceMs = debounce,
        )
        assertTrue(s3.gateOn)
    }

    @Test
    fun `proximity gate turns off after debounce out of zone`() {
        val debounce = 250L
        val t0 = 10_000L
        val active = ProximityGateState(gateOn = true, enterSinceMs = t0 - 1_000L, exitSinceMs = null)

        val s1 = TargetGuidanceEngine.updateProximityGate(
            prev = active,
            inZone = false,
            nowMs = t0,
            debounceMs = debounce,
        )
        assertTrue(s1.gateOn)
        assertEquals(t0, s1.exitSinceMs)

        val s2 = TargetGuidanceEngine.updateProximityGate(
            prev = s1,
            inZone = false,
            nowMs = t0 + debounce,
            debounceMs = debounce,
        )
        assertFalse(s2.gateOn)
        assertEquals(null, s2.exitSinceMs)
    }

    @Test
    fun `compute crossed marks halves sequence`() {
        val (crossed, next) = TargetGuidanceEngine.computeCrossedDistanceMarks(
            roundedDistanceM = 6,
            currentCursor = 24,
            arrivalThresholdM = 1.0f,
        )
        assertEquals(listOf(24, 12, 6), crossed)
        assertEquals(3, next)
    }

    @Test
    fun `proximity tone stays in range`() {
        val tone = TargetGuidanceEngine.proximityTone(
            distanceM = 2.0,
            startM = 8.0,
            baseHz = 400.0,
            hzSpan = 1600.0,
            baseVolume = 0.1f,
            volumeSpan = 0.3f,
        )
        assertTrue(tone.hz in 400.0..2000.0)
        assertTrue(tone.volume in 0.1f..0.4f)
    }
}

