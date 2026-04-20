package com.barra.core.repository

import com.barra.core.model.AppSettings
import com.barra.core.model.PowerMode
import com.barra.core.model.PowerModeController
import com.barra.core.model.PowerModeSourceAction
import com.barra.core.model.PowerModeSourceScreen
import com.barra.core.model.PowerModeState
import com.barra.core.model.PollingMode
import com.barra.core.model.RopeSessionController
import com.barra.core.model.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DefaultPowerModeController(
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    private val ropeSessionController: RopeSessionController,
) : PowerModeController {

    private val settingsState = settingsRepository.settings
        .stateIn(scope, SharingStarted.Eagerly, AppSettings.Default)
    private val activeSessionIdState = ropeSessionController.activeSessionId
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val _state = MutableStateFlow(
        PowerModeState(
            currentMode = PowerMode.ECO,
            enteredAtMillis = System.currentTimeMillis(),
        ),
    )
    override val state: StateFlow<PowerModeState> = _state

    override val effectivePollingMode: Flow<PollingMode> = state
        .map { current ->
            when (current.currentMode) {
                PowerMode.ECO -> PollingMode.ECO
                PowerMode.ALT_MEDIUM -> PollingMode.PASSIVE
                PowerMode.ROPE_ACTIVE -> PollingMode.ROPE
            }
        }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, PollingMode.ECO)

    init {
        scope.launch {
            settingsRepository.setPowerMode(PowerMode.ECO)
        }
        scope.launch {
            while (isActive) {
                delay(1_000)
                tick(System.currentTimeMillis())
            }
        }
    }

    override suspend fun activateAltMedium(sourceScreen: PowerModeSourceScreen) {
        val now = System.currentTimeMillis()
        _state.value = PowerModeState(
            currentMode = PowerMode.ALT_MEDIUM,
            enteredAtMillis = now,
            lastUserAckAtMillis = now,
            sourceScreen = sourceScreen,
            sourceAction = PowerModeSourceAction.ALT_MEDIUM_SELECT,
        )
        settingsRepository.setPowerMode(PowerMode.ALT_MEDIUM)
        stopRopeSessionIfNeeded()
    }

    override suspend fun startRopeActive(
        durationMillis: Long,
        sourceScreen: PowerModeSourceScreen,
        sourceAction: PowerModeSourceAction,
    ) {
        val now = System.currentTimeMillis()
        val safeDuration = durationMillis.coerceAtLeast(60_000L)
        _state.value = PowerModeState(
            currentMode = PowerMode.ROPE_ACTIVE,
            enteredAtMillis = now,
            expiresAtMillis = now + safeDuration,
            lastUserAckAtMillis = now,
            sourceScreen = sourceScreen,
            sourceAction = sourceAction,
            ropeSessionDurationMillis = safeDuration,
            ropeSessionRemainingMillis = safeDuration,
        )
        settingsRepository.setPowerMode(PowerMode.ROPE_ACTIVE)
        if (activeSessionIdState.value == null) {
            ropeSessionController.startSession()
        }
    }

    override suspend fun confirmContinuation() {
        val current = _state.value
        val now = System.currentTimeMillis()
        _state.value = current.copy(
            awaitingUserConfirmation = false,
            confirmationDeadlineAtMillis = null,
            lastUserAckAtMillis = now,
            sourceAction = PowerModeSourceAction.USER_ACK,
        )
    }

    override suspend fun returnToEco(
        sourceScreen: PowerModeSourceScreen,
        sourceAction: PowerModeSourceAction,
    ) {
        val now = System.currentTimeMillis()
        _state.value = PowerModeState(
            currentMode = PowerMode.ECO,
            enteredAtMillis = now,
            sourceScreen = sourceScreen,
            sourceAction = sourceAction,
        )
        settingsRepository.setPowerMode(PowerMode.ECO)
        stopRopeSessionIfNeeded()
    }

    private suspend fun tick(now: Long) {
        val current = _state.value
        when (current.currentMode) {
            PowerMode.ECO -> {
                val remaining = current.ropeSessionRemainingMillis
                if (remaining != null && remaining != 0L) {
                    _state.value = current.copy(ropeSessionRemainingMillis = 0L)
                }
            }

            PowerMode.ALT_MEDIUM -> {
                val reminderIntervalMs = settingsState.value.altMediumReminderMinutes * 60_000L
                val lastTouch = current.lastUserAckAtMillis ?: current.enteredAtMillis
                if (now - lastTouch >= reminderIntervalMs && current.lastReminderAtMillis != now) {
                    _state.value = current.copy(lastReminderAtMillis = now)
                }
            }

            PowerMode.ROPE_ACTIVE -> {
                val settings = settingsState.value
                val expiresAt = current.expiresAtMillis
                val remaining = expiresAt?.minus(now)?.coerceAtLeast(0L)
                if (remaining != null && remaining != current.ropeSessionRemainingMillis) {
                    _state.value = _state.value.copy(ropeSessionRemainingMillis = remaining)
                }
                if (expiresAt != null && now >= expiresAt) {
                    returnToEco(
                        sourceScreen = PowerModeSourceScreen.SYSTEM,
                        sourceAction = PowerModeSourceAction.AUTO_TIMEOUT,
                    )
                    return
                }

                val reminderIntervalMs = settings.ropeActiveReminderMinutes * 60_000L
                val confirmTimeoutMs = settings.powerModeConfirmationTimeoutMinutes * 60_000L
                val lastTouch = current.lastUserAckAtMillis ?: current.enteredAtMillis
                if (!current.awaitingUserConfirmation && now - lastTouch >= reminderIntervalMs) {
                    _state.value = _state.value.copy(
                        lastReminderAtMillis = now,
                        awaitingUserConfirmation = true,
                        confirmationDeadlineAtMillis = now + confirmTimeoutMs,
                    )
                    return
                }
                val deadline = current.confirmationDeadlineAtMillis
                if (current.awaitingUserConfirmation && deadline != null && now >= deadline) {
                    returnToEco(
                        sourceScreen = PowerModeSourceScreen.SYSTEM,
                        sourceAction = PowerModeSourceAction.AUTO_FALLBACK,
                    )
                }
            }
        }
    }

    private suspend fun stopRopeSessionIfNeeded() {
        val activeId = activeSessionIdState.value
        if (activeId != null) {
            ropeSessionController.endSession()
        }
    }
}
