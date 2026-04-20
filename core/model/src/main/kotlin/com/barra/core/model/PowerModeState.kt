package com.barra.core.model

data class PowerModeState(
    val currentMode: PowerMode,
    val enteredAtMillis: Long,
    val expiresAtMillis: Long? = null,
    val lastReminderAtMillis: Long? = null,
    val awaitingUserConfirmation: Boolean = false,
    val confirmationDeadlineAtMillis: Long? = null,
    val lastUserAckAtMillis: Long? = null,
    val sourceScreen: PowerModeSourceScreen = PowerModeSourceScreen.SYSTEM,
    val sourceAction: PowerModeSourceAction = PowerModeSourceAction.APP_START,
    val ropeSessionDurationMillis: Long? = null,
    val ropeSessionRemainingMillis: Long? = null,
)

enum class PowerModeSourceScreen {
    ALT,
    RA,
    SETTINGS,
    SYSTEM,
}

enum class PowerModeSourceAction {
    APP_START,
    ALT_MEDIUM_SELECT,
    SHORT_P3,
    CUSTOM_P3,
    MANUAL_ECO,
    AUTO_TIMEOUT,
    AUTO_FALLBACK,
    USER_ACK,
}
