package com.barra.core.model

enum class RopeAlertKind {
    TARGET_ALTITUDE,
    SPEED_THRESHOLD,
    RAPID_PRESSURE_DROP,
    OBJECT_ZERO_RETURN,
}

/**
 * Runtime rope-mode alerting (foreground service / UI). Thresholds live in settings or dedicated config later.
 */
data class RopeAlertState(
    val ropeModeActive: Boolean,
    val alertsEnabled: Boolean,
    val lastTriggered: Set<RopeAlertKind>,
    val updatedAtMillis: Long,
)
