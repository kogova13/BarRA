package com.barra.core.model

/**
 * Старт доменного спуска / записи (Room `rope_work_sessions`).
 * [ropeLengthM] == null — запись сэмплов без контроля остатка верёвки.
 */
data class RopeDescentSessionParams(
    val buildingId: String?,
    val ropeLengthM: Double?,
    val ropeReserveM: Double?,
    val startMarkerType: RopeWorkStartMarkerType,
    val startFloorNumber: Int?,
    val notes: String?,
)
