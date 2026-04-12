package com.barra.core.math

import com.barra.core.model.ChartTimeWindow

fun ChartTimeWindow.durationMillis(): Long = when (this) {
    ChartTimeWindow.HOUR_1 -> 3_600_000L
    ChartTimeWindow.HOURS_24 -> 86_400_000L
    ChartTimeWindow.WEEK -> 7L * 86_400_000L
}

/** Width of each persisted aggregate bucket for SQL grouping. */
fun ChartTimeWindow.bucketMillis(): Long = when (this) {
    ChartTimeWindow.HOUR_1 -> 60_000L
    ChartTimeWindow.HOURS_24 -> 30 * 60_000L
    ChartTimeWindow.WEEK -> 6 * 60 * 60_000L
}
