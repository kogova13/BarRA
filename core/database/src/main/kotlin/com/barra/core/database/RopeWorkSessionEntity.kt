package com.barra.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "rope_work_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BuildingEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildingId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("buildingId"),
        Index("startAtMillis"),
    ],
)
data class RopeWorkSessionEntity(
    @PrimaryKey val id: String,
    val buildingId: String?,
    val startAtMillis: Long,
    val endAtMillis: Long?,
    val durationSec: Int?,
    val startMarkerType: String,
    val startFloorNumber: Int?,
    val ropeLengthM: Double?,
    val ropeReserveM: Double?,
    val notes: String?,
    val descentIndexInDay: Int?,
)
