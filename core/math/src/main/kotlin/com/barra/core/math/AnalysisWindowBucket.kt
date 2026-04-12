package com.barra.core.math

import com.barra.core.model.AnalysisWindowHours

/** SQL aggregate bucket width for a given analysis span (~50 buckets across the window). */
fun bucketMillisForAnalysisHours(hours: Int): Long {
    val h = AnalysisWindowHours.coerce(hours)
    val spanMs = h * 3_600_000L
    return (spanMs / 50).coerceIn(60_000L, 3L * 60L * 60L * 1000L)
}

fun analysisDurationMillis(hours: Int): Long =
    AnalysisWindowHours.coerce(hours).toLong() * 3_600_000L
