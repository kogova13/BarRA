package com.barra.core.math

import com.barra.core.model.ChartTimeWindow
import kotlin.test.Test
import kotlin.test.assertEquals

class ChartTimeWindowExtTest {

    @Test
    fun durations() {
        assertEquals(3_600_000L, ChartTimeWindow.HOUR_1.durationMillis())
        assertEquals(86_400_000L, ChartTimeWindow.HOURS_24.durationMillis())
        assertEquals(7L * 86_400_000L, ChartTimeWindow.WEEK.durationMillis())
    }

    @Test
    fun bucketsPositive() {
        assertEquals(60_000L, ChartTimeWindow.HOUR_1.bucketMillis())
        assertEquals(30 * 60_000L, ChartTimeWindow.HOURS_24.bucketMillis())
        assertEquals(6 * 60 * 60_000L, ChartTimeWindow.WEEK.bucketMillis())
    }
}
