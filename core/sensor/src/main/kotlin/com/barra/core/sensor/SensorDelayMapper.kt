package com.barra.core.sensor

import com.barra.core.model.PollingMode

internal data class SensorSamplingConfig(
    val samplingPeriodUs: Int,
    val maxReportLatencyUs: Int,
)

/**
 * Barometer: weather/trend-friendly rates and batching (see [toSensorSamplingConfig]).
 */
internal fun PollingMode.toSensorSamplingConfig(): SensorSamplingConfig = when (this) {
    // ECO: 60 s period with 5 min FIFO batching. Trend aggregation in ECO writes one DB
    // row per minute anyway, so sampling faster than that only burns CPU; 5 min batching
    // allows the AP to sleep for minutes at a time between sensor wake-ups.
    PollingMode.ECO -> SensorSamplingConfig(
        samplingPeriodUs = 60_000_000,
        maxReportLatencyUs = 300_000_000,
    )
    // ALT: slower than precision, but still responsive in 1-5s horizon.
    PollingMode.PASSIVE -> SensorSamplingConfig(
        samplingPeriodUs = 1_000_000,
        maxReportLatencyUs = 5_000_000,
    )
    // ~5 Hz, live updates (no batching).
    PollingMode.PRECISION -> SensorSamplingConfig(
        samplingPeriodUs = 200_000,
        maxReportLatencyUs = 0,
    )
    // ~10 Hz rope/RA real-time mode with 200 ms hardware batching (typically 2 samples
    // per AP wake). Kalman uses continuous-time process noise integrated over sample dt,
    // so rate change self-corrects; responsiveness for a human moving at ≤1 m/s stays
    // well within perceptible latency. Lower wake rate roughly 4× vs. 20 Hz no-batch.
    PollingMode.ROPE -> SensorSamplingConfig(
        samplingPeriodUs = 100_000,
        maxReportLatencyUs = 200_000,
    )
}

/**
 * IMU for jerk / shock / Kalman assist: faster than barometer (doc: ≥50 Hz) when not ECO.
 * Hardware FIFO batching keeps AP wake rate low vs. wake-per-sample.
 */
internal fun PollingMode.toMotionSamplingConfig(): SensorSamplingConfig = when (this) {
    PollingMode.ECO -> SensorSamplingConfig(
        samplingPeriodUs = 60_000_000,
        maxReportLatencyUs = 300_000_000,
    )
    PollingMode.PASSIVE -> SensorSamplingConfig(
        samplingPeriodUs = 200_000,
        maxReportLatencyUs = 2_000_000,
    )
    PollingMode.PRECISION -> SensorSamplingConfig(
        samplingPeriodUs = 20_000,
        maxReportLatencyUs = 200_000,
    )
    PollingMode.ROPE -> SensorSamplingConfig(
        samplingPeriodUs = 20_000,
        maxReportLatencyUs = 200_000,
    )
}
