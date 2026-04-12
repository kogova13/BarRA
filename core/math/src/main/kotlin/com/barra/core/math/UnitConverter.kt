package com.barra.core.math

import com.barra.core.model.AltitudeUnit
import com.barra.core.model.PressureUnit

/**
 * Conversions for UI display. Internal storage remains hPa and meters.
 */
object UnitConverter {

    private const val MMHG_PER_HPA: Double = 0.7500615613026435
    private const val INHG_PER_HPA: Double = 0.0295299830714454
    private const val METERS_PER_FOOT: Double = 0.3048
    private const val FEET_PER_METER: Double = 1.0 / METERS_PER_FOOT

    fun pressureHpaToDisplay(hPa: Double, unit: PressureUnit): Double = when (unit) {
        PressureUnit.HPA -> hPa
        PressureUnit.MMHG -> hPa * MMHG_PER_HPA
        PressureUnit.INHG -> hPa * INHG_PER_HPA
    }

    fun pressureDisplayToHpa(value: Double, unit: PressureUnit): Double = when (unit) {
        PressureUnit.HPA -> value
        PressureUnit.MMHG -> value / MMHG_PER_HPA
        PressureUnit.INHG -> value / INHG_PER_HPA
    }

    fun altitudeMetersToDisplay(meters: Double, unit: AltitudeUnit): Double = when (unit) {
        AltitudeUnit.METERS -> meters
        AltitudeUnit.FEET -> meters * FEET_PER_METER
    }

    fun altitudeDisplayToMeters(value: Double, unit: AltitudeUnit): Double = when (unit) {
        AltitudeUnit.METERS -> value
        AltitudeUnit.FEET -> value * METERS_PER_FOOT
    }
}
