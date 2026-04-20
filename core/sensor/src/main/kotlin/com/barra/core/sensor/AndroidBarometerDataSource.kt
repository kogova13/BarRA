@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.barra.core.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.barra.core.model.BarometerDataSource
import com.barra.core.model.PollingMode
import com.barra.core.model.PressureReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * [SensorManager] + [callbackFlow]. Unregisters when collection stops (lifecycle-aware collection recommended).
 * [pollingMode] changes restart the listener with a new sampling delay.
 */
class AndroidBarometerDataSource(
    context: Context,
    private val pollingMode: Flow<PollingMode>,
) : BarometerDataSource {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val pressureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    override val isAvailable: Flow<Boolean> = flowOf(pressureSensor != null)

    override val pressureReadings: Flow<PressureReading> =
        pollingMode
            .distinctUntilChanged()
            .flatMapLatest { mode ->
                callbackFlow {
                    val sensor = pressureSensor
                    if (sensor == null) {
                        awaitClose { }
                        return@callbackFlow
                    }
                    val sampling = mode.toSensorSamplingConfig()
                    val listener = object : SensorEventListener {
                        override fun onSensorChanged(event: SensorEvent) {
                            if (event.sensor.type != Sensor.TYPE_PRESSURE) return
                            val reading = PressureReading(
                                timestampMillis = System.currentTimeMillis(),
                                pressureHpa = event.values[0].toDouble(),
                            )
                            trySend(reading)
                        }

                        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                    }
                    sensorManager.registerListener(
                        listener,
                        sensor,
                        sampling.samplingPeriodUs,
                        sampling.maxReportLatencyUs,
                    )
                    awaitClose {
                        sensorManager.unregisterListener(listener)
                    }
                }
            }
}
