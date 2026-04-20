package com.barra.core.math

import com.barra.core.model.AnalysisWindowHours

/** SQL aggregate bucket width for a given analysis span (~50 buckets across the window). */
fun bucketMillisForAnalysisHours(hours: Int): Long {
    val h = AnalysisWindowHours.coerce(hours)
    val spanMs = h * 3_600_000L
    return (spanMs / 50).coerceIn(60_000L, 24L * 60L * 60L * 1000L)
}

/** SQL aggregate bucket width for a minute-based analysis span (~50 buckets across the window). */
fun bucketMillisForAnalysisMinutes(minutes: Int): Long {
    val m = minutes.coerceIn(10, 72 * 24 * 60)
    val spanMs = m * 60_000L
    return (spanMs / 50).coerceIn(60_000L, 24L * 60L * 60L * 1000L)
}

fun analysisDurationMillis(hours: Int): Long =
    AnalysisWindowHours.coerce(hours).toLong() * 3_600_000L

fun analysisDurationMillisMinutes(minutes: Int): Long =
    minutes.coerceIn(10, 72 * 24 * 60).toLong() * 60_000L
