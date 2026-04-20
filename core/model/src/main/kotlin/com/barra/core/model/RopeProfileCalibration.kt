package com.barra.core.model

import kotlin.math.abs

enum class RopeCalibrationTarget {
    GROUND,
    ROOF,
    FLOOR,
}

/**
 * Recalibrate profile using current barometric altitude.
 *
 * If the selected marker already exists, shifts the whole model by delta so relative geometry
 * stays consistent. If marker does not exist, writes only that marker.
 */
@Deprecated(
    message = "Legacy profile calibration path. Use RA calibration flow via RaScreen/profileBuildHeightForCalibration.",
)
fun calibrateProfile(
    profile: RopeBuildingProfile,
    target: RopeCalibrationTarget,
    currentAltitudeM: Double,
    floorNumber: Int? = null,
): RopeBuildingProfile = when (target) {
    RopeCalibrationTarget.GROUND -> {
        val prev = profile.groundM
        if (prev != null) {
            shiftProfile(profile, currentAltitudeM - prev).copy(
                groundM = currentAltitudeM,
                hasZeroFloor = true,
            )
        } else {
            profile.copy(
                groundM = currentAltitudeM,
                hasZeroFloor = true,
            )
        }
    }
    RopeCalibrationTarget.ROOF -> {
        val prev = profile.roofM
        if (prev != null) {
            shiftProfile(profile, currentAltitudeM - prev).copy(roofM = currentAltitudeM)
        } else {
            profile.copy(roofM = currentAltitudeM)
        }
    }
    RopeCalibrationTarget.FLOOR -> {
        val fn = floorNumber ?: return profile
        val key = fn.toString()
        val prev = profile.floorHeights[key]
        if (prev != null) {
            val moved = shiftProfile(profile, currentAltitudeM - prev)
            moved.copy(
                floorHeights = moved.floorHeights + (key to currentAltitudeM),
                hasZeroFloor = profile.hasZeroFloor || fn == 0,
            )
        } else {
            profile.copy(
                floorHeights = profile.floorHeights + (key to currentAltitudeM),
                hasZeroFloor = profile.hasZeroFloor || fn == 0,
            )
        }
    }
}

private fun shiftProfile(profile: RopeBuildingProfile, delta: Double): RopeBuildingProfile {
    if (abs(delta) < 1e-6) return profile
    val shiftedFloors = profile.floorHeights.mapValues { (_, v) -> v + delta }
    val shiftedPoints = profile.points.map { x -> x?.plus(delta) }
    return profile.copy(
        roofM = profile.roofM?.plus(delta),
        groundM = profile.groundM?.plus(delta),
        floorHeights = shiftedFloors,
        anchorM = profile.anchorM?.plus(delta),
        points = shiftedPoints,
    )
}


