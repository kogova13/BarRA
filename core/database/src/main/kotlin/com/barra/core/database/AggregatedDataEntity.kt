package com.barra.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "aggregated_data",
    indices = [
        Index(value = ["bucketStartMillis"]),
    ],
)
data class AggregatedDataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bucketStartMillis: Long,
    val bucketEndMillis: Long,
    val avgPressureHpa: Double,
    val minPressureHpa: Double,
    val maxPressureHpa: Double,
    val avgAltitudeMeters: Double,
    val avgVerticalSpeedMps: Double,
)
