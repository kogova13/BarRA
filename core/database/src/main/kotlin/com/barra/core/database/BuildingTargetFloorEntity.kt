package com.barra.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "building_target_floors",
    primaryKeys = ["buildingId", "floorNumber"],
    foreignKeys = [
        ForeignKey(
            entity = BuildingEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("buildingId")],
)
data class BuildingTargetFloorEntity(
    val buildingId: String,
    val floorNumber: Int,
)
