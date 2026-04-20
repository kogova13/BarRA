package com.barra.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface PowerModeController {
    val state: StateFlow<PowerModeState>
    val effectivePollingMode: Flow<PollingMode>

    suspend fun activateAltMedium(sourceScreen: PowerModeSourceScreen = PowerModeSourceScreen.ALT)

    suspend fun startRopeActive(
        durationMillis: Long,
        sourceScreen: PowerModeSourceScreen = PowerModeSourceScreen.RA,
        sourceAction: PowerModeSourceAction = PowerModeSourceAction.CUSTOM_P3,
    )

    suspend fun confirmContinuation()

    suspend fun returnToEco(
        sourceScreen: PowerModeSourceScreen = PowerModeSourceScreen.SYSTEM,
        sourceAction: PowerModeSourceAction = PowerModeSourceAction.MANUAL_ECO,
    )
}
