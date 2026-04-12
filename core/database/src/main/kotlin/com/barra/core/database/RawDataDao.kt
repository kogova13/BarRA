package com.barra.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.barra.core.model.RopeSessionSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface RawDataDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<RawDataEntity>)

    @Query("SELECT * FROM raw_data ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RawDataEntity>>

    @Query(
        """
        SELECT * FROM raw_data
        WHERE id IN (SELECT id FROM raw_data ORDER BY timestampMillis DESC LIMIT :limit)
        ORDER BY timestampMillis ASC
        """,
    )
    suspend fun getRecentChronological(limit: Int): List<RawDataEntity>

    @Query("DELETE FROM raw_data WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query(
        """
        DELETE FROM raw_data WHERE id NOT IN (
            SELECT id FROM raw_data ORDER BY timestampMillis DESC LIMIT :keepCount
        )
        """,
    )
    suspend fun trimToNewest(keepCount: Int): Int

    @Query(
        """
        SELECT sessionId AS sessionId,
               MIN(timestampMillis) AS startMillis,
               MAX(timestampMillis) AS endMillis,
               COUNT(*) AS sampleCount
        FROM raw_data
        WHERE sessionId IS NOT NULL
        GROUP BY sessionId
        ORDER BY startMillis DESC
        """,
    )
    fun observeRopeSessions(): Flow<List<RopeSessionSummary>>
}
