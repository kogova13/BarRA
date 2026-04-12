package com.barra.core.math

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrendCalculatorTest {

    @Test
    fun null_whenNotEnoughPoints() {
        val now = 1_000_000L
        val history = listOf(now - 1000L to 1000.0)
        assertNull(computeTrendSummary(history, 1, now))
    }

    @Test
    fun delta_matchesFirstAndLastInWindow() {
        val now = 3_600_000L
        val history = listOf(
            0L to 1000.0,
            1_000_000L to 1010.0,
            2_000_000L to 1005.0,
        )
        val summary = computeTrendSummary(history, 3, now)
        requireNotNull(summary)
        assertEquals(3, summary.windowHours)
        assertEquals(1000.0, summary.startPressureHpa, absoluteTolerance = 0.0)
        assertEquals(1005.0, summary.endPressureHpa, absoluteTolerance = 0.0)
        assertEquals(5.0, summary.deltaHpa, absoluteTolerance = 0.0)
    }

    @Test
    fun analysisDurationMillis_matchesHours() {
        assertEquals(3_600_000L, analysisDurationMillis(1))
        assertEquals(3 * 3_600_000L, analysisDurationMillis(3))
    }
}
