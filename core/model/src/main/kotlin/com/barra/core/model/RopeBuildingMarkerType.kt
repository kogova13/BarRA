package com.barra.core.model

/**
 * Тип зафиксированной высотной метки здания (Room `building_markers.markerType`).
 */
enum class RopeBuildingMarkerType {
    GROUND,
    ROOF,
    ZERO_FLOOR,
    KNOWN_FLOOR,
    START_POINT,
    /** Произвольная точка калибровки (бывшие P1–P3 в профиле). */
    CALIBRATION_POINT,
}
