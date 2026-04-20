package com.barra.core.model

/**
 * One-shot RA tuning bundles for field A/B (smoothness vs noise vs responsiveness).
 * Applied via [SettingsRepository.applyRaTestPreset].
 */
enum class RaTestPreset {
    /** Recommended start: ~2.5 m/s gradient corridor, faster post-Kalman catch-up, moderate Q. */
    BALANCED_START,
    /** Rope access / yo-yo: wider stationary band for healer, shorter shock “memory”. */
    ROPE_ACCESS_YOYO,
    /** Lift / fast vertical: open gradient, high Q, calmer shock gate. */
    LIFT_RESPONSIVE,
    /** Strong noise suppression: tight gradient, sensitive shock, low Q. */
    AGGRESSIVE_NOISE,
    /** Screen squeeze / typing: sensitive pressure-spike tap-ignore (rest like balanced). */
    SCREEN_TAPS,
    /** Diagnostic: strict realtime + higher measurement R (bypass clamps for root-cause checks). */
    STRICT_DIAGNOSTIC,
}
