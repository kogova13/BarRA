package com.barra.core.model

/**
 * Aggregated pressure change over [windowHours] for UI trend display.
 */
data class TrendSummary(
    val windowHours: Int,
    val startPressureHpa: Double,
    val endPressureHpa: Double,
    val deltaHpa: Double,
    val computedAtMillis: Long,
)
