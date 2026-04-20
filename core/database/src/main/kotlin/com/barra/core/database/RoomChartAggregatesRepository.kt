package com.barra.core.database

import androidx.room.withTransaction
import com.barra.core.math.analysisDurationMillisMinutes
import com.barra.core.math.bucketMillisForAnalysisHours
import com.barra.core.math.bucketMillisForAnalysisMinutes
import com.barra.core.math.analysisDurationMillis
import com.barra.core.model.ChartAggregatesRepository
import com.barra.core.model.ChartBucket
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomChartAggregatesRepository(
    private val database: BarRaDatabase,
) : ChartAggregatesRepository {

    private val aggregatedDao = database.aggregatedDataDao()

    override suspend fun refreshAggregates(analysisWindowHours: Int, nowMillis: Long) {
        val fromMillis = nowMillis - analysisDurationMillis(analysisWindowHours)
        val bucket = bucketMillisForAnalysisHours(analysisWindowHours)
        refreshAggregatesInternal(fromMillis = fromMillis, toMillis = nowMillis, bucketMillis = bucket)
    }

    override suspend fun refreshAggregatesMinutes(analysisWindowMinutes: Int, nowMillis: Long) {
        val fromMillis = nowMillis - analysisDurationMillisMinutes(analysisWindowMinutes)
        val bucket = bucketMillisForAnalysisMinutes(analysisWindowMinutes)
        refreshAggregatesInternal(fromMillis = fromMillis, toMillis = nowMillis, bucketMillis = bucket)
    }

    private suspend fun refreshAggregatesInternal(
        fromMillis: Long,
        toMillis: Long,
        bucketMillis: Long,
    ) {
        require(bucketMillis > 0L)
        database.withTransaction {
            aggregatedDao.deleteBucketsInRange(fromMillis, toMillis)
            val sql = """
                INSERT INTO aggregated_data (
                    bucketStartMillis,
                    bucketEndMillis,
                    avgPressureHpa,
                    minPressureHpa,
                    maxPressureHpa,
                    avgAltitudeMeters,
                    avgVerticalSpeedMps
                )
                SELECT
                    (timestampMillis / $bucketMillis) * $bucketMillis,
                    (timestampMillis / $bucketMillis) * $bucketMillis + $bucketMillis - 1,
                    AVG(filteredPressureHpa),
                    MIN(filteredPressureHpa),
                    MAX(filteredPressureHpa),
                    AVG(altitudeMeters),
                    AVG(verticalSpeedMps)
                FROM raw_data
                WHERE timestampMillis >= ? AND timestampMillis < ?
                GROUP BY (timestampMillis / $bucketMillis) * $bucketMillis
            """.trimIndent()
            database.openHelper.writableDatabase.execSQL(sql, arrayOf(fromMillis, toMillis))
        }
    }

    override fun observeBucketsFrom(fromMillisInclusive: Long): Flow<List<ChartBucket>> =
        aggregatedDao.observeBucketsFrom(fromMillisInclusive).map { list ->
            list.map { it.toChartBucket() }
        }

    private fun AggregatedDataEntity.toChartBucket(): ChartBucket = ChartBucket(
        bucketStartMillis = bucketStartMillis,
        bucketEndMillis = bucketEndMillis,
        avgPressureHpa = avgPressureHpa,
        minPressureHpa = minPressureHpa,
        maxPressureHpa = maxPressureHpa,
        avgAltitudeMeters = avgAltitudeMeters,
        avgVerticalSpeedMps = avgVerticalSpeedMps,
    )
}
