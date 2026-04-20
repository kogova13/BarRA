package com.barra.core.math

import kotlin.math.pow

/**
 * ISA-style barometric height (meters) relative to a reference pressure [referencePressureHpa].
 * At [currentPressureHpa] == [referencePressureHpa] the result is 0.
 * Lower pressure ⇒ positive altitude change (climb).
 */
fun relativeAltitudeMetersBarometric(referencePressureHpa: Double, currentPressureHpa: Double): Double {
    require(referencePressureHpa > 0.0 && currentPressureHpa > 0.0) {
        "Pressures must be positive (reference=$referencePressureHpa, current=$currentPressureHpa)"
    }
    val ratio = currentPressureHpa / referencePressureHpa
    return BarometricConstants.SCALE_HEIGHT_FACTOR *
        (1.0 - ratio.pow(BarometricConstants.PRESSURE_EXPONENT))
}

/**
 * Reference pressure (hPa) such that [relativeAltitudeMetersBarometric] against [currentPressureHpa]
 * equals [targetRelativeAltitudeMeters] (inverse of [relativeAltitudeMetersBarometric]).
 */
/**
 * ∂h/∂p at [currentPressureHpa] for [relativeAltitudeMetersBarometric] (meters per hPa).
 * Negative: decreasing pressure increases reported altitude.
 */
fun relativeAltitudeMetersBarometricDerivativeWrtCurrentPressureHpa(
    referencePressureHpa: Double,
    currentPressureHpa: Double,
): Double {
    require(referencePressureHpa > 0.0 && currentPressureHpa > 0.0) {
        "Pressures must be positive (reference=$referencePressureHpa, current=$currentPressureHpa)"
    }
    val ratio = currentPressureHpa / referencePressureHpa
    val e = BarometricConstants.PRESSURE_EXPONENT
    return -BarometricConstants.SCALE_HEIGHT_FACTOR * e *
        ratio.pow(e - 1.0) / referencePressureHpa
}

fun referencePressureForRelativeAltitudeMeters(
    targetRelativeAltitudeMeters: Double,
    currentPressureHpa: Double,
): Double {
    require(currentPressureHpa > 0.0)
    val k = BarometricConstants.SCALE_HEIGHT_FACTOR
    val e = BarometricConstants.PRESSURE_EXPONENT
    val inner = 1.0 - targetRelativeAltitudeMeters / k
    require(inner > 0.0) { "target altitude out of range for barometric inversion (inner=$inner)" }
    val factor = inner.pow(1.0 / e)
    val ref = currentPressureHpa / factor
    require(ref > 0.0)
    return ref
}

private object BarometricConstants {
    /** Common coefficient for tropospheric barometric formula (meters). */
    const val SCALE_HEIGHT_FACTOR: Double = 44330.0

    /** Pressure–height exponent (ISA / ICAO approximation). */
    const val PRESSURE_EXPONENT: Double = 0.190263
}
