package com.barra.core.repository

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RaGradientClampRegressionTest {

    @Test
    fun `tap spike is clamped and does not jump floors`() {
        val prevAlt = 10.0
        val prevTs = 1_000L
        val spikeAlt = 10.7 // 0.7m in 40ms ~= 17.5 m/s tap-like impulse
        val spikeTs = 1_040L

        val result = applyGradientClamp(
            prevAltitudeMeters = prevAlt,
            prevTimestampMillis = prevTs,
            currentAltitudeMeters = spikeAlt,
            currentTimestampMillis = spikeTs,
            maxAbsVsMps = 4.0,
            strictRealtimeEnabled = false,
        )

        assertTrue(result.wasClamped)
        // floor jump guard: with 4 m/s limit and dt=40ms max step = 0.16m
        assertTrue(abs(result.clampedAltitudeMeters - prevAlt) <= 0.161)
    }

    @Test
    fun `elevator start at one mps moves within first hundred ms`() {
        val prevAlt = 20.0
        val prevTs = 2_000L
        val moveAlt = 20.1 // +0.1m over 100ms => 1.0 m/s
        val moveTs = 2_100L

        val result = applyGradientClamp(
            prevAltitudeMeters = prevAlt,
            prevTimestampMillis = prevTs,
            currentAltitudeMeters = moveAlt,
            currentTimestampMillis = moveTs,
            maxAbsVsMps = 4.0,
            strictRealtimeEnabled = false,
        )

        assertFalse(result.wasClamped)
        assertTrue(result.clampedAltitudeMeters > prevAlt)
    }

    @Test
    fun `strict realtime bypasses gradient clamp`() {
        val prevAlt = 5.0
        val prevTs = 5_000L
        val spikeAlt = 6.0 // 1m in 40ms = 25 m/s
        val spikeTs = 5_040L

        val result = applyGradientClamp(
            prevAltitudeMeters = prevAlt,
            prevTimestampMillis = prevTs,
            currentAltitudeMeters = spikeAlt,
            currentTimestampMillis = spikeTs,
            maxAbsVsMps = 4.0,
            strictRealtimeEnabled = true,
        )

        assertFalse(result.wasClamped)
        assertTrue(abs(result.clampedAltitudeMeters - spikeAlt) < 1e-9)
    }

    @Test
    fun `after tap spike next normal elevator samples move immediately`() {
        val maxVs = 4.0
        var prevAlt: Double? = 30.0
        var prevTs: Long? = 10_000L

        // Step 1: tap-like impulse (should be clamped).
        val spike = applyGradientClamp(
            prevAltitudeMeters = prevAlt,
            prevTimestampMillis = prevTs,
            currentAltitudeMeters = 30.75, // +0.75m in 40ms => ~18.75 m/s
            currentTimestampMillis = 10_040L,
            maxAbsVsMps = maxVs,
            strictRealtimeEnabled = false,
        )
        assertTrue(spike.wasClamped)
        prevAlt = spike.clampedAltitudeMeters
        prevTs = 10_040L

        // Step 2: real elevator motion starts (~1 m/s). Must pass immediately (no sticky freeze).
        val move1 = applyGradientClamp(
            prevAltitudeMeters = prevAlt,
            prevTimestampMillis = prevTs,
            currentAltitudeMeters = prevAlt + 0.04, // 1 m/s over 40ms
            currentTimestampMillis = 10_080L,
            maxAbsVsMps = maxVs,
            strictRealtimeEnabled = false,
        )
        assertFalse(move1.wasClamped)
        assertTrue(move1.clampedAltitudeMeters > prevAlt)
        prevAlt = move1.clampedAltitudeMeters
        prevTs = 10_080L

        // Step 3: next sample continues moving monotonically.
        val move2 = applyGradientClamp(
            prevAltitudeMeters = prevAlt,
            prevTimestampMillis = prevTs,
            currentAltitudeMeters = prevAlt + 0.04,
            currentTimestampMillis = 10_120L,
            maxAbsVsMps = maxVs,
            strictRealtimeEnabled = false,
        )
        assertFalse(move2.wasClamped)
        assertTrue(move2.clampedAltitudeMeters > prevAlt)
    }

    @Test
    fun `multiple tap spikes then movement still starts immediately`() {
        val maxVs = 4.0
        var prevAlt: Double? = 42.0
        var prevTs: Long? = 20_000L

        // N tap-like impulses (stress): all should be clamped, no runaway drift.
        repeat(8) { idx ->
            val ts = 20_040L + idx * 40L
            val impulse = applyGradientClamp(
                prevAltitudeMeters = prevAlt,
                prevTimestampMillis = prevTs,
                currentAltitudeMeters = (prevAlt ?: 42.0) + 0.8, // ~20 m/s over 40ms
                currentTimestampMillis = ts,
                maxAbsVsMps = maxVs,
                strictRealtimeEnabled = false,
            )
            assertTrue(impulse.wasClamped)
            // hard cap by clamp: max step per 40ms is ~0.16m
            assertTrue(abs(impulse.clampedAltitudeMeters - (prevAlt ?: 42.0)) <= 0.161)
            prevAlt = impulse.clampedAltitudeMeters
            prevTs = ts
        }

        val afterSpikesAlt = prevAlt ?: 42.0

        // Real movement starts right after spikes (~1 m/s): should pass immediately.
        val move = applyGradientClamp(
            prevAltitudeMeters = prevAlt,
            prevTimestampMillis = prevTs,
            currentAltitudeMeters = afterSpikesAlt + 0.04,
            currentTimestampMillis = (prevTs ?: 20_000L) + 40L,
            maxAbsVsMps = maxVs,
            strictRealtimeEnabled = false,
        )
        assertFalse(move.wasClamped)
        assertTrue(move.clampedAltitudeMeters > afterSpikesAlt)
    }
}

