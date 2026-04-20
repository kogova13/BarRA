package com.barra.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barra.core.model.AltitudeUnit
import com.barra.core.model.AppLocaleOption
import com.barra.core.model.AppSettings
import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.PowerMode
import com.barra.core.model.RaTestPreset
import com.barra.core.model.PressureUnit
import com.barra.core.model.RaTapeStyle
import com.barra.core.model.SettingsRepository
import com.barra.core.model.TargetSoundMode
import com.barra.core.model.TargetVoiceUnit
import com.barra.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.enumValueOf
import java.io.IOException

class DataStoreSettingsRepository(
    context: Context,
) : SettingsRepository {

    private val dataStore = context.applicationContext.barraDataStore

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { it.toAppSettings() }
        .distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setDynamicColorsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setGlassEffectEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GLASS_EFFECT] = enabled }
    }

    override suspend fun setAppLocale(locale: AppLocaleOption) {
        dataStore.edit { it[Keys.APP_LOCALE] = locale.name }
    }

    override suspend fun setPressureUnit(unit: PressureUnit) {
        dataStore.edit { it[Keys.PRESSURE_UNIT] = unit.name }
    }

    override suspend fun setAltitudeUnit(unit: AltitudeUnit) {
        dataStore.edit { it[Keys.ALTITUDE_UNIT] = unit.name }
    }

    override suspend fun setAnalysisWindowHours(hours: Int) {
        val h = AnalysisWindowHours.coerce(hours)
        dataStore.edit { it[Keys.ANALYSIS_WINDOW_HOURS] = h }
    }

    override suspend fun setPowerMode(mode: PowerMode) {
        dataStore.edit { it[Keys.POWER_MODE] = mode.name }
    }

    override suspend fun setAltMediumReminderMinutes(value: Int) {
        dataStore.edit { it[Keys.ALT_MEDIUM_REMINDER_MIN] = value }
    }

    override suspend fun setRopeActiveReminderMinutes(value: Int) {
        dataStore.edit { it[Keys.ROPE_ACTIVE_REMINDER_MIN] = value }
    }

    override suspend fun setPowerModeConfirmationTimeoutMinutes(value: Int) {
        dataStore.edit { it[Keys.POWER_CONFIRM_TIMEOUT_MIN] = value }
    }

    override suspend fun setRopeShortSessionMinutes(value: Int) {
        dataStore.edit { it[Keys.ROPE_SHORT_SESSION_MIN] = value }
    }

    override suspend fun setRopeQuickDurationsMinutes(values: List<Int>) {
        val sanitized = values.map { it.coerceIn(1, 240) }.distinct().sorted().joinToString(",")
        dataStore.edit { it[Keys.ROPE_QUICK_DURATIONS] = sanitized }
    }

    override suspend fun setTargetSoundMode(mode: TargetSoundMode) {
        dataStore.edit { it[Keys.TARGET_SOUND_MODE] = mode.name }
    }

    override suspend fun setTargetDistanceThresholdsMeters(values: List<Int>) {
        val sanitized = values.map { it.coerceIn(1, 500) }.distinct().sortedDescending().joinToString(",")
        dataStore.edit { it[Keys.TARGET_THRESHOLDS_M] = sanitized }
    }

    override suspend fun setTargetVoiceUnit(unit: TargetVoiceUnit) {
        dataStore.edit { it[Keys.TARGET_VOICE_UNIT] = unit.name }
    }

    override suspend fun setTargetVoiceFloorStep(step: Int) {
        dataStore.edit { it[Keys.TARGET_VOICE_FLOOR_STEP] = step.coerceIn(1, 3) }
    }

    override suspend fun setTargetArrivalThresholdM(value: Float) {
        dataStore.edit { it[Keys.TARGET_ARRIVAL_THRESHOLD_M] = value }
    }

    override suspend fun setMedianWindowSize(size: Int) {
        dataStore.edit { it[Keys.MEDIAN_WINDOW_SIZE] = size }
    }

    override suspend fun setIirAlpha(alpha: Double) {
        dataStore.edit { it[Keys.IIR_ALPHA] = alpha.toFloat() }
    }

    override suspend fun setShockThresholdMps2(threshold: Double) {
        dataStore.edit { it[Keys.SHOCK_THRESHOLD] = threshold.toFloat() }
    }

    override suspend fun setJerkThresholdMps3(threshold: Double) {
        dataStore.edit { it[Keys.JERK_THRESHOLD_MPS3] = threshold.toFloat() }
    }

    override suspend fun setJerkHoldMillis(value: Int) {
        dataStore.edit { it[Keys.JERK_HOLD_MS] = value }
    }

    override suspend fun setBaroSlowIirAlpha(alpha: Double) {
        dataStore.edit { it[Keys.BARO_SLOW_IIR_ALPHA] = alpha.toFloat() }
    }

    override suspend fun setBaroInputMaxSlopeHpaPerSec(value: Double) {
        dataStore.edit { it[Keys.BARO_MAX_SLOPE_HPA_S] = value.toFloat() }
    }

    override suspend fun setBaroStationaryAccelToleranceMps2(value: Double) {
        dataStore.edit { it[Keys.BARO_STATIONARY_ACCEL_TOL] = value.toFloat() }
    }

    override suspend fun setBaroFreezeWhenMoving(enabled: Boolean) {
        dataStore.edit { it[Keys.BARO_FREEZE_WHEN_MOVING] = enabled }
    }

    override suspend fun setBaroMovingSlopeFactor(value: Double) {
        dataStore.edit { it[Keys.BARO_MOVING_SLOPE_FACTOR] = value.toFloat() }
    }

    override suspend fun setBaroAltitudeDisplaySmoothingAlpha(alpha: Double) {
        dataStore.edit { it[Keys.BARO_ALT_DISPLAY_SMOOTH] = alpha.toFloat() }
    }

    override suspend fun setAltAltitudeDisplaySmoothingAlpha(alpha: Double) {
        dataStore.edit { it[Keys.ALT_ALT_DISPLAY_SMOOTH] = alpha.toFloat() }
    }

    override suspend fun setRopeStationaryVsThresholdMps(value: Double) {
        dataStore.edit { it[Keys.ROPE_STATIONARY_VS_THR] = value.toFloat() }
    }

    override suspend fun setRopeStationaryClampM(value: Double) {
        dataStore.edit { it[Keys.ROPE_STATIONARY_CLAMP_M] = value.toFloat() }
    }

    override suspend fun setRopeFloorDebounceMs(value: Int) {
        dataStore.edit { it[Keys.ROPE_FLOOR_DEBOUNCE_MS] = value }
    }

    override suspend fun setRopeAlarmDebounceMs(value: Int) {
        dataStore.edit { it[Keys.ROPE_ALARM_DEBOUNCE_MS] = value }
    }

    override suspend fun setRopePostCalibrateLockMs(value: Int) {
        dataStore.edit { it[Keys.ROPE_POST_CALIBRATE_LOCK_MS] = value }
    }

    override suspend fun setRopeShockFreezeMs(value: Int) {
        dataStore.edit { it[Keys.ROPE_SHOCK_FREEZE_MS] = value }
    }

    override suspend fun setRopeSpikeVsThresholdMps(value: Double) {
        dataStore.edit { it[Keys.ROPE_SPIKE_VS_THRESHOLD_MPS] = value.toFloat() }
    }

    override suspend fun setRopeKalmanMeasurementSigmaM(value: Double) {
        dataStore.edit { it[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = value.toFloat() }
    }

    override suspend fun setRopeKalmanProcessAccelSigmaMps2(value: Double) {
        dataStore.edit { it[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = value.toFloat() }
    }

    override suspend fun setRaStrictRealtimeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.RA_STRICT_REALTIME_ENABLED] = enabled }
    }

    override suspend fun setRaGradientClampMaxVsMps(value: Double) {
        dataStore.edit { it[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = value.toFloat() }
    }

    override suspend fun setRaPostKalmanShockMaxStepM(value: Double) {
        dataStore.edit { it[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = value.toFloat() }
    }

    override suspend fun setRaShockStreakCap(value: Int) {
        dataStore.edit { it[Keys.RA_SHOCK_STREAK_CAP] = value.coerceIn(20, 2000) }
    }

    override suspend fun setRaShockStaleResetMs(value: Int) {
        dataStore.edit { it[Keys.RA_SHOCK_STALE_RESET_MS] = value.coerceIn(0, 300_000) }
    }

    override suspend fun setRaZuptLinzVarMax(value: Double) {
        dataStore.edit { it[Keys.RA_ZUPT_LINZ_VAR_MAX] = value.toFloat() }
    }

    override suspend fun setRaZuptHoldMs(value: Int) {
        dataStore.edit { it[Keys.RA_ZUPT_HOLD_MS] = value.coerceIn(200, 5000) }
    }

    override suspend fun setRaZuptMeasurementRV(value: Double) {
        dataStore.edit { it[Keys.RA_ZUPT_MEASUREMENT_R_V] = value.toFloat() }
    }

    override suspend fun setRaJerkRVarAlpha(value: Double) {
        dataStore.edit { it[Keys.RA_JERK_R_VAR_ALPHA] = value.toFloat() }
    }

    override suspend fun setRaShockRMaxMultiplier(value: Double) {
        dataStore.edit { it[Keys.RA_SHOCK_R_MAX_MULT] = value.toFloat().coerceIn(2f, 30f) }
    }

    override suspend fun setRaShockRModerateMultiplier(value: Double) {
        dataStore.edit { it[Keys.RA_SHOCK_R_MODERATE_MULT] = value.toFloat().coerceIn(1.2f, 20f) }
    }

    override suspend fun setRaBurstRMaxMultiplier(value: Double) {
        dataStore.edit { it[Keys.RA_BURST_R_MAX_MULT] = value.toFloat().coerceIn(5f, 80f) }
    }

    override suspend fun setRaBurstRTaperMultiplier(value: Double) {
        dataStore.edit { it[Keys.RA_BURST_R_TAPER_MULT] = value.toFloat().coerceIn(2f, 40f) }
    }

    override suspend fun setRaPressureSpikeJumpM(value: Double) {
        dataStore.edit { it[Keys.RA_PRESSURE_SPIKE_JUMP_M] = value.toFloat() }
    }

    override suspend fun setRaPressureSpikeIgnoreMs(value: Int) {
        dataStore.edit { it[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = value.coerceIn(0, 3000) }
    }

    override suspend fun setBackgroundTrackingEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BG_TRACKING_ENABLED] = enabled }
    }

    override suspend fun setBackgroundEcoSamplePeriodMs(value: Int) {
        dataStore.edit { it[Keys.BG_ECO_SAMPLE_PERIOD_MS] = value }
    }

    override suspend fun setRopeOperatorUiEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ROPE_OPERATOR_UI] = enabled }
    }

    override suspend fun setLiveChartEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.LIVE_CHART_ENABLED] = enabled }
    }

    override suspend fun setLiveChartWindowRaSec(seconds: Int) {
        dataStore.edit { it[Keys.LIVE_CHART_WINDOW_RA_SEC] = seconds.coerceIn(10, 600) }
    }

    override suspend fun setLiveChartWindowAltSec(seconds: Int) {
        dataStore.edit { it[Keys.LIVE_CHART_WINDOW_ALT_SEC] = seconds.coerceIn(30, 3_600) }
    }

    override suspend fun setRaRawDataWriteDecimation(value: Int) {
        dataStore.edit { it[Keys.RA_RAW_DATA_WRITE_DECIMATION] = value.coerceIn(1, 20) }
    }

    override suspend fun setMaintenanceEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.MAINTENANCE_ENABLED] = enabled }
    }

    override suspend fun setRawRetentionDays(days: Int) {
        dataStore.edit { it[Keys.RAW_RETENTION_DAYS] = days.coerceIn(3, 180) }
    }

    override suspend fun setAggregatedRetentionDays(days: Int) {
        dataStore.edit { it[Keys.AGG_RETENTION_DAYS] = days.coerceIn(14, 730) }
    }

    override suspend fun setDiagLogRetentionDays(days: Int) {
        dataStore.edit { it[Keys.DIAG_LOG_RETENTION_DAYS] = days.coerceIn(1, 30) }
    }

    override suspend fun setVacuumEveryDays(days: Int) {
        dataStore.edit { it[Keys.VACUUM_EVERY_DAYS] = days.coerceIn(0, 30) }
    }

    override suspend fun setLastVacuumMillis(value: Long) {
        dataStore.edit { it[Keys.LAST_VACUUM_MILLIS] = value.coerceAtLeast(0L) }
    }

    override suspend fun setLastMaintenanceRunMillis(value: Long) {
        dataStore.edit { it[Keys.LAST_MAINTENANCE_RUN_MILLIS] = value.coerceAtLeast(0L) }
    }

    override suspend fun setRaTapeStyle(style: RaTapeStyle) {
        dataStore.edit { it[Keys.RA_TAPE_STYLE] = style.name }
    }

    override suspend fun setRaDevRaFilterHudEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.RA_DEV_RA_FILTER_HUD] = enabled }
    }

    override suspend fun applyPowerModeFilterPreset(mode: PowerMode) {
        val d = AppSettings.Default
        dataStore.edit {
            when (mode) {
                PowerMode.ECO -> {
                    it[Keys.MEDIAN_WINDOW_SIZE] = 9
                    it[Keys.IIR_ALPHA] = 0.12f
                    it[Keys.SHOCK_THRESHOLD] = 22f
                    it[Keys.JERK_THRESHOLD_MPS3] = 20f
                    it[Keys.JERK_HOLD_MS] = 900
                    it[Keys.BARO_SLOW_IIR_ALPHA] = 0.02f
                    it[Keys.BARO_FREEZE_WHEN_MOVING] = true
                    it[Keys.BARO_MOVING_SLOPE_FACTOR] = 0.35f
                    it[Keys.ROPE_SHOCK_FREEZE_MS] = 1000
                    it[Keys.ROPE_SPIKE_VS_THRESHOLD_MPS] = 2.2f
                    it[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = 0.020f
                    it[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.35f
                    it[Keys.RA_STRICT_REALTIME_ENABLED] = false
                }
                PowerMode.ALT_MEDIUM -> {
                    it[Keys.MEDIAN_WINDOW_SIZE] = 5
                    it[Keys.IIR_ALPHA] = 0.25f
                    it[Keys.SHOCK_THRESHOLD] = 18f
                    it[Keys.JERK_THRESHOLD_MPS3] = 14f
                    it[Keys.JERK_HOLD_MS] = 500
                    it[Keys.BARO_SLOW_IIR_ALPHA] = 0.035f
                    it[Keys.BARO_FREEZE_WHEN_MOVING] = true
                    it[Keys.BARO_MOVING_SLOPE_FACTOR] = 0.6f
                    it[Keys.ROPE_SHOCK_FREEZE_MS] = 850
                    it[Keys.ROPE_SPIKE_VS_THRESHOLD_MPS] = 1.8f
                    it[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = 0.017f
                    it[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.45f
                    it[Keys.RA_STRICT_REALTIME_ENABLED] = false
                }
                PowerMode.ROPE_ACTIVE -> {
                    it[Keys.MEDIAN_WINDOW_SIZE] = 3
                    it[Keys.IIR_ALPHA] = 0.50f
                    it[Keys.SHOCK_THRESHOLD] = 17f
                    it[Keys.JERK_THRESHOLD_MPS3] = 10f
                    it[Keys.JERK_HOLD_MS] = 900
                    it[Keys.BARO_SLOW_IIR_ALPHA] = 0.05f
                    it[Keys.BARO_FREEZE_WHEN_MOVING] = true
                    it[Keys.BARO_MOVING_SLOPE_FACTOR] = 0.9f
                    it[Keys.ROPE_SHOCK_FREEZE_MS] = 800
                    it[Keys.ROPE_SPIKE_VS_THRESHOLD_MPS] = 1.8f
                    it[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = 0.017f
                    it[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.5f
                    it[Keys.RA_STRICT_REALTIME_ENABLED] = false
                    it[Keys.RA_ZUPT_LINZ_VAR_MAX] = d.raZuptLinzVarMax.toFloat()
                    it[Keys.RA_ZUPT_HOLD_MS] = d.raZuptHoldMs
                    it[Keys.RA_ZUPT_MEASUREMENT_R_V] = d.raZuptMeasurementRV.toFloat()
                    it[Keys.RA_JERK_R_VAR_ALPHA] = d.raJerkRVarAlpha.toFloat()
                    it[Keys.RA_PRESSURE_SPIKE_JUMP_M] = d.raPressureSpikeJumpM.toFloat()
                    it[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = d.raPressureSpikeIgnoreMs
                    it[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = d.raPostKalmanShockMaxStepM.toFloat()
                }
            }
        }
    }

    override suspend fun applyRaTestPreset(preset: RaTestPreset) {
        val d = AppSettings.Default
        dataStore.edit { prefs ->
            when (preset) {
                RaTestPreset.BALANCED_START -> {
                    prefs[Keys.MEDIAN_WINDOW_SIZE] = 11
                    prefs[Keys.IIR_ALPHA] = d.iirAlpha.toFloat()
                    prefs[Keys.SHOCK_THRESHOLD] = 16f
                    prefs[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = 2.5f
                    prefs[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = 0.5f
                    prefs[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.6f
                    prefs[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = d.ropeKalmanMeasurementSigmaM.toFloat()
                    prefs[Keys.RA_STRICT_REALTIME_ENABLED] = false
                    prefs[Keys.ROPE_STATIONARY_VS_THR] = 0.08f
                    prefs[Keys.RA_SHOCK_STREAK_CAP] = 60
                    prefs[Keys.RA_PRESSURE_SPIKE_JUMP_M] = d.raPressureSpikeJumpM.toFloat()
                    prefs[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = d.raPressureSpikeIgnoreMs
                    putRaZuptDefaults(prefs, d)
                }
                RaTestPreset.ROPE_ACCESS_YOYO -> {
                    prefs[Keys.MEDIAN_WINDOW_SIZE] = 11
                    prefs[Keys.IIR_ALPHA] = d.iirAlpha.toFloat()
                    prefs[Keys.SHOCK_THRESHOLD] = 16f
                    prefs[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = 2.5f
                    prefs[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = 0.4f
                    prefs[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.6f
                    prefs[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = d.ropeKalmanMeasurementSigmaM.toFloat()
                    prefs[Keys.RA_STRICT_REALTIME_ENABLED] = false
                    prefs[Keys.ROPE_STATIONARY_VS_THR] = 0.15f
                    prefs[Keys.RA_SHOCK_STREAK_CAP] = 42
                    prefs[Keys.RA_PRESSURE_SPIKE_JUMP_M] = d.raPressureSpikeJumpM.toFloat()
                    prefs[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = d.raPressureSpikeIgnoreMs
                    putRaZuptDefaults(prefs, d)
                }
                RaTestPreset.LIFT_RESPONSIVE -> {
                    prefs[Keys.MEDIAN_WINDOW_SIZE] = 11
                    prefs[Keys.IIR_ALPHA] = d.iirAlpha.toFloat()
                    prefs[Keys.SHOCK_THRESHOLD] = 18f
                    prefs[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = 3.0f
                    prefs[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = 0.8f
                    prefs[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.9f
                    prefs[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = d.ropeKalmanMeasurementSigmaM.toFloat()
                    prefs[Keys.RA_STRICT_REALTIME_ENABLED] = false
                    prefs[Keys.ROPE_STATIONARY_VS_THR] = 0.08f
                    prefs[Keys.RA_SHOCK_STREAK_CAP] = 60
                    prefs[Keys.RA_PRESSURE_SPIKE_JUMP_M] = d.raPressureSpikeJumpM.toFloat()
                    prefs[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = d.raPressureSpikeIgnoreMs
                    putRaZuptDefaults(prefs, d)
                }
                RaTestPreset.AGGRESSIVE_NOISE -> {
                    prefs[Keys.MEDIAN_WINDOW_SIZE] = 11
                    prefs[Keys.IIR_ALPHA] = d.iirAlpha.toFloat()
                    prefs[Keys.SHOCK_THRESHOLD] = 12f
                    prefs[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = 2.1f
                    prefs[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = 0.28f
                    prefs[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.35f
                    prefs[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = d.ropeKalmanMeasurementSigmaM.toFloat()
                    prefs[Keys.RA_STRICT_REALTIME_ENABLED] = false
                    prefs[Keys.ROPE_STATIONARY_VS_THR] = 0.08f
                    prefs[Keys.RA_SHOCK_STREAK_CAP] = 60
                    prefs[Keys.RA_PRESSURE_SPIKE_JUMP_M] = d.raPressureSpikeJumpM.toFloat()
                    prefs[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = d.raPressureSpikeIgnoreMs
                    putRaZuptDefaults(prefs, d)
                }
                RaTestPreset.SCREEN_TAPS -> {
                    prefs[Keys.MEDIAN_WINDOW_SIZE] = 11
                    prefs[Keys.IIR_ALPHA] = d.iirAlpha.toFloat()
                    prefs[Keys.SHOCK_THRESHOLD] = 16f
                    prefs[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = 2.5f
                    prefs[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = 0.5f
                    prefs[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = 0.6f
                    prefs[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = d.ropeKalmanMeasurementSigmaM.toFloat()
                    prefs[Keys.RA_STRICT_REALTIME_ENABLED] = false
                    prefs[Keys.ROPE_STATIONARY_VS_THR] = 0.08f
                    prefs[Keys.RA_SHOCK_STREAK_CAP] = 60
                    prefs[Keys.RA_PRESSURE_SPIKE_JUMP_M] = 0.35f
                    prefs[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = 500
                    putRaZuptDefaults(prefs, d)
                }
                RaTestPreset.STRICT_DIAGNOSTIC -> {
                    prefs[Keys.MEDIAN_WINDOW_SIZE] = 11
                    prefs[Keys.IIR_ALPHA] = d.iirAlpha.toFloat()
                    prefs[Keys.SHOCK_THRESHOLD] = 15f
                    prefs[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = 3.0f
                    prefs[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = d.raPostKalmanShockMaxStepM.toFloat()
                    prefs[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = d.ropeKalmanProcessAccelSigmaMps2.toFloat()
                    prefs[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = 0.035f
                    prefs[Keys.RA_STRICT_REALTIME_ENABLED] = true
                    prefs[Keys.ROPE_STATIONARY_VS_THR] = 0.08f
                    prefs[Keys.RA_SHOCK_STREAK_CAP] = 60
                    prefs[Keys.RA_PRESSURE_SPIKE_JUMP_M] = d.raPressureSpikeJumpM.toFloat()
                    prefs[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = d.raPressureSpikeIgnoreMs
                    putRaZuptDefaults(prefs, d)
                }
            }
        }
    }

    override suspend fun saveAdvancedFiltersSnapshot() {
        val current = dataStore.data.map { it.toAppSettings() }.first()
        dataStore.edit {
            it[Keys.SAVED_MEDIAN_WINDOW_SIZE] = current.medianWindowSize
            it[Keys.SAVED_IIR_ALPHA] = current.iirAlpha.toFloat()
            it[Keys.SAVED_SHOCK_THRESHOLD] = current.shockThresholdMps2.toFloat()
            it[Keys.SAVED_JERK_THRESHOLD_MPS3] = current.jerkThresholdMps3.toFloat()
            it[Keys.SAVED_JERK_HOLD_MS] = current.jerkHoldMillis
            it[Keys.SAVED_BARO_SLOW_IIR_ALPHA] = current.baroSlowIirAlpha.toFloat()
            it[Keys.SAVED_BARO_FREEZE_WHEN_MOVING] = current.baroFreezeWhenMoving
            it[Keys.SAVED_BARO_MOVING_SLOPE_FACTOR] = current.baroMovingSlopeFactor.toFloat()
            it[Keys.SAVED_ROPE_SHOCK_FREEZE_MS] = current.ropeShockFreezeMs
            it[Keys.SAVED_ROPE_SPIKE_VS_THRESHOLD_MPS] = current.ropeSpikeVsThresholdMps.toFloat()
            it[Keys.SAVED_ROPE_KALMAN_MEASUREMENT_SIGMA_M] = current.ropeKalmanMeasurementSigmaM.toFloat()
            it[Keys.SAVED_ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = current.ropeKalmanProcessAccelSigmaMps2.toFloat()
            it[Keys.SAVED_RA_STRICT_REALTIME_ENABLED] = current.raStrictRealtimeEnabled
            it[Keys.SAVED_RA_GRADIENT_CLAMP_MAX_VS_MPS] = current.raGradientClampMaxVsMps.toFloat()
            it[Keys.SAVED_RA_POST_KALMAN_SHOCK_MAX_STEP_M] = current.raPostKalmanShockMaxStepM.toFloat()
            it[Keys.SAVED_RA_SHOCK_STREAK_CAP] = current.raShockStreakCap
            it[Keys.SAVED_RA_SHOCK_STALE_RESET_MS] = current.raShockStaleResetMs
            it[Keys.SAVED_RA_ZUPT_LINZ_VAR_MAX] = current.raZuptLinzVarMax.toFloat()
            it[Keys.SAVED_RA_ZUPT_HOLD_MS] = current.raZuptHoldMs
            it[Keys.SAVED_RA_ZUPT_MEASUREMENT_R_V] = current.raZuptMeasurementRV.toFloat()
            it[Keys.SAVED_RA_JERK_R_VAR_ALPHA] = current.raJerkRVarAlpha.toFloat()
            it[Keys.SAVED_RA_SHOCK_R_MAX_MULT] = current.raShockRMaxMultiplier.toFloat()
            it[Keys.SAVED_RA_SHOCK_R_MODERATE_MULT] = current.raShockRModerateMultiplier.toFloat()
            it[Keys.SAVED_RA_BURST_R_MAX_MULT] = current.raBurstRMaxMultiplier.toFloat()
            it[Keys.SAVED_RA_BURST_R_TAPER_MULT] = current.raBurstRTaperMultiplier.toFloat()
            it[Keys.SAVED_RA_PRESSURE_SPIKE_JUMP_M] = current.raPressureSpikeJumpM.toFloat()
            it[Keys.SAVED_RA_PRESSURE_SPIKE_IGNORE_MS] = current.raPressureSpikeIgnoreMs
            it[Keys.HAS_SAVED_ADVANCED_FILTERS] = true
        }
    }

    override suspend fun restoreAdvancedFiltersSnapshot() {
        dataStore.edit {
            if (it[Keys.HAS_SAVED_ADVANCED_FILTERS] != true) return@edit
            it[Keys.MEDIAN_WINDOW_SIZE] = it[Keys.SAVED_MEDIAN_WINDOW_SIZE] ?: AppSettings.Default.medianWindowSize
            it[Keys.IIR_ALPHA] = it[Keys.SAVED_IIR_ALPHA] ?: AppSettings.Default.iirAlpha.toFloat()
            it[Keys.SHOCK_THRESHOLD] = it[Keys.SAVED_SHOCK_THRESHOLD] ?: AppSettings.Default.shockThresholdMps2.toFloat()
            it[Keys.JERK_THRESHOLD_MPS3] = it[Keys.SAVED_JERK_THRESHOLD_MPS3] ?: AppSettings.Default.jerkThresholdMps3.toFloat()
            it[Keys.JERK_HOLD_MS] = it[Keys.SAVED_JERK_HOLD_MS] ?: AppSettings.Default.jerkHoldMillis
            it[Keys.BARO_SLOW_IIR_ALPHA] = it[Keys.SAVED_BARO_SLOW_IIR_ALPHA] ?: AppSettings.Default.baroSlowIirAlpha.toFloat()
            it[Keys.BARO_FREEZE_WHEN_MOVING] = it[Keys.SAVED_BARO_FREEZE_WHEN_MOVING] ?: AppSettings.Default.baroFreezeWhenMoving
            it[Keys.BARO_MOVING_SLOPE_FACTOR] = it[Keys.SAVED_BARO_MOVING_SLOPE_FACTOR] ?: AppSettings.Default.baroMovingSlopeFactor.toFloat()
            it[Keys.ROPE_SHOCK_FREEZE_MS] = it[Keys.SAVED_ROPE_SHOCK_FREEZE_MS] ?: AppSettings.Default.ropeShockFreezeMs
            it[Keys.ROPE_SPIKE_VS_THRESHOLD_MPS] = it[Keys.SAVED_ROPE_SPIKE_VS_THRESHOLD_MPS] ?: AppSettings.Default.ropeSpikeVsThresholdMps.toFloat()
            it[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = it[Keys.SAVED_ROPE_KALMAN_MEASUREMENT_SIGMA_M]
                ?: AppSettings.Default.ropeKalmanMeasurementSigmaM.toFloat()
            it[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = it[Keys.SAVED_ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2]
                ?: AppSettings.Default.ropeKalmanProcessAccelSigmaMps2.toFloat()
            it[Keys.RA_STRICT_REALTIME_ENABLED] = it[Keys.SAVED_RA_STRICT_REALTIME_ENABLED]
                ?: AppSettings.Default.raStrictRealtimeEnabled
            it[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = it[Keys.SAVED_RA_GRADIENT_CLAMP_MAX_VS_MPS]
                ?: AppSettings.Default.raGradientClampMaxVsMps.toFloat()
            it[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = it[Keys.SAVED_RA_POST_KALMAN_SHOCK_MAX_STEP_M]
                ?: AppSettings.Default.raPostKalmanShockMaxStepM.toFloat()
            it[Keys.RA_SHOCK_STREAK_CAP] = it[Keys.SAVED_RA_SHOCK_STREAK_CAP]
                ?: AppSettings.Default.raShockStreakCap
            it[Keys.RA_SHOCK_STALE_RESET_MS] = it[Keys.SAVED_RA_SHOCK_STALE_RESET_MS]
                ?: AppSettings.Default.raShockStaleResetMs
            it[Keys.RA_ZUPT_LINZ_VAR_MAX] = it[Keys.SAVED_RA_ZUPT_LINZ_VAR_MAX]
                ?: AppSettings.Default.raZuptLinzVarMax.toFloat()
            it[Keys.RA_ZUPT_HOLD_MS] = it[Keys.SAVED_RA_ZUPT_HOLD_MS]
                ?: AppSettings.Default.raZuptHoldMs
            it[Keys.RA_ZUPT_MEASUREMENT_R_V] = it[Keys.SAVED_RA_ZUPT_MEASUREMENT_R_V]
                ?: AppSettings.Default.raZuptMeasurementRV.toFloat()
            it[Keys.RA_JERK_R_VAR_ALPHA] = it[Keys.SAVED_RA_JERK_R_VAR_ALPHA]
                ?: AppSettings.Default.raJerkRVarAlpha.toFloat()
            it[Keys.RA_SHOCK_R_MAX_MULT] = it[Keys.SAVED_RA_SHOCK_R_MAX_MULT]
                ?: AppSettings.Default.raShockRMaxMultiplier.toFloat()
            it[Keys.RA_SHOCK_R_MODERATE_MULT] = it[Keys.SAVED_RA_SHOCK_R_MODERATE_MULT]
                ?: AppSettings.Default.raShockRModerateMultiplier.toFloat()
            it[Keys.RA_BURST_R_MAX_MULT] = it[Keys.SAVED_RA_BURST_R_MAX_MULT]
                ?: AppSettings.Default.raBurstRMaxMultiplier.toFloat()
            it[Keys.RA_BURST_R_TAPER_MULT] = it[Keys.SAVED_RA_BURST_R_TAPER_MULT]
                ?: AppSettings.Default.raBurstRTaperMultiplier.toFloat()
            it[Keys.RA_PRESSURE_SPIKE_JUMP_M] = it[Keys.SAVED_RA_PRESSURE_SPIKE_JUMP_M]
                ?: AppSettings.Default.raPressureSpikeJumpM.toFloat()
            it[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = it[Keys.SAVED_RA_PRESSURE_SPIKE_IGNORE_MS]
                ?: AppSettings.Default.raPressureSpikeIgnoreMs
        }
    }

    override suspend fun resetAdvancedFiltersToDefault() {
        val d = AppSettings.Default
        dataStore.edit {
            it[Keys.MEDIAN_WINDOW_SIZE] = d.medianWindowSize
            it[Keys.IIR_ALPHA] = d.iirAlpha.toFloat()
            it[Keys.SHOCK_THRESHOLD] = d.shockThresholdMps2.toFloat()
            it[Keys.JERK_THRESHOLD_MPS3] = d.jerkThresholdMps3.toFloat()
            it[Keys.JERK_HOLD_MS] = d.jerkHoldMillis
            it[Keys.BARO_SLOW_IIR_ALPHA] = d.baroSlowIirAlpha.toFloat()
            it[Keys.BARO_FREEZE_WHEN_MOVING] = d.baroFreezeWhenMoving
            it[Keys.BARO_MOVING_SLOPE_FACTOR] = d.baroMovingSlopeFactor.toFloat()
            it[Keys.ROPE_SHOCK_FREEZE_MS] = d.ropeShockFreezeMs
            it[Keys.ROPE_SPIKE_VS_THRESHOLD_MPS] = d.ropeSpikeVsThresholdMps.toFloat()
            it[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M] = d.ropeKalmanMeasurementSigmaM.toFloat()
            it[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2] = d.ropeKalmanProcessAccelSigmaMps2.toFloat()
            it[Keys.RA_STRICT_REALTIME_ENABLED] = d.raStrictRealtimeEnabled
            it[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS] = d.raGradientClampMaxVsMps.toFloat()
            it[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M] = d.raPostKalmanShockMaxStepM.toFloat()
            it[Keys.RA_SHOCK_STREAK_CAP] = d.raShockStreakCap
            it[Keys.RA_SHOCK_STALE_RESET_MS] = d.raShockStaleResetMs
            it[Keys.RA_ZUPT_LINZ_VAR_MAX] = d.raZuptLinzVarMax.toFloat()
            it[Keys.RA_ZUPT_HOLD_MS] = d.raZuptHoldMs
            it[Keys.RA_ZUPT_MEASUREMENT_R_V] = d.raZuptMeasurementRV.toFloat()
            it[Keys.RA_JERK_R_VAR_ALPHA] = d.raJerkRVarAlpha.toFloat()
            it[Keys.RA_SHOCK_R_MAX_MULT] = d.raShockRMaxMultiplier.toFloat()
            it[Keys.RA_SHOCK_R_MODERATE_MULT] = d.raShockRModerateMultiplier.toFloat()
            it[Keys.RA_BURST_R_MAX_MULT] = d.raBurstRMaxMultiplier.toFloat()
            it[Keys.RA_BURST_R_TAPER_MULT] = d.raBurstRTaperMultiplier.toFloat()
            it[Keys.RA_PRESSURE_SPIKE_JUMP_M] = d.raPressureSpikeJumpM.toFloat()
            it[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] = d.raPressureSpikeIgnoreMs
        }
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val GLASS_EFFECT = booleanPreferencesKey("glass_effect")
        val APP_LOCALE = stringPreferencesKey("app_locale")
        val PRESSURE_UNIT = stringPreferencesKey("pressure_unit")
        val ALTITUDE_UNIT = stringPreferencesKey("altitude_unit")
        val ANALYSIS_WINDOW_HOURS = intPreferencesKey("analysis_window_hours")
        val POWER_MODE = stringPreferencesKey("power_mode")
        val ALT_MEDIUM_REMINDER_MIN = intPreferencesKey("alt_medium_reminder_min")
        val ROPE_ACTIVE_REMINDER_MIN = intPreferencesKey("rope_active_reminder_min")
        val POWER_CONFIRM_TIMEOUT_MIN = intPreferencesKey("power_confirm_timeout_min")
        val ROPE_SHORT_SESSION_MIN = intPreferencesKey("rope_short_session_min")
        val ROPE_QUICK_DURATIONS = stringPreferencesKey("rope_quick_durations")
        val TARGET_SOUND_MODE = stringPreferencesKey("target_sound_mode")
        val TARGET_THRESHOLDS_M = stringPreferencesKey("target_thresholds_m")
        val TARGET_VOICE_UNIT = stringPreferencesKey("target_voice_unit")
        val TARGET_VOICE_FLOOR_STEP = intPreferencesKey("target_voice_floor_step")
        val TARGET_ARRIVAL_THRESHOLD_M = floatPreferencesKey("target_arrival_threshold_m")
        val TREND_WINDOW = stringPreferencesKey("trend_window")
        val CHART_TIME_WINDOW = stringPreferencesKey("chart_time_window")
        val POLLING_MODE = stringPreferencesKey("polling_mode")
        val MEDIAN_WINDOW_SIZE = intPreferencesKey("median_window_size")
        val IIR_ALPHA = floatPreferencesKey("iir_alpha")
        val SHOCK_THRESHOLD = floatPreferencesKey("shock_threshold_mps2")
        val JERK_THRESHOLD_MPS3 = floatPreferencesKey("jerk_threshold_mps3")
        val JERK_HOLD_MS = intPreferencesKey("jerk_hold_ms")
        val BARO_SLOW_IIR_ALPHA = floatPreferencesKey("baro_slow_iir_alpha")
        val BARO_MAX_SLOPE_HPA_S = floatPreferencesKey("baro_input_max_slope_hpa_s")
        val BARO_STATIONARY_ACCEL_TOL = floatPreferencesKey("baro_stationary_accel_tolerance_mps2")
        val BARO_FREEZE_WHEN_MOVING = booleanPreferencesKey("baro_freeze_when_moving")
        val BARO_MOVING_SLOPE_FACTOR = floatPreferencesKey("baro_moving_slope_factor")
        val BARO_ALT_DISPLAY_SMOOTH = floatPreferencesKey("baro_alt_display_smooth_alpha")
        val ALT_ALT_DISPLAY_SMOOTH = floatPreferencesKey("alt_alt_display_smooth_alpha")
        val ROPE_ALT_DISPLAY_SMOOTH = floatPreferencesKey("rope_alt_display_smooth_alpha")
        val ROPE_STATIONARY_VS_THR = floatPreferencesKey("rope_stationary_vs_threshold_mps")
        val ROPE_STATIONARY_CLAMP_M = floatPreferencesKey("rope_stationary_clamp_m")
        val ROPE_FLOOR_DEBOUNCE_MS = intPreferencesKey("rope_floor_debounce_ms")
        val ROPE_ALARM_DEBOUNCE_MS = intPreferencesKey("rope_alarm_debounce_ms")
        val ROPE_POST_CALIBRATE_LOCK_MS = intPreferencesKey("rope_post_calibrate_lock_ms")
        val ROPE_SHOCK_FREEZE_MS = intPreferencesKey("rope_shock_freeze_ms")
        val ROPE_SPIKE_VS_THRESHOLD_MPS = floatPreferencesKey("rope_spike_vs_threshold_mps")
        val ROPE_KALMAN_MEASUREMENT_SIGMA_M = floatPreferencesKey("rope_kalman_measurement_sigma_m")
        val ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2 = floatPreferencesKey("rope_kalman_process_accel_sigma_mps2")
        val RA_STRICT_REALTIME_ENABLED = booleanPreferencesKey("ra_strict_realtime_enabled")
        val RA_GRADIENT_CLAMP_MAX_VS_MPS = floatPreferencesKey("ra_gradient_clamp_max_vs_mps")
        val RA_POST_KALMAN_SHOCK_MAX_STEP_M = floatPreferencesKey("ra_post_kalman_shock_max_step_m")
        val RA_SHOCK_STREAK_CAP = intPreferencesKey("ra_shock_streak_cap")
        val RA_SHOCK_STALE_RESET_MS = intPreferencesKey("ra_shock_stale_reset_ms")
        val RA_ZUPT_LINZ_VAR_MAX = floatPreferencesKey("ra_zupt_linz_var_max")
        val RA_ZUPT_HOLD_MS = intPreferencesKey("ra_zupt_hold_ms")
        val RA_ZUPT_MEASUREMENT_R_V = floatPreferencesKey("ra_zupt_measurement_r_v")
        val RA_JERK_R_VAR_ALPHA = floatPreferencesKey("ra_jerk_r_var_alpha")
        val RA_SHOCK_R_MAX_MULT = floatPreferencesKey("ra_shock_r_max_multiplier")
        val RA_SHOCK_R_MODERATE_MULT = floatPreferencesKey("ra_shock_r_moderate_multiplier")
        val RA_BURST_R_MAX_MULT = floatPreferencesKey("ra_burst_r_max_multiplier")
        val RA_BURST_R_TAPER_MULT = floatPreferencesKey("ra_burst_r_taper_multiplier")
        val RA_PRESSURE_SPIKE_JUMP_M = floatPreferencesKey("ra_pressure_spike_jump_m")
        val RA_PRESSURE_SPIKE_IGNORE_MS = intPreferencesKey("ra_pressure_spike_ignore_ms")
        val BG_TRACKING_ENABLED = booleanPreferencesKey("bg_tracking_enabled")
        val BG_ECO_SAMPLE_PERIOD_MS = intPreferencesKey("bg_eco_sample_period_ms")
        val ROPE_OPERATOR_UI = booleanPreferencesKey("rope_operator_ui_enabled")
        val LIVE_CHART_ENABLED = booleanPreferencesKey("live_chart_enabled")
        val LIVE_CHART_WINDOW_RA_SEC = intPreferencesKey("live_chart_window_ra_sec")
        val LIVE_CHART_WINDOW_ALT_SEC = intPreferencesKey("live_chart_window_alt_sec")
        val RA_RAW_DATA_WRITE_DECIMATION = intPreferencesKey("ra_raw_data_write_decimation")
        val MAINTENANCE_ENABLED = booleanPreferencesKey("maintenance_enabled")
        val RAW_RETENTION_DAYS = intPreferencesKey("maintenance_raw_retention_days")
        val AGG_RETENTION_DAYS = intPreferencesKey("maintenance_agg_retention_days")
        val DIAG_LOG_RETENTION_DAYS = intPreferencesKey("maintenance_diag_log_retention_days")
        val VACUUM_EVERY_DAYS = intPreferencesKey("maintenance_vacuum_every_days")
        val LAST_VACUUM_MILLIS = longPreferencesKey("maintenance_last_vacuum_millis")
        val LAST_MAINTENANCE_RUN_MILLIS = longPreferencesKey("maintenance_last_run_millis")
        val RA_TAPE_STYLE = stringPreferencesKey("ra_tape_style")
        val RA_DEV_RA_FILTER_HUD = booleanPreferencesKey("ra_dev_ra_filter_hud_enabled")
        val HAS_SAVED_ADVANCED_FILTERS = booleanPreferencesKey("has_saved_advanced_filters")
        val SAVED_MEDIAN_WINDOW_SIZE = intPreferencesKey("saved_median_window_size")
        val SAVED_IIR_ALPHA = floatPreferencesKey("saved_iir_alpha")
        val SAVED_SHOCK_THRESHOLD = floatPreferencesKey("saved_shock_threshold_mps2")
        val SAVED_JERK_THRESHOLD_MPS3 = floatPreferencesKey("saved_jerk_threshold_mps3")
        val SAVED_JERK_HOLD_MS = intPreferencesKey("saved_jerk_hold_ms")
        val SAVED_BARO_SLOW_IIR_ALPHA = floatPreferencesKey("saved_baro_slow_iir_alpha")
        val SAVED_BARO_FREEZE_WHEN_MOVING = booleanPreferencesKey("saved_baro_freeze_when_moving")
        val SAVED_BARO_MOVING_SLOPE_FACTOR = floatPreferencesKey("saved_baro_moving_slope_factor")
        val SAVED_ROPE_SHOCK_FREEZE_MS = intPreferencesKey("saved_rope_shock_freeze_ms")
        val SAVED_ROPE_SPIKE_VS_THRESHOLD_MPS = floatPreferencesKey("saved_rope_spike_vs_threshold_mps")
        val SAVED_ROPE_KALMAN_MEASUREMENT_SIGMA_M = floatPreferencesKey("saved_rope_kalman_measurement_sigma_m")
        val SAVED_ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2 = floatPreferencesKey("saved_rope_kalman_process_accel_sigma_mps2")
        val SAVED_RA_STRICT_REALTIME_ENABLED = booleanPreferencesKey("saved_ra_strict_realtime_enabled")
        val SAVED_RA_GRADIENT_CLAMP_MAX_VS_MPS = floatPreferencesKey("saved_ra_gradient_clamp_max_vs_mps")
        val SAVED_RA_POST_KALMAN_SHOCK_MAX_STEP_M = floatPreferencesKey("saved_ra_post_kalman_shock_max_step_m")
        val SAVED_RA_SHOCK_STREAK_CAP = intPreferencesKey("saved_ra_shock_streak_cap")
        val SAVED_RA_SHOCK_STALE_RESET_MS = intPreferencesKey("saved_ra_shock_stale_reset_ms")
        val SAVED_RA_ZUPT_LINZ_VAR_MAX = floatPreferencesKey("saved_ra_zupt_linz_var_max")
        val SAVED_RA_ZUPT_HOLD_MS = intPreferencesKey("saved_ra_zupt_hold_ms")
        val SAVED_RA_ZUPT_MEASUREMENT_R_V = floatPreferencesKey("saved_ra_zupt_measurement_r_v")
        val SAVED_RA_JERK_R_VAR_ALPHA = floatPreferencesKey("saved_ra_jerk_r_var_alpha")
        val SAVED_RA_SHOCK_R_MAX_MULT = floatPreferencesKey("saved_ra_shock_r_max_multiplier")
        val SAVED_RA_SHOCK_R_MODERATE_MULT = floatPreferencesKey("saved_ra_shock_r_moderate_multiplier")
        val SAVED_RA_BURST_R_MAX_MULT = floatPreferencesKey("saved_ra_burst_r_max_multiplier")
        val SAVED_RA_BURST_R_TAPER_MULT = floatPreferencesKey("saved_ra_burst_r_taper_multiplier")
        val SAVED_RA_PRESSURE_SPIKE_JUMP_M = floatPreferencesKey("saved_ra_pressure_spike_jump_m")
        val SAVED_RA_PRESSURE_SPIKE_IGNORE_MS = intPreferencesKey("saved_ra_pressure_spike_ignore_ms")
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val d = AppSettings.Default
        return AppSettings(
            themeMode = parseEnum(get(Keys.THEME_MODE), ThemeMode.SYSTEM),
            dynamicColorsEnabled = this[Keys.DYNAMIC_COLOR] ?: d.dynamicColorsEnabled,
            glassEffectEnabled = this[Keys.GLASS_EFFECT] ?: d.glassEffectEnabled,
            appLocale = parseEnum(get(Keys.APP_LOCALE), d.appLocale),
            pressureUnit = parseEnum(get(Keys.PRESSURE_UNIT), d.pressureUnit),
            altitudeUnit = parseEnum(get(Keys.ALTITUDE_UNIT), d.altitudeUnit),
            analysisWindowHours = readAnalysisWindowHours(this, d.analysisWindowHours),
            powerMode = parseEnum(get(Keys.POWER_MODE), d.powerMode),
            altMediumReminderMinutes = (this[Keys.ALT_MEDIUM_REMINDER_MIN] ?: d.altMediumReminderMinutes).coerceIn(15, 240),
            ropeActiveReminderMinutes = (this[Keys.ROPE_ACTIVE_REMINDER_MIN] ?: d.ropeActiveReminderMinutes).coerceIn(5, 120),
            powerModeConfirmationTimeoutMinutes = (this[Keys.POWER_CONFIRM_TIMEOUT_MIN]
                ?: d.powerModeConfirmationTimeoutMinutes).coerceIn(1, 30),
            ropeShortSessionMinutes = (this[Keys.ROPE_SHORT_SESSION_MIN] ?: d.ropeShortSessionMinutes).coerceIn(5, 240),
            ropeQuickDurationsMinutes = parseDurationsCsv(
                csv = this[Keys.ROPE_QUICK_DURATIONS],
                default = d.ropeQuickDurationsMinutes,
            ),
            targetSoundMode = parseEnum(get(Keys.TARGET_SOUND_MODE), d.targetSoundMode),
            targetDistanceThresholdsMeters = parseThresholdsCsv(
                csv = this[Keys.TARGET_THRESHOLDS_M],
                default = d.targetDistanceThresholdsMeters,
            ),
            targetVoiceUnit = parseEnum(get(Keys.TARGET_VOICE_UNIT), d.targetVoiceUnit),
            targetVoiceFloorStep = (this[Keys.TARGET_VOICE_FLOOR_STEP] ?: d.targetVoiceFloorStep).coerceIn(1, 3),
            targetArrivalThresholdM = (this[Keys.TARGET_ARRIVAL_THRESHOLD_M] ?: d.targetArrivalThresholdM)
                .coerceIn(0.3f, 10f),
            medianWindowSize = this[Keys.MEDIAN_WINDOW_SIZE]?.coerceIn(3, 15)?.let { w ->
                if (w % 2 == 0) w.coerceIn(3, 14) - 1 else w
            } ?: d.medianWindowSize,
            iirAlpha = (this[Keys.IIR_ALPHA] ?: d.iirAlpha.toFloat()).toDouble().coerceIn(0.01, 0.99),
            shockThresholdMps2 = (this[Keys.SHOCK_THRESHOLD] ?: d.shockThresholdMps2.toFloat())
                .toDouble()
                .coerceIn(1.0, 50.0),
            jerkThresholdMps3 = (this[Keys.JERK_THRESHOLD_MPS3] ?: d.jerkThresholdMps3.toFloat())
                .toDouble()
                .coerceIn(5.0, 40.0),
            jerkHoldMillis = (this[Keys.JERK_HOLD_MS] ?: d.jerkHoldMillis).coerceIn(0, 2_000),
            baroSlowIirAlpha = (this[Keys.BARO_SLOW_IIR_ALPHA] ?: d.baroSlowIirAlpha.toFloat())
                .toDouble()
                .coerceIn(0.008, 0.25),
            baroInputMaxSlopeHpaPerSec = (this[Keys.BARO_MAX_SLOPE_HPA_S]
                ?: d.baroInputMaxSlopeHpaPerSec.toFloat()).toDouble().coerceIn(0.08, 12.0),
            baroStationaryAccelToleranceMps2 = (this[Keys.BARO_STATIONARY_ACCEL_TOL]
                ?: d.baroStationaryAccelToleranceMps2.toFloat()).toDouble().coerceIn(0.35, 5.0),
            baroFreezeWhenMoving = this[Keys.BARO_FREEZE_WHEN_MOVING] ?: d.baroFreezeWhenMoving,
            baroMovingSlopeFactor = (this[Keys.BARO_MOVING_SLOPE_FACTOR]
                ?: d.baroMovingSlopeFactor.toFloat()).toDouble().coerceIn(0.05, 1.0),
            baroAltitudeDisplaySmoothingAlpha = (this[Keys.BARO_ALT_DISPLAY_SMOOTH]
                ?: d.baroAltitudeDisplaySmoothingAlpha.toFloat()).toDouble().coerceIn(0.02, 1.0),
            altAltitudeDisplaySmoothingAlpha = (this[Keys.ALT_ALT_DISPLAY_SMOOTH]
                ?: d.altAltitudeDisplaySmoothingAlpha.toFloat()).toDouble().coerceIn(0.02, 1.0),
            ropeStationaryVsThresholdMps = (this[Keys.ROPE_STATIONARY_VS_THR]
                ?: d.ropeStationaryVsThresholdMps.toFloat()).toDouble().coerceIn(0.01, 0.6),
            ropeStationaryClampM = (this[Keys.ROPE_STATIONARY_CLAMP_M]
                ?: d.ropeStationaryClampM.toFloat()).toDouble().coerceIn(0.05, 2.0),
            ropeFloorDebounceMs = (this[Keys.ROPE_FLOOR_DEBOUNCE_MS]
                ?: d.ropeFloorDebounceMs).coerceIn(200, 5000),
            ropeAlarmDebounceMs = (this[Keys.ROPE_ALARM_DEBOUNCE_MS]
                ?: d.ropeAlarmDebounceMs).coerceIn(200, 5000),
            ropePostCalibrateLockMs = (this[Keys.ROPE_POST_CALIBRATE_LOCK_MS]
                ?: d.ropePostCalibrateLockMs).coerceIn(0, 60_000),
            ropeShockFreezeMs = (this[Keys.ROPE_SHOCK_FREEZE_MS]
                ?: d.ropeShockFreezeMs).coerceIn(0, 5_000),
            ropeSpikeVsThresholdMps = (this[Keys.ROPE_SPIKE_VS_THRESHOLD_MPS]
                ?: d.ropeSpikeVsThresholdMps.toFloat()).toDouble().coerceIn(0.4, 4.0),
            ropeKalmanMeasurementSigmaM = (this[Keys.ROPE_KALMAN_MEASUREMENT_SIGMA_M]
                ?: d.ropeKalmanMeasurementSigmaM.toFloat()).toDouble().coerceIn(0.005, 0.1),
            ropeKalmanProcessAccelSigmaMps2 = (this[Keys.ROPE_KALMAN_PROCESS_ACCEL_SIGMA_MPS2]
                ?: d.ropeKalmanProcessAccelSigmaMps2.toFloat()).toDouble().coerceIn(0.1, 3.0),
            raStrictRealtimeEnabled = this[Keys.RA_STRICT_REALTIME_ENABLED] ?: d.raStrictRealtimeEnabled,
            raGradientClampMaxVsMps = (this[Keys.RA_GRADIENT_CLAMP_MAX_VS_MPS]
                ?: d.raGradientClampMaxVsMps.toFloat()).toDouble().coerceIn(0.8, 8.0),
            raPostKalmanShockMaxStepM = (this[Keys.RA_POST_KALMAN_SHOCK_MAX_STEP_M]
                ?: d.raPostKalmanShockMaxStepM.toFloat()).toDouble().coerceIn(0.05, 2.0),
            raShockStreakCap = (this[Keys.RA_SHOCK_STREAK_CAP] ?: d.raShockStreakCap).coerceIn(20, 2000),
            raShockStaleResetMs = (this[Keys.RA_SHOCK_STALE_RESET_MS] ?: d.raShockStaleResetMs).coerceIn(0, 300_000),
            raZuptLinzVarMax = (this[Keys.RA_ZUPT_LINZ_VAR_MAX] ?: d.raZuptLinzVarMax.toFloat())
                .toDouble().coerceIn(0.15, 2.0),
            raZuptHoldMs = (this[Keys.RA_ZUPT_HOLD_MS] ?: d.raZuptHoldMs).coerceIn(200, 5000),
            raZuptMeasurementRV = (this[Keys.RA_ZUPT_MEASUREMENT_R_V] ?: d.raZuptMeasurementRV.toFloat())
                .toDouble().coerceIn(0.002, 0.08),
            raJerkRVarAlpha = (this[Keys.RA_JERK_R_VAR_ALPHA] ?: d.raJerkRVarAlpha.toFloat())
                .toDouble().coerceIn(0.0, 0.08),
            raShockRMaxMultiplier = (this[Keys.RA_SHOCK_R_MAX_MULT] ?: d.raShockRMaxMultiplier.toFloat())
                .toDouble().coerceIn(2.0, 30.0),
            raShockRModerateMultiplier = (this[Keys.RA_SHOCK_R_MODERATE_MULT] ?: d.raShockRModerateMultiplier.toFloat())
                .toDouble().coerceIn(1.2, 20.0),
            raBurstRMaxMultiplier = (this[Keys.RA_BURST_R_MAX_MULT] ?: d.raBurstRMaxMultiplier.toFloat())
                .toDouble().coerceIn(5.0, 80.0),
            raBurstRTaperMultiplier = (this[Keys.RA_BURST_R_TAPER_MULT] ?: d.raBurstRTaperMultiplier.toFloat())
                .toDouble().coerceIn(2.0, 40.0),
            raPressureSpikeJumpM = (this[Keys.RA_PRESSURE_SPIKE_JUMP_M] ?: d.raPressureSpikeJumpM.toFloat())
                .toDouble().coerceIn(0.25, 1.2),
            raPressureSpikeIgnoreMs = (this[Keys.RA_PRESSURE_SPIKE_IGNORE_MS] ?: d.raPressureSpikeIgnoreMs)
                .coerceIn(0, 3000),
            backgroundTrackingEnabled = this[Keys.BG_TRACKING_ENABLED] ?: d.backgroundTrackingEnabled,
            backgroundEcoSamplePeriodMs = (this[Keys.BG_ECO_SAMPLE_PERIOD_MS]
                ?: d.backgroundEcoSamplePeriodMs).coerceIn(5_000, 300_000),
            ropeOperatorUiEnabled = this[Keys.ROPE_OPERATOR_UI] ?: d.ropeOperatorUiEnabled,
            liveChartEnabled = this[Keys.LIVE_CHART_ENABLED] ?: d.liveChartEnabled,
            liveChartWindowRaSec = (this[Keys.LIVE_CHART_WINDOW_RA_SEC] ?: d.liveChartWindowRaSec)
                .coerceIn(10, 600),
            liveChartWindowAltSec = (this[Keys.LIVE_CHART_WINDOW_ALT_SEC] ?: d.liveChartWindowAltSec)
                .coerceIn(30, 3_600),
            raRawDataWriteDecimation = (this[Keys.RA_RAW_DATA_WRITE_DECIMATION] ?: d.raRawDataWriteDecimation)
                .coerceIn(1, 20),
            maintenanceEnabled = this[Keys.MAINTENANCE_ENABLED] ?: d.maintenanceEnabled,
            rawRetentionDays = (this[Keys.RAW_RETENTION_DAYS] ?: d.rawRetentionDays)
                .coerceIn(3, 180),
            aggregatedRetentionDays = (this[Keys.AGG_RETENTION_DAYS] ?: d.aggregatedRetentionDays)
                .coerceIn(14, 730),
            diagLogRetentionDays = (this[Keys.DIAG_LOG_RETENTION_DAYS] ?: d.diagLogRetentionDays)
                .coerceIn(1, 30),
            vacuumEveryDays = (this[Keys.VACUUM_EVERY_DAYS] ?: d.vacuumEveryDays)
                .coerceIn(0, 30),
            lastVacuumMillis = (this[Keys.LAST_VACUUM_MILLIS] ?: d.lastVacuumMillis)
                .coerceAtLeast(0L),
            lastMaintenanceRunMillis = (this[Keys.LAST_MAINTENANCE_RUN_MILLIS] ?: d.lastMaintenanceRunMillis)
                .coerceAtLeast(0L),
            raTapeStyle = parseEnum(get(Keys.RA_TAPE_STYLE), d.raTapeStyle),
            raDevRaFilterHudEnabled = this[Keys.RA_DEV_RA_FILTER_HUD] ?: d.raDevRaFilterHudEnabled,
        )
    }

    private inline fun <reified E : Enum<E>> parseEnum(name: String?, default: E): E {
        if (name == null) return default
        return runCatching { enumValueOf<E>(name) }.getOrDefault(default)
    }

    private fun parseDurationsCsv(csv: String?, default: List<Int>): List<Int> {
        val parsed = csv
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.map { it.coerceIn(1, 240) }
            ?.distinct()
            ?.sorted()
            .orEmpty()
        return parsed.ifEmpty { default }
    }

    private fun parseThresholdsCsv(csv: String?, default: List<Int>): List<Int> {
        val parsed = csv
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.map { it.coerceIn(1, 500) }
            ?.distinct()
            ?.sortedDescending()
            .orEmpty()
        return parsed.ifEmpty { default }
    }

    private fun putRaZuptDefaults(prefs: MutablePreferences, d: AppSettings) {
        prefs[Keys.RA_ZUPT_LINZ_VAR_MAX] = d.raZuptLinzVarMax.toFloat()
        prefs[Keys.RA_ZUPT_HOLD_MS] = d.raZuptHoldMs
        prefs[Keys.RA_ZUPT_MEASUREMENT_R_V] = d.raZuptMeasurementRV.toFloat()
        prefs[Keys.RA_JERK_R_VAR_ALPHA] = d.raJerkRVarAlpha.toFloat()
    }

    /**
     * Prefer [Keys.ANALYSIS_WINDOW_HOURS]; if missing, map legacy chart/trend keys to the closest allowed step.
     */
    private fun readAnalysisWindowHours(prefs: Preferences, defaultHours: Int): Int {
        prefs[Keys.ANALYSIS_WINDOW_HOURS]?.let { return AnalysisWindowHours.coerce(it) }
        val fromChart = when (prefs[Keys.CHART_TIME_WINDOW]) {
            "HOUR_1" -> 1
            "HOURS_24" -> 24
            "WEEK" -> 72
            else -> null
        }
        val fromTrend = when (prefs[Keys.TREND_WINDOW]) {
            "HOUR_1" -> 1
            "HOURS_3" -> 3
            "HOURS_12" -> 12
            else -> null
        }
        val merged = listOfNotNull(fromChart, fromTrend).maxOrNull() ?: defaultHours
        return AnalysisWindowHours.coerce(merged)
    }
}
