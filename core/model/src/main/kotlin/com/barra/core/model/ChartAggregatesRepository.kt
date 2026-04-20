package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface ChartAggregatesRepository {

    /**
     * Rebuilds aggregate rows for the last [analysisWindowHours] hours ending at [nowMillis] from `raw_data`
     * (replaces overlapping buckets in that span).
     */
    suspend fun refreshAggregates(analysisWindowHours: Int, nowMillis: Long)

    /**
     * Rebuilds aggregate rows for the last [analysisWindowMinutes] minutes ending at [nowMillis]
     * from `raw_data` (replaces overlapping buckets in that span).
     */
    suspend fun refreshAggregatesMinutes(analysisWindowMinutes: Int, nowMillis: Long)

    /** Ascending buckets with start time in [[fromMillisInclusive], +∞). */
    fun observeBucketsFrom(fromMillisInclusive: Long): Flow<List<ChartBucket>>
}
