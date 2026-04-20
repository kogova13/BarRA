package com.barra.core.database

import androidx.room.ColumnInfo
import androidx.room.Embedded

data class RopeWorkSessionWithBuildingRow(
    @Embedded val session: RopeWorkSessionEntity,
    @ColumnInfo(name = "buildingName") val buildingName: String?,
)
