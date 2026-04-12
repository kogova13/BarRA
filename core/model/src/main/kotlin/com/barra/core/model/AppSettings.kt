package com.barra.core.model

/**
 * Single snapshot of user preferences (DataStore / [SettingsRepository]).
 */
data class AppSettings(
    val themeMode: ThemeMode,
    val dynamicColorsEnabled: Boolean,
    val glassEffectEnabled: Boolean,
    /** UI language; applied via AppCompat per-app locales. */
    val appLocale: AppLocaleOption,
    val pressureUnit: PressureUnit,
    val altitudeUnit: AltitudeUnit,
    /** Hours for home trend + chart (1, 3, 6, 12, 24, 48, 72). */
    val analysisWindowHours: Int,
    val pollingMode: PollingMode,
    /** Медиана + шок + быстрый IIR: ветка **Alt** (лестница / высота). */
    val medianWindowSize: Int,
    val iirAlpha: Double,
    val shockThresholdMps2: Double,
    /**
     * Медленный IIR поверх той же медианы: ветка **Baro** (крупная цифра давления и тренд погоды).
     * Меньше значение — плавнее, больше — быстрее реакция на синоптику.
     */
    val baroSlowIirAlpha: Double,
    /** Ограничение скорости изменения входа Baro после медианы (гПа/с); см. [BaroWeatherInputLimiter]. */
    val baroInputMaxSlopeHpaPerSec: Double,
    /** Порог «покоя» по |‖a‖−g| (м/с²) для ветки Baro. */
    val baroStationaryAccelToleranceMps2: Double,
    /** Не тянуть Baro за медианой, пока устройство не в покое. */
    val baroFreezeWhenMoving: Boolean,
    /** Доп. ужесточение наклона при движении: множитель к [baroInputMaxSlopeHpaPerSec]. */
    val baroMovingSlopeFactor: Double,
    /**
     * EMA on raw altitude for **Baro** subtitle (meters): `s = α·raw + (1−α)·s_prev`. Use **1** for no extra smoothing.
     */
    val baroAltitudeDisplaySmoothingAlpha: Double,
    /**
     * EMA on raw altitude for **Alt** hero (meters). **1** = follow pipeline instantly.
     */
    val altAltitudeDisplaySmoothingAlpha: Double,
    /**
     * Rope: пока использует ту же высоту, что и Alt ([observeLiveAltitude]); флаг оставлен для будущих режимов.
     */
    val ropeTrackingEnabled: Boolean,
) {
    companion object {
        /** Used before DataStore emits the first value. */
        val Default = AppSettings(
            themeMode = ThemeMode.SYSTEM,
            dynamicColorsEnabled = true,
            glassEffectEnabled = true,
            appLocale = AppLocaleOption.SYSTEM,
            pressureUnit = PressureUnit.HPA,
            altitudeUnit = AltitudeUnit.METERS,
            analysisWindowHours = 6,
            pollingMode = PollingMode.LOW,
            medianWindowSize = 5,
            iirAlpha = 0.25,
            shockThresholdMps2 = 15.0,
            baroSlowIirAlpha = 0.035,
            baroInputMaxSlopeHpaPerSec = BaroWeatherInputLimiter.Default.maxSlopeHpaPerSec,
            baroStationaryAccelToleranceMps2 = BaroWeatherInputLimiter.Default.stationaryAccelToleranceMps2,
            baroFreezeWhenMoving = BaroWeatherInputLimiter.Default.freezeWhenMoving,
            baroMovingSlopeFactor = BaroWeatherInputLimiter.Default.movingSlopeFactor,
            baroAltitudeDisplaySmoothingAlpha = 1.0,
            altAltitudeDisplaySmoothingAlpha = 1.0,
            ropeTrackingEnabled = false,
        )
    }
}
