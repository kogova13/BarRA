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
    val powerMode: PowerMode,
    val altMediumReminderMinutes: Int,
    val ropeActiveReminderMinutes: Int,
    val powerModeConfirmationTimeoutMinutes: Int,
    val ropeShortSessionMinutes: Int,
    val ropeQuickDurationsMinutes: List<Int>,
    val targetSoundMode: TargetSoundMode,
    val targetDistanceThresholdsMeters: List<Int>,
    val targetVoiceUnit: TargetVoiceUnit,
    val targetVoiceFloorStep: Int,
    val targetArrivalThresholdM: Float,
    /** Медиана + шок + быстрый IIR: ветка **Alt** (лестница / высота). */
    val medianWindowSize: Int,
    val iirAlpha: Double,
    val shockThresholdMps2: Double,
    /** Jerk threshold (m/s^3) for anti-shock contamination gate. */
    val jerkThresholdMps3: Double,
    /** Hold contamination after jerk spike (ms). */
    val jerkHoldMillis: Int,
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
     * EMA on altitude for Rope/RA display when `PowerMode.ROPE_ACTIVE` is enabled.
     */
    /** Rope stationary detection threshold by |verticalSpeed| (m/s). */
    val ropeStationaryVsThresholdMps: Double,
    /** Rope stationary clamp around baseline (meters). */
    val ropeStationaryClampM: Double,
    /** Floor switch debounce when candidate differs from stable floor (ms). */
    val ropeFloorDebounceMs: Int,
    /** Alarm anti-flap debounce for enter/exit zone (ms). */
    val ropeAlarmDebounceMs: Int,
    /** Strict floor lock duration right after calibrate (ms). */
    val ropePostCalibrateLockMs: Int,
    /** Freeze Rope display for this period after shock/tap spike (ms). */
    val ropeShockFreezeMs: Int,
    /** Spike detector threshold by |verticalSpeed| for Rope anti-shock gate (m/s). */
    val ropeSpikeVsThresholdMps: Double,
    /** Kalman measurement sigma for Rope/RA altitude (meters). */
    val ropeKalmanMeasurementSigmaM: Double,
    /** Kalman process acceleration sigma for Rope/RA model (m/s^2). */
    val ropeKalmanProcessAccelSigmaMps2: Double,
    /** For RA A/B: disable anti-shock freeze gate, keep Kalman + clamp only. */
    val raStrictRealtimeEnabled: Boolean,
    /**
     * Max |vertical speed| (m/s) between RA median altitude samples before gradient clamp.
     * Lower = stronger tap/squeeze protection; higher = faster following real motion (e.g. fast hand lift).
     */
    val raGradientClampMaxVsMps: Double,
    /**
     * Base cap (meters) on Kalman output step per tick while shock/burst is active; scaled by innovation tier.
     * Typical industrial descenders allow ~2 m/s vertical — keep gradient clamp ≥ that to avoid “broken” display.
     */
    val raPostKalmanShockMaxStepM: Double,
    /**
     * Ceiling for consecutive IMU shock streak in RA (freeze / Dev Center). Pipeline clamps here.
     */
    val raShockStreakCap: Int,
    /**
     * While [RunningFilterPipeline] stays shock-contaminated, reset streak to 0 every this many ms
     * (0 = off). Helps unstick pathological “infinite shock” without clearing contamination itself.
     */
    val raShockStaleResetMs: Int,
    /**
     * ZUPT: max variance of linear-accel Z (m²/s⁴) in the sliding window to count as “quiet”.
     * Lower = stricter (less false ZUPT on micro-motion); higher = more ZUPT / stronger zero-velocity nudges.
     */
    val raZuptLinzVarMax: Double,
    /**
     * ZUPT: ms of continuous calm ([raZuptLinzVarMax]) before applying v=0 pseudo-measurement.
     */
    val raZuptHoldMs: Int,
    /** ZUPT: variance of the v=0 pseudo-measurement (m²/s²). Lower = gentler ZUPT pull. */
    val raZuptMeasurementRV: Double,
    /**
     * Scales jerk variance into extra Kalman R: `R *= 1 + raJerkRVarAlpha * Var(jerk)`.
     * Lower = less baro suppression from IMU jerk noise.
     */
    val raJerkRVarAlpha: Double,
    /**
     * Upper cap on the jerk-scaled multiplier applied to baro measurement variance R during IMU shock
     * (replaces fixed ×10 in pipeline). Higher = stronger distrust of baro when jerky.
     */
    val raShockRMaxMultiplier: Double,
    /**
     * When |innovation| is in the “moderate” band during shock, R is scaled by at most this factor
     * vs base (typically lower than [raShockRMaxMultiplier]) so lifts are not fully frozen.
     */
    val raShockRModerateMultiplier: Double,
    /**
     * Pressure-burst mode: multiply base R by this value (strong baro suppression).
     */
    val raBurstRMaxMultiplier: Double,
    /**
     * During burst with large |innovation| (real motion), use this multiplier instead of full burst,
     * capped by [raBurstRMaxMultiplier].
     */
    val raBurstRTaperMultiplier: Double,
    /**
     * If raw median altitude jumps vs previous gradient input by at least this (m), extend tap-ignore
     * (pressure-only spike). Higher = fewer false suppressions; lower = more tap protection.
     */
    val raPressureSpikeJumpM: Double,
    /** Duration (ms) of tap-ignore after a pressure spike jump. Shorter = less “pause after bump”. */
    val raPressureSpikeIgnoreMs: Int,
    /** Keep lightweight 24/7 background weather tracking via foreground service. */
    val backgroundTrackingEnabled: Boolean,
    /** Eco write interval for background profile (ms). */
    val backgroundEcoSamplePeriodMs: Int,
    /**
     * Rope «операторский» UI: меньше подсказок и второстепенных подписей на экране здания.
     */
    val ropeOperatorUiEnabled: Boolean,
    /**
     * Home chart uses an in-memory live buffer (bypassing Room aggregates) for `ALT_MEDIUM`
     * and `ROPE_ACTIVE`. Disable to force the historical DB-based chart in every mode (for A/B).
     */
    val liveChartEnabled: Boolean,
    /** Live-buffer window for `ROPE_ACTIVE` (seconds, clamped 10..600). */
    val liveChartWindowRaSec: Int,
    /** Live-buffer window for `ALT_MEDIUM` (seconds, clamped 30..3600). */
    val liveChartWindowAltSec: Int,
    /**
     * Decimation factor for `raw_data` writes in `ROPE_ACTIVE` mode.
     * 1 = write every sample (default, no change in behavior).
     * N = write one of every N samples. Display, Kalman and live chart keep 100% of
     * samples; only persistent Room writes are thinned. Clamped 1..20.
     */
    val raRawDataWriteDecimation: Int,
    /** Auto-enable the daily DB maintenance worker (retention + optional VACUUM). */
    val maintenanceEnabled: Boolean,
    /** Days of `raw_data` kept before the worker trims older rows. Clamped 3..180. */
    val rawRetentionDays: Int,
    /** Days of `aggregated_data` kept. Clamped 14..730. */
    val aggregatedRetentionDays: Int,
    /** Days of `diagnostic_log` kept. Clamped 1..30. */
    val diagLogRetentionDays: Int,
    /** Minimum days between VACUUM runs. 0 disables VACUUM entirely. Clamped 0..30. */
    val vacuumEveryDays: Int,
    /** Timestamp of the last VACUUM (millis since epoch). Internal bookkeeping. */
    val lastVacuumMillis: Long,
    /** Timestamp of the last successful maintenance run (millis since epoch). */
    val lastMaintenanceRunMillis: Long,
    /**
     * Visual style for the RA screen tapes (left floor column + right altitude limb).
     * Toggled via a pill on the RA toolbar. Defaults to [RaTapeStyle.AVIATION]
     * (historical look); [RaTapeStyle.ENGINEERING] renders a schematic building-facade
     * tape without alpha fade at the edges.
     */
    val raTapeStyle: RaTapeStyle,
    /**
     * RA screen dev overlay: filter “check engine” badges, 1‑minute altitude sparkline,
     * quick filter dropdown. Enabled from Dev Center (not intended for end users).
     */
    val raDevRaFilterHudEnabled: Boolean,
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
            powerMode = PowerMode.ECO,
            altMediumReminderMinutes = 60,
            ropeActiveReminderMinutes = 15,
            powerModeConfirmationTimeoutMinutes = 2,
            ropeShortSessionMinutes = 15,
            ropeQuickDurationsMinutes = listOf(5, 10, 15, 20, 30, 45, 60),
            targetSoundMode = TargetSoundMode.VOICE,
            targetDistanceThresholdsMeters = listOf(50, 25, 12, 6, 3, 1),
            targetVoiceUnit = TargetVoiceUnit.DISTANCE,
            targetVoiceFloorStep = 1,
            targetArrivalThresholdM = 1f,
            medianWindowSize = 11,
            iirAlpha = 0.25,
            shockThresholdMps2 = 18.0,
            jerkThresholdMps3 = 14.0,
            jerkHoldMillis = 500,
            baroSlowIirAlpha = 0.035,
            baroInputMaxSlopeHpaPerSec = BaroWeatherInputLimiter.Default.maxSlopeHpaPerSec,
            baroStationaryAccelToleranceMps2 = BaroWeatherInputLimiter.Default.stationaryAccelToleranceMps2,
            baroFreezeWhenMoving = BaroWeatherInputLimiter.Default.freezeWhenMoving,
            baroMovingSlopeFactor = BaroWeatherInputLimiter.Default.movingSlopeFactor,
            baroAltitudeDisplaySmoothingAlpha = 1.0,
            altAltitudeDisplaySmoothingAlpha = 1.0,
            ropeStationaryVsThresholdMps = 0.08,
            ropeStationaryClampM = 0.35,
            ropeFloorDebounceMs = 1500,
            ropeAlarmDebounceMs = 1200,
            ropePostCalibrateLockMs = 15_000,
            ropeShockFreezeMs = 800,
            ropeSpikeVsThresholdMps = 1.8,
            ropeKalmanMeasurementSigmaM = 0.017,
            ropeKalmanProcessAccelSigmaMps2 = 0.5,
            raStrictRealtimeEnabled = false,
            // Industrial descenders (~2 m/s); default clamp must not block legitimate fast descent.
            raGradientClampMaxVsMps = 3.0,
            raPostKalmanShockMaxStepM = 0.55,
            // Shorter cap + stale reset: less “memory” after vibration ends.
            raShockStreakCap = 60,
            raShockStaleResetMs = 4_000,
            raZuptLinzVarMax = 0.55,
            raZuptHoldMs = 650,
            raZuptMeasurementRV = 0.012,
            raJerkRVarAlpha = 0.012,
            raShockRMaxMultiplier = 10.0,
            raShockRModerateMultiplier = 3.0,
            raBurstRMaxMultiplier = 30.0,
            raBurstRTaperMultiplier = 8.0,
            raPressureSpikeJumpM = 0.52,
            raPressureSpikeIgnoreMs = 300,
            backgroundTrackingEnabled = false,
            backgroundEcoSamplePeriodMs = 60_000,
            ropeOperatorUiEnabled = false,
            liveChartEnabled = true,
            liveChartWindowRaSec = 60,
            liveChartWindowAltSec = 300,
            raRawDataWriteDecimation = 1,
            maintenanceEnabled = true,
            rawRetentionDays = 14,
            aggregatedRetentionDays = 180,
            diagLogRetentionDays = 7,
            vacuumEveryDays = 7,
            lastVacuumMillis = 0L,
            lastMaintenanceRunMillis = 0L,
            raTapeStyle = RaTapeStyle.AVIATION,
            raDevRaFilterHudEnabled = false,
        )
    }
}

/**
 * RA tape style for the current screen. Aviation tape for light/dark/system;
 * engineering (blueprint) tape when the engineering **theme** is active.
 * Top-bar tape toggle was removed — style follows theme only.
 */
fun AppSettings.effectiveRaTapeStyle(): RaTapeStyle =
    when (themeMode) {
        ThemeMode.ENGINEERING -> RaTapeStyle.ENGINEERING
        else -> RaTapeStyle.AVIATION
    }
