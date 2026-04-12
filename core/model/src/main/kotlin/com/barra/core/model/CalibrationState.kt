package com.barra.core.model

/**
 * Pressure calibration used for altitude display.
 * - [SeaLevel]: reference QNH-like pressure for absolute barometric altitude.
 * - [ObjectBase]: current pressure captured as "zero" for relative work at height.
 */
sealed class CalibrationState {
    data object Uncalibrated : CalibrationState()

    data class SeaLevel(
        val referencePressureHpa: Double,
        val calibratedAtMillis: Long,
        val sourceKind: MslSourceKind = MslSourceKind.MANUAL,
        val sourceDetail: String? = null,
        val filterVersion: Int = 0,
    ) : CalibrationState()

    data class ObjectBase(
        val zeroPressureHpa: Double,
        val calibratedAtMillis: Long,
        val methodKind: AglMethodKind = AglMethodKind.MANUAL_HERE,
        val gpsQualitySummary: String? = null,
        val demQualitySummary: String? = null,
    ) : CalibrationState()
}
