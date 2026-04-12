package com.barra.core.math

import com.barra.core.model.CalibrationState

/**
 * Barometric altitude (m) from station pressure and current calibration, or `null` if uncalibrated.
 */
fun altitudeMetersFromCalibration(
    calibration: CalibrationState,
    stationPressureHpa: Double,
): Double? = when (calibration) {
    CalibrationState.Uncalibrated -> null
    is CalibrationState.SeaLevel -> relativeAltitudeMetersBarometric(
        calibration.referencePressureHpa,
        stationPressureHpa,
    )
    is CalibrationState.ObjectBase -> relativeAltitudeMetersBarometric(
        calibration.zeroPressureHpa,
        stationPressureHpa,
    )
}
