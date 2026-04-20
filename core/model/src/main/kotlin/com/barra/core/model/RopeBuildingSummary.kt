package com.barra.core.model

/**
 * Краткая карточка здания из нормализованного хранилища Room (экраны списка / выбора).
 */
data class RopeBuildingSummary(
    val id: String,
    val name: String,
    val address: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val lastUsedAtMillis: Long,
    val useCount: Int,
    val hasZeroFloor: Boolean,
    val gpsLat: Double?,
    val gpsLon: Double?,
    val estHeightM: Double?,
    val estFloorsCount: Int?,
    val markerCount: Int,
    val targetFloorCount: Int,
)
