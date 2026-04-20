@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.barra.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.AltitudeUnit
import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.AppLocaleOption
import com.barra.core.model.AppSettings
import com.barra.core.model.DevCenterStore
import com.barra.core.model.PowerMode
import com.barra.core.model.PowerModeController
import com.barra.core.model.PowerModeSourceAction
import com.barra.core.model.PowerModeSourceScreen
import com.barra.core.model.PressureUnit
import com.barra.core.model.RaTestPreset
import com.barra.core.model.SettingsRepository
import com.barra.core.model.TargetSoundMode
import com.barra.core.model.TargetVoiceUnit
import com.barra.core.model.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    powerModeController: PowerModeController,
    modifier: Modifier = Modifier,
) {
    val s by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)
    val powerModeState by powerModeController.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var showFilterSubmenu by remember { mutableStateOf(false) }
    var showPowerTimersSubmenu by remember { mutableStateOf(false) }
    LaunchedEffect(s, showFilterSubmenu) {
        DevCenterStore.updateSection(
            "Settings filters",
            buildString {
                appendLine("powerMode(settings)=${s.powerMode.name}")
                appendLine("powerMode(runtime)=${powerModeState.currentMode.name}")
                appendLine("analysisWindowHours=${s.analysisWindowHours}")
                appendLine("submenuOpen=$showFilterSubmenu")
                appendLine("median=${s.medianWindowSize} iirAlpha=${"%.3f".format(s.iirAlpha)}")
                appendLine("shock=${"%.2f".format(s.shockThresholdMps2)} jerkThr=${"%.2f".format(s.jerkThresholdMps3)} holdMs=${s.jerkHoldMillis}")
                appendLine("baroSlowIir=${"%.3f".format(s.baroSlowIirAlpha)} freezeMove=${s.baroFreezeWhenMoving} movingSlope=${"%.2f".format(s.baroMovingSlopeFactor)}")
                appendLine("raSpikeVs=${"%.2f".format(s.ropeSpikeVsThresholdMps)} raFreezeMs=${s.ropeShockFreezeMs} strictRt=${s.raStrictRealtimeEnabled}")
                appendLine(
                    "zuptVarMax=${"%.3f".format(s.raZuptLinzVarMax)} zuptHoldMs=${s.raZuptHoldMs} zuptRV=${"%.4f".format(s.raZuptMeasurementRV)} jerkRAlpha=${"%.4f".format(s.raJerkRVarAlpha)}",
                )
                appendLine(
                    "Rmult shockMax=${"%.1f".format(s.raShockRMaxMultiplier)} shockMod=${"%.1f".format(s.raShockRModerateMultiplier)} " +
                        "burstMax=${"%.1f".format(s.raBurstRMaxMultiplier)} burstTaper=${"%.1f".format(s.raBurstRTaperMultiplier)}",
                )
                appendLine("pressureSpikeJumpM=${"%.3f".format(s.raPressureSpikeJumpM)} pressureSpikeIgnoreMs=${s.raPressureSpikeIgnoreMs}")
                appendLine("raShockStreakCap=${s.raShockStreakCap} raShockStaleResetMs=${s.raShockStaleResetMs}")
                appendLine("raGradientClampMaxVsMps=${"%.2f".format(s.raGradientClampMaxVsMps)} raPostKalmanShockStepM=${"%.3f".format(s.raPostKalmanShockMaxStepM)}")
                appendLine("raKalmanSigmaM=${"%.3f".format(s.ropeKalmanMeasurementSigmaM)} raKalmanSigmaA=${"%.2f".format(s.ropeKalmanProcessAccelSigmaMps2)}")
                appendLine("targetMode=${s.targetSoundMode} voiceUnit=${s.targetVoiceUnit} floorStep=${s.targetVoiceFloorStep} arrive=${s.targetArrivalThresholdM}")
            },
        )
    }

    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = s.themeMode == mode,
                        onClick = { scope.launch { settingsRepository.setThemeMode(mode) } },
                        label = { Text(themeModeLabel(mode)) },
                    )
                }
            }
            RowSwitch(
                title = stringResource(R.string.settings_dynamic_colors),
                subtitle = if (dynamicSupported) {
                    stringResource(R.string.settings_dynamic_colors_sub)
                } else {
                    stringResource(R.string.settings_dynamic_colors_unsupported)
                },
                checked = s.dynamicColorsEnabled && dynamicSupported,
                onCheckedChange = { scope.launch { settingsRepository.setDynamicColorsEnabled(it) } },
                enabled = dynamicSupported,
            )
            RowSwitch(
                title = stringResource(R.string.settings_glass),
                subtitle = stringResource(R.string.settings_glass_sub),
                checked = s.glassEffectEnabled,
                onCheckedChange = { scope.launch { settingsRepository.setGlassEffectEnabled(it) } },
            )

            HorizontalDivider()
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppLocaleOption.entries.forEach { loc ->
                    FilterChip(
                        selected = s.appLocale == loc,
                        onClick = { scope.launch { settingsRepository.setAppLocale(loc) } },
                        label = { Text(localeLabel(loc)) },
                    )
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.settings_units), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.settings_pressure), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PressureUnit.entries.forEach { u ->
                    FilterChip(
                        selected = s.pressureUnit == u,
                        onClick = { scope.launch { settingsRepository.setPressureUnit(u) } },
                        label = { Text(pressureUnitShort(u)) },
                    )
                }
            }
            Text(stringResource(R.string.settings_altitude), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AltitudeUnit.entries.forEach { u ->
                    FilterChip(
                        selected = s.altitudeUnit == u,
                        onClick = { scope.launch { settingsRepository.setAltitudeUnit(u) } },
                        label = { Text(altitudeUnitShort(u)) },
                    )
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.settings_power), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.settings_power_mode), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PowerMode.entries.forEach { mode ->
                    FilterChip(
                        selected = powerModeState.currentMode == mode,
                        onClick = {
                            scope.launch {
                                when (mode) {
                                    PowerMode.ECO -> powerModeController.returnToEco(
                                        sourceScreen = PowerModeSourceScreen.SETTINGS,
                                        sourceAction = PowerModeSourceAction.MANUAL_ECO,
                                    )
                                    PowerMode.ALT_MEDIUM -> powerModeController.activateAltMedium(
                                        sourceScreen = PowerModeSourceScreen.SETTINGS,
                                    )
                                    PowerMode.ROPE_ACTIVE -> powerModeController.startRopeActive(
                                        durationMillis = s.ropeShortSessionMinutes * 60_000L,
                                        sourceScreen = PowerModeSourceScreen.SETTINGS,
                                        sourceAction = PowerModeSourceAction.CUSTOM_P3,
                                    )
                                }
                            }
                        },
                        label = { Text(powerModeLabel(mode)) },
                    )
                }
            }
            Text(stringResource(R.string.settings_power_timers_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.settings_power_timers_sub), style = MaterialTheme.typography.bodySmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = showPowerTimersSubmenu,
                    onClick = { showPowerTimersSubmenu = !showPowerTimersSubmenu },
                    label = {
                        Text(
                            if (showPowerTimersSubmenu) {
                                stringResource(R.string.settings_hide)
                            } else {
                                stringResource(R.string.settings_show)
                            },
                        )
                    },
                )
            }
            if (showPowerTimersSubmenu) {
                Text(stringResource(R.string.settings_power_alt_reminder), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(30, 60, 90, 120).forEach { value ->
                        FilterChip(
                            selected = s.altMediumReminderMinutes == value,
                            onClick = { scope.launch { settingsRepository.setAltMediumReminderMinutes(value) } },
                            label = { Text("${value}m") },
                        )
                    }
                }
                Text(stringResource(R.string.settings_power_rope_reminder), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 10, 15, 20, 30).forEach { value ->
                        FilterChip(
                            selected = s.ropeActiveReminderMinutes == value,
                            onClick = { scope.launch { settingsRepository.setRopeActiveReminderMinutes(value) } },
                            label = { Text("${value}m") },
                        )
                    }
                }
                Text(stringResource(R.string.settings_power_confirm_timeout), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1, 2, 3, 5).forEach { value ->
                        FilterChip(
                            selected = s.powerModeConfirmationTimeoutMinutes == value,
                            onClick = { scope.launch { settingsRepository.setPowerModeConfirmationTimeoutMinutes(value) } },
                            label = { Text("${value}m") },
                        )
                    }
                }
                RowSwitch(
                    title = stringResource(R.string.settings_bg_tracking_eco),
                    subtitle = stringResource(R.string.settings_bg_tracking_eco_sub),
                    checked = s.backgroundTrackingEnabled,
                    onCheckedChange = { scope.launch { settingsRepository.setBackgroundTrackingEnabled(it) } },
                )
                Text(stringResource(R.string.settings_power_rope_short_session), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 10, 15, 20, 30).forEach { value ->
                        FilterChip(
                            selected = s.ropeShortSessionMinutes == value,
                            onClick = { scope.launch { settingsRepository.setRopeShortSessionMinutes(value) } },
                            label = { Text("${value}m") },
                        )
                    }
                }
                Text(stringResource(R.string.settings_power_rope_quick_durations), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 10, 15, 20, 30, 45, 60).forEach { value ->
                        val selected = value in s.ropeQuickDurationsMinutes
                        FilterChip(
                            selected = selected,
                            onClick = {
                                scope.launch {
                                    val next = if (selected) {
                                        s.ropeQuickDurationsMinutes - value
                                    } else {
                                        s.ropeQuickDurationsMinutes + value
                                    }
                                    settingsRepository.setRopeQuickDurationsMinutes(next)
                                }
                            },
                            label = { Text("${value}m") },
                        )
                    }
                }
            }
            Text(stringResource(R.string.settings_target_sound_mode), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TargetSoundMode.entries.forEach { mode ->
                    FilterChip(
                        selected = s.targetSoundMode == mode,
                        onClick = { scope.launch { settingsRepository.setTargetSoundMode(mode) } },
                        label = { Text(targetSoundModeLabel(mode)) },
                    )
                }
            }
            Text(stringResource(R.string.settings_target_voice_units), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TargetVoiceUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = s.targetVoiceUnit == unit,
                        onClick = { scope.launch { settingsRepository.setTargetVoiceUnit(unit) } },
                        label = {
                            Text(
                                when (unit) {
                                    TargetVoiceUnit.DISTANCE -> stringResource(R.string.settings_target_voice_units_distance)
                                    TargetVoiceUnit.FLOORS -> stringResource(R.string.settings_target_voice_units_floors)
                                },
                            )
                        },
                    )
                }
            }
            if (s.targetVoiceUnit == TargetVoiceUnit.FLOORS) {
                Text(stringResource(R.string.settings_target_voice_floor_step), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1, 2, 3).forEach { step ->
                        FilterChip(
                            selected = s.targetVoiceFloorStep == step,
                            onClick = { scope.launch { settingsRepository.setTargetVoiceFloorStep(step) } },
                            label = {
                                Text(
                                    when (step) {
                                        1 -> stringResource(R.string.settings_target_voice_floor_step_each)
                                        2 -> stringResource(R.string.settings_target_voice_floor_step_second)
                                        else -> stringResource(R.string.settings_target_voice_floor_step_third)
                                    },
                                )
                            },
                        )
                    }
                }
            }
            Text(stringResource(R.string.settings_target_arrival_threshold), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0.5f, 1f, 2f, 3f).forEach { value ->
                    FilterChip(
                        selected = kotlin.math.abs(s.targetArrivalThresholdM - value) < 0.01f,
                        onClick = { scope.launch { settingsRepository.setTargetArrivalThresholdM(value) } },
                        label = { Text("${value}m") },
                    )
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.settings_filters_row_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.settings_filters_row_sub), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = showFilterSubmenu,
                    onClick = { showFilterSubmenu = !showFilterSubmenu },
                    label = { Text(if (showFilterSubmenu) "Hide" else "Show") },
                )
            }
            if (showFilterSubmenu) {
                Text(stringResource(R.string.filters_profiles_title), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(PowerMode.ECO, PowerMode.ALT_MEDIUM, PowerMode.ROPE_ACTIVE).forEach { mode ->
                        FilterChip(
                            selected = false,
                            onClick = { scope.launch { settingsRepository.applyPowerModeFilterPreset(mode) } },
                            label = { Text(powerModeLabel(mode)) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.filters_profile_hint_eco),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.filters_profile_hint_alt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.filters_profile_hint_ra),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.filters_ra_test_presets_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.filters_ra_test_presets_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RaTestPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { scope.launch { settingsRepository.applyRaTestPreset(preset) } },
                            label = { Text(raTestPresetLabel(preset)) },
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { scope.launch { settingsRepository.saveAdvancedFiltersSnapshot() } },
                        label = { Text(stringResource(R.string.filters_save_profile)) },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { scope.launch { settingsRepository.restoreAdvancedFiltersSnapshot() } },
                        label = { Text(stringResource(R.string.filters_restore_profile)) },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { scope.launch { settingsRepository.resetAdvancedFiltersToDefault() } },
                        label = { Text(stringResource(R.string.filters_reset_defaults)) },
                    )
                }
                Text(stringResource(R.string.filters_median), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(3, 5, 7, 9, 11, 13, 15).forEach { value ->
                        FilterChip(
                            selected = s.medianWindowSize == value,
                            onClick = { scope.launch { settingsRepository.setMedianWindowSize(value) } },
                            label = { Text(value.toString()) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_iir_alt, s.iirAlpha), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.15, 0.25, 0.35, 0.50).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.iirAlpha - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setIirAlpha(value) } },
                            label = { Text(String.format("%.2f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_shock, s.shockThresholdMps2), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(10.0, 12.0, 15.0, 16.0, 18.0, 20.0, 25.0).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.shockThresholdMps2 - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setShockThresholdMps2(value) } },
                            label = { Text(value.toInt().toString()) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_shock_streak_cap), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(60, 120, 200, 500).forEach { value ->
                        FilterChip(
                            selected = s.raShockStreakCap == value,
                            onClick = { scope.launch { settingsRepository.setRaShockStreakCap(value) } },
                            label = { Text(value.toString()) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_shock_stale_reset), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val staleOff = stringResource(R.string.filters_ra_shock_stale_off)
                    listOf(
                        0 to staleOff,
                        3_000 to "3s",
                        4_000 to "4s",
                        5_000 to "5s",
                        10_000 to "10s",
                        30_000 to "30s",
                        60_000 to "60s",
                        120_000 to "120s",
                    ).forEach { (ms, label) ->
                        FilterChip(
                            selected = s.raShockStaleResetMs == ms,
                            onClick = { scope.launch { settingsRepository.setRaShockStaleResetMs(ms) } },
                            label = { Text(label) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_iir_baro, s.baroSlowIirAlpha), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.02, 0.035, 0.05, 0.08).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.baroSlowIirAlpha - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setBaroSlowIirAlpha(value) } },
                            label = { Text(String.format("%.3f", value)) },
                        )
                    }
                }
                RowSwitch(
                    title = stringResource(R.string.filters_baro_freeze_moving),
                    subtitle = stringResource(R.string.filters_baro_freeze_moving_sub),
                    checked = s.baroFreezeWhenMoving,
                    onCheckedChange = { scope.launch { settingsRepository.setBaroFreezeWhenMoving(it) } },
                )
                Text(
                    stringResource(R.string.filters_baro_moving_slope_factor, s.baroMovingSlopeFactor),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1.0, 1.5, 2.0, 2.5).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.baroMovingSlopeFactor - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setBaroMovingSlopeFactor(value) } },
                            label = { Text(String.format("%.1f", value)) },
                        )
                    }
                }
                Text(
                    "RA Kalman σz (m): ${String.format("%.3f", s.ropeKalmanMeasurementSigmaM)}",
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.010, 0.017, 0.025, 0.035, 0.050).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.ropeKalmanMeasurementSigmaM - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRopeKalmanMeasurementSigmaM(value) } },
                            label = { Text(String.format("%.3f", value)) },
                        )
                    }
                }
                Text(
                    "RA Kalman σa (m/s²): ${String.format("%.2f", s.ropeKalmanProcessAccelSigmaMps2)}",
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.20, 0.35, 0.50, 0.75, 1.00).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.ropeKalmanProcessAccelSigmaMps2 - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRopeKalmanProcessAccelSigmaMps2(value) } },
                            label = { Text(String.format("%.2f", value)) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.filters_ra_gradient_clamp_vs, s.raGradientClampMaxVsMps),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1.8, 2.5, 3.0, 3.5, 5.0, 6.0).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raGradientClampMaxVsMps - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaGradientClampMaxVsMps(value) } },
                            label = { Text(String.format("%.1f", value)) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.filters_ra_post_kalman_shock_step, s.raPostKalmanShockMaxStepM),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.28, 0.4, 0.5, 0.55, 0.8).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raPostKalmanShockMaxStepM - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaPostKalmanShockMaxStepM(value) } },
                            label = { Text(String.format("%.2f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_rope_freeze_ms), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(700, 800, 900, 1000, 1200, 1400).forEach { value ->
                        FilterChip(
                            selected = s.ropeShockFreezeMs == value,
                            onClick = { scope.launch { settingsRepository.setRopeShockFreezeMs(value) } },
                            label = { Text(value.toString()) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_spike_vs), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1.2, 1.4, 1.6, 1.8, 2.0, 2.4).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.ropeSpikeVsThresholdMps - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRopeSpikeVsThresholdMps(value) } },
                            label = { Text(String.format("%.1f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_zupt_linz_var), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.45, 0.55, 0.65, 0.85, 1.0).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raZuptLinzVarMax - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaZuptLinzVarMax(value) } },
                            label = { Text(String.format("%.2f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_zupt_hold_ms), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(200, 300, 350, 400, 500, 600, 650, 700, 800).forEach { value ->
                        FilterChip(
                            selected = s.raZuptHoldMs == value,
                            onClick = { scope.launch { settingsRepository.setRaZuptHoldMs(value) } },
                            label = { Text(value.toString()) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_zupt_meas_rv), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.008, 0.012, 0.018, 0.025).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raZuptMeasurementRV - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaZuptMeasurementRV(value) } },
                            label = { Text(String.format("%.3f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_jerk_r_alpha), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.008, 0.012, 0.018, 0.025).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raJerkRVarAlpha - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaJerkRVarAlpha(value) } },
                            label = { Text(String.format("%.3f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_shock_r_max), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(4.0, 6.0, 8.0, 10.0, 15.0, 20.0).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raShockRMaxMultiplier - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaShockRMaxMultiplier(value) } },
                            label = { Text(String.format("%.0f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_shock_r_moderate), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(2.0, 2.5, 3.0, 4.0, 5.0, 6.0).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raShockRModerateMultiplier - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaShockRModerateMultiplier(value) } },
                            label = { Text(String.format("%.1f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_burst_r_max), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15.0, 20.0, 25.0, 30.0, 40.0, 50.0).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raBurstRMaxMultiplier - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaBurstRMaxMultiplier(value) } },
                            label = { Text(String.format("%.0f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_burst_r_taper), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(4.0, 6.0, 8.0, 10.0, 12.0, 15.0).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raBurstRTaperMultiplier - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaBurstRTaperMultiplier(value) } },
                            label = { Text(String.format("%.0f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_pressure_spike_jump), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.38, 0.42, 0.50, 0.52, 0.58, 0.62).forEach { value ->
                        FilterChip(
                            selected = kotlin.math.abs(s.raPressureSpikeJumpM - value) < 0.0001,
                            onClick = { scope.launch { settingsRepository.setRaPressureSpikeJumpM(value) } },
                            label = { Text(String.format("%.2f", value)) },
                        )
                    }
                }
                Text(stringResource(R.string.filters_ra_pressure_spike_ignore_ms), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(220, 280, 300, 350, 420).forEach { value ->
                        FilterChip(
                            selected = s.raPressureSpikeIgnoreMs == value,
                            onClick = { scope.launch { settingsRepository.setRaPressureSpikeIgnoreMs(value) } },
                            label = { Text(value.toString()) },
                        )
                    }
                }
                RowSwitch(
                    title = stringResource(R.string.filters_ra_strict_realtime),
                    subtitle = stringResource(R.string.filters_ra_strict_realtime_sub),
                    checked = s.raStrictRealtimeEnabled,
                    onCheckedChange = { scope.launch { settingsRepository.setRaStrictRealtimeEnabled(it) } },
                )
            }
        }
    }
}

@Composable
private fun raTestPresetLabel(preset: RaTestPreset): String = when (preset) {
    RaTestPreset.BALANCED_START -> stringResource(R.string.filters_ra_test_balanced)
    RaTestPreset.ROPE_ACCESS_YOYO -> stringResource(R.string.filters_ra_test_rope_yoyo)
    RaTestPreset.LIFT_RESPONSIVE -> stringResource(R.string.filters_ra_test_lift)
    RaTestPreset.AGGRESSIVE_NOISE -> stringResource(R.string.filters_ra_test_aggressive)
    RaTestPreset.SCREEN_TAPS -> stringResource(R.string.filters_ra_test_screen_taps)
    RaTestPreset.STRICT_DIAGNOSTIC -> stringResource(R.string.filters_ra_test_strict)
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
    ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
    ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
    ThemeMode.ENGINEERING -> stringResource(R.string.settings_theme_engineering)
}

@Composable
private fun localeLabel(loc: AppLocaleOption): String = when (loc) {
    AppLocaleOption.SYSTEM -> stringResource(R.string.locale_system)
    AppLocaleOption.ENGLISH -> stringResource(R.string.locale_en)
    AppLocaleOption.RUSSIAN -> stringResource(R.string.locale_ru)
    AppLocaleOption.FRENCH -> stringResource(R.string.locale_fr)
    AppLocaleOption.SPANISH -> stringResource(R.string.locale_es)
}

@Composable
private fun powerModeLabel(mode: PowerMode): String = when (mode) {
    PowerMode.ECO -> stringResource(R.string.power_mode_eco)
    PowerMode.ALT_MEDIUM -> stringResource(R.string.power_mode_alt_medium)
    PowerMode.ROPE_ACTIVE -> stringResource(R.string.power_mode_rope_active)
}

@Composable
private fun targetSoundModeLabel(mode: TargetSoundMode): String = when (mode) {
    TargetSoundMode.VOICE -> stringResource(R.string.target_sound_voice)
    TargetSoundMode.BEEP -> stringResource(R.string.target_sound_beep)
    TargetSoundMode.OFF -> stringResource(R.string.target_sound_off)
}

@Composable
private fun pressureUnitShort(unit: PressureUnit): String = when (unit) {
    PressureUnit.HPA -> stringResource(R.string.unit_hpa)
    PressureUnit.MMHG -> stringResource(R.string.unit_mmhg)
    PressureUnit.INHG -> stringResource(R.string.unit_inhg)
}

@Composable
private fun altitudeUnitShort(unit: AltitudeUnit): String = when (unit) {
    AltitudeUnit.METERS -> stringResource(R.string.unit_m)
    AltitudeUnit.FEET -> stringResource(R.string.unit_ft)
}

@Composable
private fun RowSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        }
    }
}
