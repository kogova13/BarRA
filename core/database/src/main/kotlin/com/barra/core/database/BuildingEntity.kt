package com.barra.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "buildings",
    indices = [
        Index(value = ["updatedAtMillis"]),
        Index(value = ["name"]),
    ],
)
data class BuildingEntity(
    @PrimaryKey val id: String,
    val name: String,
    val address: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val lastUsedAtMillis: Long,
    val useCount: Int,
    val hasZeroFloor: Boolean,
    val estHeightM: Double?,
    val estFloorsCount: Int?,
    val gpsLat: Double?,
    val gpsLon: Double?,
    val gpsAccuracyM: Float?,
    val gpsTimestampMillis: Long?,
)
