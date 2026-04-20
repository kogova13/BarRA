package com.barra.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "building_markers",
    foreignKeys = [
        ForeignKey(
            entity = BuildingEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("buildingId"),
        Index(value = ["buildingId", "markerType"]),
    ],
)
data class BuildingMarkerEntity(
    @PrimaryKey val id: String,
    val buildingId: String,
    val markerType: String,
    val floorNumber: Int?,
    val label: String?,
    val heightM: Double,
    val capturedAtMillis: Long,
    val pressureHpaSnapshot: Double?,
)
