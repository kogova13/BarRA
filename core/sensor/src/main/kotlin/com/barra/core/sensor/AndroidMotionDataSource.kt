@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.barra.core.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.barra.core.model.MotionDataSource
import com.barra.core.model.MotionSample
import com.barra.core.model.PollingMode
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * Raw accelerometer including gravity (for anti-shock in later stages).
 */
class AndroidMotionDataSource(
    context: Context,
    private val pollingMode: Flow<PollingMode>,
) : MotionDataSource {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    override val isAvailable: Flow<Boolean> = flowOf(accelerometer != null)

    override val motionSamples: Flow<MotionSample> =
        pollingMode
            .distinctUntilChanged()
            .flatMapLatest { mode ->
                callbackFlow {
                    val sensor = accelerometer
                    if (sensor == null) {
                        awaitClose { }
                        return@callbackFlow
                    }
                    val listener = object : SensorEventListener {
                        override fun onSensorChanged(event: SensorEvent) {
                            if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                            trySend(
                                MotionSample(
                                    timestampMillis = System.currentTimeMillis(),
                                    x = event.values[0].toDouble(),
                                    y = event.values[1].toDouble(),
                                    z = event.values[2].toDouble(),
                                ),
                            )
                        }

                        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                    }
                    sensorManager.registerListener(listener, sensor, mode.toSensorDelayUs())
                    awaitClose {
                        sensorManager.unregisterListener(listener)
                    }
                }
            }
}
