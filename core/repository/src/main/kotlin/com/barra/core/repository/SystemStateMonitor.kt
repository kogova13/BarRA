@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.barra.core.repository

import com.barra.core.model.BarometerRepository
import com.barra.core.model.DiagnosticLogger
import com.barra.core.model.PowerMode
import com.barra.core.model.PowerModeController
import com.barra.core.model.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import java.util.Locale

/**
 * Writes a periodic snapshot of RA state to [DiagnosticLogger].
 *
 * Energy policy:
 * - In non-RA modes (ECO, ALT_MEDIUM) the upstream subscription is NOT activated, so
 *   [BarometerRepository.observeRaAltitudeState] can park and its shared flow can die
 *   (WhileSubscribed). This avoids keeping the pressure pipeline hot just for logs.
 * - In RA we emit at most once per [SAMPLE_PERIOD_MS] to keep Room diagnostic_log writes
 *   bounded (~1 Hz) instead of the sensor rate (~20 Hz).
 */
class SystemStateMonitor(
    private val scope: CoroutineScope,
    private val logger: DiagnosticLogger,
    private val powerModeController: PowerModeController,
    private val barometerRepository: BarometerRepository,
    private val settingsRepository: SettingsRepository,
) {
    private var job: Job? = null

    fun start() {
        if (job != null) return
        val raLogFlow: Flow<String> = powerModeController.state
            .map { it.currentMode }
            .distinctUntilChanged()
            .flatMapLatest { mode ->
                if (mode != PowerMode.ROPE_ACTIVE) {
                    emptyFlow()
                } else {
                    combine(
                        powerModeController.state,
                        barometerRepository.observeRaAltitudeState().sample(SAMPLE_PERIOD_MS),
                        settingsRepository.settings,
                    ) { powerState, raState, settings ->
                        buildString {
                            append("mode=").append(powerState.currentMode.name)
                            append(" await=").append(powerState.awaitingUserConfirmation)
                            append(" raOutM=").append(String.format(Locale.US, "%.3f", raState.outputAltitudeMeters))
                            append(" raRawM=").append(String.format(Locale.US, "%.3f", raState.rawAltitudeMeters))
                            append(" clamp=").append(raState.isGradientClamped)
                            append(" strict=").append(raState.isStrictRealtime)
                            append(" rVs=").append(String.format(Locale.US, "%.3f", raState.outputVerticalSpeedMps))
                            append(" rtFlag=").append(settings.raStrictRealtimeEnabled)
                        }
                    }
                }
            }
        job = raLogFlow
            .onEach { line -> logger.d("SystemState", line) }
            .launchIn(scope)
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private companion object {
        private const val SAMPLE_PERIOD_MS = 1_000L
    }
}
