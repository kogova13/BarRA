package com.barra.core.sensor

import android.hardware.SensorManager
import com.barra.core.model.PollingMode

internal fun PollingMode.toSensorDelayUs(): Int = when (this) {
    PollingMode.LOW -> SensorManager.SENSOR_DELAY_NORMAL
    PollingMode.HIGH -> SensorManager.SENSOR_DELAY_GAME
}
