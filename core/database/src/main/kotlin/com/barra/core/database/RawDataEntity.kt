package com.barra.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "raw_data",
    indices = [
        Index(value = ["timestampMillis"]),
    ],
)
data class RawDataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val pressureHpa: Double,
    val filteredPressureHpa: Double,
    val altitudeMeters: Double,
    val verticalSpeedMps: Double,
    val shockFlag: Boolean,
    val sessionId: String?,
)
