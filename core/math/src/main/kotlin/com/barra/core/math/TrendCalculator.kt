package com.barra.core.math

import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.TrendSummary

/**
 * @param pressureHistory pairs of (timestampMillis, pressureHpa), any order
 */
fun computeTrendSummary(
    pressureHistory: List<Pair<Long, Double>>,
    windowHours: Int,
    nowMillis: Long,
): TrendSummary? {
    val h = AnalysisWindowHours.coerce(windowHours)
    val windowMs = h * 3_600_000L
    val startCutoff = nowMillis - windowMs
    val inWindow = pressureHistory
        .filter { it.first in startCutoff..nowMillis }
        .sortedBy { it.first }
    if (inWindow.size < 2) return null
    val first = inWindow.first()
    val last = inWindow.last()
    val delta = last.second - first.second
    return TrendSummary(
        windowHours = h,
        startPressureHpa = first.second,
        endPressureHpa = last.second,
        deltaHpa = delta,
        computedAtMillis = nowMillis,
    )
}
