package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColorsEnabled(enabled: Boolean)
    suspend fun setGlassEffectEnabled(enabled: Boolean)
    suspend fun setAppLocale(locale: AppLocaleOption)
    suspend fun setPressureUnit(unit: PressureUnit)
    suspend fun setAltitudeUnit(unit: AltitudeUnit)
    suspend fun setAnalysisWindowHours(hours: Int)
    suspend fun setPollingMode(mode: PollingMode)
    suspend fun setMedianWindowSize(size: Int)
    suspend fun setIirAlpha(alpha: Double)
    suspend fun setShockThresholdMps2(threshold: Double)
    suspend fun setBaroSlowIirAlpha(alpha: Double)
    suspend fun setBaroInputMaxSlopeHpaPerSec(value: Double)
    suspend fun setBaroStationaryAccelToleranceMps2(value: Double)
    suspend fun setBaroFreezeWhenMoving(enabled: Boolean)
    suspend fun setBaroMovingSlopeFactor(value: Double)
    suspend fun setBaroAltitudeDisplaySmoothingAlpha(alpha: Double)
    suspend fun setAltAltitudeDisplaySmoothingAlpha(alpha: Double)
    suspend fun setRopeTrackingEnabled(enabled: Boolean)
}
