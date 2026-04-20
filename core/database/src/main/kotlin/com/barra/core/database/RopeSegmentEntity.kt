package com.barra.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "rope_segments",
    foreignKeys = [
        ForeignKey(
            entity = RopeWorkSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class RopeSegmentEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val startAtMillis: Long,
    val endAtMillis: Long?,
    val durationSec: Int?,
    val floorFrom: Int?,
    val floorTo: Int?,
    val comment: String?,
)
