package com.barra.core.model

/**
 * Строка журнала спусков из Room (с именем здания при наличии).
 */
data class RopeWorkSessionListItem(
    val id: String,
    val buildingId: String?,
    val buildingName: String?,
    val startAtMillis: Long,
    val endAtMillis: Long?,
    val durationSec: Int?,
    val ropeLengthM: Double?,
    val ropeReserveM: Double?,
    val startMarkerType: String,
    val startFloorNumber: Int?,
    val notes: String?,
    val descentIndexInDay: Int?,
)
