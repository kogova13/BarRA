package com.barra.core.model

/**
 * Sensor polling profile for energy/performance trade-offs.
 */
enum class PollingMode {
    /** Max battery savings, weather trend focused. */
    ECO,

    /** Balanced background/live profile for ordinary movement. */
    PASSIVE,

    /** Live precision mode (low latency). */
    PRECISION,

    /** Rope/RA live mode (lowest latency, highest sample rate). */
    ROPE,
}

fun PollingMode.isLowLatencyMode(): Boolean = this == PollingMode.PRECISION || this == PollingMode.ROPE
