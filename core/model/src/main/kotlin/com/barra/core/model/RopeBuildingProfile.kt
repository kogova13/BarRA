package com.barra.core.model

/**
 * Persisted rope / building workspace: geometry, target floor, proximity alarm bounds.
 */
data class RopeBuildingProfile(
    val name: String,
    val roofM: Double?,
    val groundM: Double?,
    val floorHeights: Map<String, Double>,
    val targetFloorKey: String?,
    val techFloorKey: String?,
    val points: List<Double?>,
    val anchorM: Double?,
    val alarmEnabled: Boolean,
    val alarmStartM: Float,
) {
    companion object {
        val Empty = RopeBuildingProfile(
            name = "",
            roofM = null,
            groundM = null,
            floorHeights = emptyMap(),
            targetFloorKey = null,
            techFloorKey = null,
            points = listOf(null, null, null),
            anchorM = null,
            alarmEnabled = false,
            alarmStartM = 5f,
        )
    }
}
