package com.barra.core.database

import androidx.room.withTransaction
import com.barra.core.math.bucketMillisForAnalysisHours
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
        require(bucket > 0L)
        database.withTransaction {
            aggregatedDao.deleteBucketsInRange(fromMillis, nowMillis)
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
                    (timestampMillis / $bucket) * $bucket,
                    (timestampMillis / $bucket) * $bucket + $bucket - 1,
                    AVG(filteredPressureHpa),
                    MIN(filteredPressureHpa),
                    MAX(filteredPressureHpa),
                    AVG(altitudeMeters),
                    AVG(verticalSpeedMps)
                FROM raw_data
                WHERE timestampMillis >= ? AND timestampMillis < ?
                GROUP BY (timestampMillis / $bucket) * $bucket
            """.trimIndent()
            database.openHelper.writableDatabase.execSQL(sql, arrayOf(fromMillis, nowMillis))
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
