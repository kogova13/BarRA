package com.barra.core.math

import com.barra.core.model.TrendWindow

fun TrendWindow.durationMillis(): Long = when (this) {
    TrendWindow.HOUR_1 -> 3_600_000L
    TrendWindow.HOURS_3 -> 10_800_000L
    TrendWindow.HOURS_12 -> 43_200_000L
}
