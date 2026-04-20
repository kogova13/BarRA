package com.barra.core.database

import androidx.room.Embedded

/**
 * Строка для списка зданий: сущность + счётчики дочерних таблиц.
 */
data class BuildingSummaryRow(
    @Embedded val building: BuildingEntity,
    val markerCount: Int,
    val targetFloorCount: Int,
)
