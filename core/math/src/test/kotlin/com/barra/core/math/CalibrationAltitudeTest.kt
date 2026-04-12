package com.barra.core.math

import com.barra.core.model.CalibrationState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalibrationAltitudeTest {

    @Test
    fun uncalibrated_null() {
        assertNull(altitudeMetersFromCalibration(CalibrationState.Uncalibrated, 1000.0))
    }

    @Test
    fun objectBase_zeroAtReferencePressure() {
        val cal = CalibrationState.ObjectBase(zeroPressureHpa = 1000.0, calibratedAtMillis = 0L)
        assertEquals(0.0, altitudeMetersFromCalibration(cal, 1000.0)!!, absoluteTolerance = 1e-6)
    }
}
