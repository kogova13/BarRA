package com.barra.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AggregatedDataDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<AggregatedDataEntity>)

    @Query("DELETE FROM aggregated_data WHERE bucketEndMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("SELECT * FROM aggregated_data WHERE bucketStartMillis >= :fromMillis ORDER BY bucketStartMillis ASC")
    suspend fun bucketsFrom(fromMillis: Long): List<AggregatedDataEntity>

    @Query("DELETE FROM aggregated_data WHERE bucketStartMillis >= :fromInclusive AND bucketStartMillis < :toExclusive")
    suspend fun deleteBucketsInRange(fromInclusive: Long, toExclusive: Long): Int

    @Query("SELECT * FROM aggregated_data WHERE bucketStartMillis >= :fromMillisInclusive ORDER BY bucketStartMillis ASC")
    fun observeBucketsFrom(fromMillisInclusive: Long): Flow<List<AggregatedDataEntity>>
}
