package com.barra.core.math

import kotlin.math.roundToInt

/**
 * Оценка числа этажей по зафиксированным высотам (как в UI Rope до R1).
 */
fun estimateBuildingFloorCount(
    groundM: Double?,
    roofM: Double?,
    floorHeights: Map<String, Double>,
): Int? {
    val g = groundM ?: return null
    val r = roofM ?: return null
    if (r <= g + 1.0) return null
    val numericHeights = floorHeights.entries
        .filter { it.key.all { ch -> ch.isDigit() } }
        .map { it.value }
        .filter { it in g..r }
        .sorted()
    if (numericHeights.size < 2) return null
    val steps = numericHeights.zipWithNext { a, b -> b - a }.filter { it > 0.8 }
    if (steps.isEmpty()) return null
    val step = steps.average().coerceAtLeast(1.0)
    return ((r - g) / step).roundToInt().coerceIn(1, 200)
}
