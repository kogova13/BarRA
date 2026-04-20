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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * Raw accelerometer including gravity (for anti-shock in later stages).
 *
 * @param motionActiveFlow runtime gate. When it emits `false`, we drop the physical
 *   listener and emit a single synthetic gravity sample so downstream combines keep
 *   ticking. Used to park the accelerometer during sustained Settle in RA/ALT. If
 *   null, the source always registers the listener (legacy behavior, used for tests).
 */
class AndroidMotionDataSource(
    context: Context,
    private val pollingMode: Flow<PollingMode>,
    private val motionActiveFlow: Flow<Boolean>? = null,
) : MotionDataSource {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val linearAccelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val accelerometer: Sensor? =
        linearAccelerometer ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    override val isAvailable: Flow<Boolean> = flowOf(accelerometer != null)

    override val motionSamples: Flow<MotionSample> =
        combine(
            pollingMode.distinctUntilChanged(),
            motionActiveFlow?.distinctUntilChanged() ?: flowOf(true),
        ) { mode, active -> mode to active }
            .distinctUntilChanged()
            .flatMapLatest { (mode, active) ->
                val shouldListen = mode != PollingMode.ECO && active
                if (!shouldListen) {
                    // Either ECO (never listen) or gate closed (Settle). Synthetic linear rest.
                    callbackFlow {
                        trySend(
                            MotionSample(
                                timestampMillis = System.currentTimeMillis(),
                                x = 0.0,
                                y = 0.0,
                                z = 0.0,
                                isLinearAcceleration = true,
                            ),
                        )
                        awaitClose { }
                    }
                } else {
                    callbackFlow {
                        val sensor = accelerometer
                        if (sensor == null) {
                            awaitClose { }
                            return@callbackFlow
                        }
                        val sampling = mode.toMotionSamplingConfig()
                        val useLinear = sensor.type == Sensor.TYPE_LINEAR_ACCELERATION
                        val listener = object : SensorEventListener {
                            override fun onSensorChanged(event: SensorEvent) {
                                if (event.sensor.type != sensor.type) return
                                trySend(
                                    MotionSample(
                                        timestampMillis = System.currentTimeMillis(),
                                        x = event.values[0].toDouble(),
                                        y = event.values[1].toDouble(),
                                        z = event.values[2].toDouble(),
                                        isLinearAcceleration = useLinear,
                                    ),
                                )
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
}
