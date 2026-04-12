package com.barra.core.model

/**
 * Shared horizontal span (hours) for home trend chip and pressure/altitude chart.
 * Matches wireframe allowed steps: 1, 3, 6, 12, 24, 48, 72.
 */
object AnalysisWindowHours {
    val allowed: List<Int> = listOf(1, 3, 6, 12, 24, 48, 72)

    fun coerce(hours: Int): Int =
        allowed.minByOrNull { kotlin.math.abs(it - hours) } ?: 6

    fun next(hours: Int): Int {
        val idx = allowed.indexOf(hours).takeIf { it >= 0 } ?: allowed.indexOf(coerce(hours))
        return allowed[kotlin.math.min(idx + 1, allowed.lastIndex)]
    }

    fun prev(hours: Int): Int {
        val idx = allowed.indexOf(hours).takeIf { it >= 0 } ?: allowed.indexOf(coerce(hours))
        return allowed[kotlin.math.max(idx - 1, 0)]
    }
}
