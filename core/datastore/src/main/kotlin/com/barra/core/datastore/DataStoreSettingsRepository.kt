package com.barra.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barra.core.model.AltitudeUnit
import com.barra.core.model.AppLocaleOption
import com.barra.core.model.AppSettings
import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.PollingMode
import com.barra.core.model.PressureUnit
import com.barra.core.model.SettingsRepository
import com.barra.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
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

    override suspend fun setPollingMode(mode: PollingMode) {
        dataStore.edit { it[Keys.POLLING_MODE] = mode.name }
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

    override suspend fun setRopeTrackingEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ROPE_TRACKING] = enabled }
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val GLASS_EFFECT = booleanPreferencesKey("glass_effect")
        val APP_LOCALE = stringPreferencesKey("app_locale")
        val PRESSURE_UNIT = stringPreferencesKey("pressure_unit")
        val ALTITUDE_UNIT = stringPreferencesKey("altitude_unit")
        val ANALYSIS_WINDOW_HOURS = intPreferencesKey("analysis_window_hours")
        val TREND_WINDOW = stringPreferencesKey("trend_window")
        val CHART_TIME_WINDOW = stringPreferencesKey("chart_time_window")
        val POLLING_MODE = stringPreferencesKey("polling_mode")
        val MEDIAN_WINDOW_SIZE = intPreferencesKey("median_window_size")
        val IIR_ALPHA = floatPreferencesKey("iir_alpha")
        val SHOCK_THRESHOLD = floatPreferencesKey("shock_threshold_mps2")
        val BARO_SLOW_IIR_ALPHA = floatPreferencesKey("baro_slow_iir_alpha")
        val BARO_MAX_SLOPE_HPA_S = floatPreferencesKey("baro_input_max_slope_hpa_s")
        val BARO_STATIONARY_ACCEL_TOL = floatPreferencesKey("baro_stationary_accel_tolerance_mps2")
        val BARO_FREEZE_WHEN_MOVING = booleanPreferencesKey("baro_freeze_when_moving")
        val BARO_MOVING_SLOPE_FACTOR = floatPreferencesKey("baro_moving_slope_factor")
        val BARO_ALT_DISPLAY_SMOOTH = floatPreferencesKey("baro_alt_display_smooth_alpha")
        val ALT_ALT_DISPLAY_SMOOTH = floatPreferencesKey("alt_alt_display_smooth_alpha")
        val ROPE_TRACKING = booleanPreferencesKey("rope_tracking_enabled")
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
            pollingMode = parseEnum(get(Keys.POLLING_MODE), d.pollingMode),
            medianWindowSize = this[Keys.MEDIAN_WINDOW_SIZE]?.coerceIn(3, 9) ?: d.medianWindowSize,
            iirAlpha = (this[Keys.IIR_ALPHA] ?: d.iirAlpha.toFloat()).toDouble().coerceIn(0.01, 0.99),
            shockThresholdMps2 = (this[Keys.SHOCK_THRESHOLD] ?: d.shockThresholdMps2.toFloat())
                .toDouble()
                .coerceIn(1.0, 50.0),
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
            ropeTrackingEnabled = this[Keys.ROPE_TRACKING] ?: d.ropeTrackingEnabled,
        )
    }

    private inline fun <reified E : Enum<E>> parseEnum(name: String?, default: E): E {
        if (name == null) return default
        return runCatching { enumValueOf<E>(name) }.getOrDefault(default)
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
