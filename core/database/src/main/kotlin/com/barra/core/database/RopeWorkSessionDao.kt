package com.barra.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RopeWorkSessionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(entity: RopeWorkSessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSegment(entity: RopeSegmentEntity)

    @Query("SELECT * FROM rope_work_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: String): RopeWorkSessionEntity?

    @Query(
        """
        UPDATE rope_work_sessions
        SET endAtMillis = :endAt, durationSec = :durationSec
        WHERE id = :id AND endAtMillis IS NULL
        """,
    )
    suspend fun markSessionEnded(id: String, endAt: Long, durationSec: Int): Int

    @Query(
        """
        SELECT COUNT(*) FROM rope_work_sessions
        WHERE buildingId = :buildingId AND startAtMillis >= :sinceMillis
        """,
    )
    suspend fun countSessionsForBuildingSince(buildingId: String, sinceMillis: Long): Int

    @Query(
        """
        SELECT rope_work_sessions.*, buildings.name AS buildingName
        FROM rope_work_sessions
        LEFT JOIN buildings ON rope_work_sessions.buildingId = buildings.id
        ORDER BY rope_work_sessions.startAtMillis DESC
        LIMIT :limit
        """,
    )
    fun observeRecentWithBuildingName(limit: Int): Flow<List<RopeWorkSessionWithBuildingRow>>
}
