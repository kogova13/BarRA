package com.barra.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Runtime gate for the accelerometer listener.
 *
 * When `active == false`, [MotionDataSource] implementations are allowed to drop the
 * physical listener (emitting a single synthetic gravity sample so downstream combines
 * keep working), which lets the accelerometer and its wake line go idle. This is the
 * dominant accelerometer-related energy saver in RA/ALT while the device is stationary.
 *
 * The gate is driven by the barometer repository: sustained barometric calm → gate off;
 * any barometric movement → gate on. Re-arm happens before the user perceives motion
 * because barometric pressure changes precede small mechanical shakes in the lift
 * scenario the app is tuned for.
 *
 * Default value is `true` so anything that forgets to drive the gate behaves exactly
 * like the pre-gate code.
 */
interface MotionActivityGate {
    val active: Flow<Boolean>

    fun setActive(active: Boolean)
}

class DefaultMotionActivityGate(
    initialActive: Boolean = true,
) : MotionActivityGate {
    private val state = MutableStateFlow(initialActive)

    override val active: Flow<Boolean> = state.asStateFlow()

    override fun setActive(active: Boolean) {
        state.value = active
    }
}
