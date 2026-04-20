package com.barra.core.model

/**
 * Persisted rope / building workspace: geometry, target floor(s), proximity alarm bounds.
 */
data class RopeBuildingProfile(
    val name: String,
    val address: String? = null,
    val roofM: Double?,
    val groundM: Double?,
    val floorHeights: Map<String, Double>,
    val targetFloorKey: String?,
    val techFloorKey: String?,
    val points: List<Double?>,
    val anchorM: Double?,
    val alarmEnabled: Boolean,
    val alarmStartM: Float,
    /** Id строки в Room `buildings` (каталог на устройстве). */
    val catalogBuildingId: String? = null,
    val hasZeroFloor: Boolean = false,
    /** Кол-во подземных этажей ниже "0"; null = авто из разницы (0-земля)/5. */
    val basementFloorsCount: Int? = null,
    /** Несколько целевых этажей (ТЗ R3); для старых данных см. [targetFloorKey]. */
    val targetFloorNumbers: List<Int> = emptyList(),
    /** Активная цель из [targetFloorNumbers]; если null — берется первая доступная. */
    val activeTargetFloorNumber: Int? = null,
    /** Автоматически переключать на следующую цель после достижения текущей. */
    val autoSelectNextTarget: Boolean = true,
    /** Короткие имена целей (ключ — номер этажа строкой). */
    val targetShortNames: Map<String, String> = emptyMap(),
    val targetType: RaTargetType? = null,
    val targetPositionM: Double? = null,
    val raCoordinateSystem: RaCoordinateSystem = RaCoordinateSystem.GLOBAL,
    val raCalibrationType: RopeCalibrationTarget? = null,
    val raCalibSensorM: Double? = null,
    val raCalibBuildM: Double? = null,
) {
    /** Целевые этажи: новый список или один legacy-ключ. */
    fun resolvedTargetFloorNumbers(): List<Int> {
        val fromList = targetFloorNumbers.filter { it in -5..200 }.distinct().sorted()
        if (fromList.isNotEmpty()) return fromList
        val one = targetFloorKey?.toIntOrNull() ?: return emptyList()
        return listOf(one)
    }

    fun resolvedActiveTargetFloorNumber(): Int? {
        val set = resolvedTargetFloorNumbers()
        if (set.isEmpty()) return null
        val active = activeTargetFloorNumber
        return if (active != null && active in set) active else set.first()
    }

    companion object {
        val Empty = RopeBuildingProfile(
            name = "",
            address = null,
            roofM = null,
            groundM = null,
            floorHeights = emptyMap(),
            targetFloorKey = null,
            techFloorKey = null,
            points = listOf(null, null, null),
            anchorM = null,
            alarmEnabled = false,
            alarmStartM = 5f,
            catalogBuildingId = null,
            hasZeroFloor = false,
            basementFloorsCount = null,
            targetFloorNumbers = emptyList(),
            activeTargetFloorNumber = null,
            autoSelectNextTarget = true,
            targetShortNames = emptyMap(),
            targetType = null,
            targetPositionM = null,
            raCoordinateSystem = RaCoordinateSystem.GLOBAL,
            raCalibrationType = null,
            raCalibSensorM = null,
            raCalibBuildM = null,
        )
    }
}

enum class RaCoordinateSystem {
    GLOBAL,
    BUILDING,
}

enum class RaTargetType {
    FLOOR_TARGET,
    POSITION_TARGET,
}
