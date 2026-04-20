package com.barra.core.repository

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RopeFreezeGateDecisionTest {

    @Test
    fun `strict realtime ignores freeze even on spike`() {
        val decision = decideRopeFreezeGate(
            ts = 1_000L,
            rawAltitudeMeters = 10.8,
            rawVerticalSpeedMps = 1.3,
            kalmanHeightMetersOrRaw = 10.0,
            kalmanVerticalSpeedMpsOrZero = 0.0,
            shockContaminated = true,
            prevShockStreak = 0,
            prevFreezeUntilMillis = 0L,
            prevFreezeStartedAtMillis = 0L,
            frozenAltOrRaw = 10.0,
            spikeVsThresholdMps = 1.0,
            stationaryVsThresholdMps = 0.2,
            shockFreezeMs = 700L,
            strictRealtimeEnabled = true,
        )

        assertTrue(decision.shockSpike)
        assertFalse(decision.freezeTriggered)
        assertFalse(decision.shouldBypassOutputByFreeze)
    }

    @Test
    fun `tap-like contaminated spike triggers freeze`() {
        val decision = decideRopeFreezeGate(
            ts = 2_000L,
            rawAltitudeMeters = 10.5,
            rawVerticalSpeedMps = 0.2,
            kalmanHeightMetersOrRaw = 10.2,
            kalmanVerticalSpeedMpsOrZero = 0.0,
            shockContaminated = true,
            prevShockStreak = 0,
            prevFreezeUntilMillis = 0L,
            prevFreezeStartedAtMillis = 0L,
            frozenAltOrRaw = 10.2,
            spikeVsThresholdMps = 1.0,
            stationaryVsThresholdMps = 0.2,
            shockFreezeMs = 600L,
            strictRealtimeEnabled = false,
        )

        assertTrue(decision.shockSpike)
        assertTrue(decision.freezeTriggered)
        assertTrue(decision.shouldBypassOutputByFreeze)
        assertTrue(decision.freezeUntilMillis > 2_000L)
    }

    @Test
    fun `long contaminated streak does not auto-freeze without vs spike`() {
        val decision = decideRopeFreezeGate(
            ts = 3_000L,
            rawAltitudeMeters = 10.5,
            rawVerticalSpeedMps = 0.1,
            kalmanHeightMetersOrRaw = 10.2,
            kalmanVerticalSpeedMpsOrZero = 0.0,
            shockContaminated = true,
            prevShockStreak = 3,
            prevFreezeUntilMillis = 0L,
            prevFreezeStartedAtMillis = 0L,
            frozenAltOrRaw = 10.2,
            spikeVsThresholdMps = 1.0,
            stationaryVsThresholdMps = 0.2,
            shockFreezeMs = 600L,
            strictRealtimeEnabled = false,
        )

        assertFalse(decision.shockSpike)
        assertFalse(decision.freezeTriggered)
        assertFalse(decision.shouldBypassOutputByFreeze)
    }

    @Test
    fun `watchdog force unfreezes on real movement`() {
        val decision = decideRopeFreezeGate(
            ts = 2_100L,
            rawAltitudeMeters = 11.0,
            rawVerticalSpeedMps = 0.8,
            kalmanHeightMetersOrRaw = 10.4,
            kalmanVerticalSpeedMpsOrZero = 0.0,
            shockContaminated = false,
            prevShockStreak = 0,
            prevFreezeUntilMillis = 2_500L,
            prevFreezeStartedAtMillis = 100L,
            frozenAltOrRaw = 10.0,
            spikeVsThresholdMps = 1.0,
            stationaryVsThresholdMps = 0.2,
            shockFreezeMs = 600L,
            strictRealtimeEnabled = false,
        )

        assertTrue(decision.shouldForceUnfreezeByWatchdog)
        assertFalse(decision.shouldBypassOutputByFreeze)
        assertTrue(decision.freezeUntilMillis == 0L)
    }
}

