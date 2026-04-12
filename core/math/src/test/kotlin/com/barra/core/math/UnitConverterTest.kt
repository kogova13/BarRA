package com.barra.core.math

import com.barra.core.model.AltitudeUnit
import com.barra.core.model.PressureUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class UnitConverterTest {

    @Test
    fun pressure_roundTrip_hPa_mmHg() {
        val hPa = 1013.25
        val mm = UnitConverter.pressureHpaToDisplay(hPa, PressureUnit.MMHG)
        val back = UnitConverter.pressureDisplayToHpa(mm, PressureUnit.MMHG)
        assertEquals(hPa, back, absoluteTolerance = 1e-6)
    }

    @Test
    fun pressure_roundTrip_hPa_inHg() {
        val hPa = 1013.25
        val inch = UnitConverter.pressureHpaToDisplay(hPa, PressureUnit.INHG)
        val back = UnitConverter.pressureDisplayToHpa(inch, PressureUnit.INHG)
        assertEquals(hPa, back, absoluteTolerance = 1e-6)
    }

    @Test
    fun altitude_roundTrip_m_ft() {
        val m = 100.0
        val ft = UnitConverter.altitudeMetersToDisplay(m, AltitudeUnit.FEET)
        val back = UnitConverter.altitudeDisplayToMeters(ft, AltitudeUnit.FEET)
        assertEquals(m, back, absoluteTolerance = 1e-6)
    }
}
