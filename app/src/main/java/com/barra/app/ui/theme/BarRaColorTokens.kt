package com.barra.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * **Level 1 — Reference tokens.** Raw palette only; no UI semantics.
 * Keep `res/values/colors.xml` in sync (same hex) for XML (notifications, etc.).
 */
object BarRaRef {
    val Gray10 = Color(0xFFF8FAFC)
    /** Day app canvas — slightly cool / “dirty” vs pure white. */
    val GrayDayCanvas = Color(0xFFE8EAEE)
    /** Day elevated surfaces (cards, sheets) — off-white. */
    val GrayDaySurface = Color(0xFFF0F2F5)
    val Gray90 = Color(0xFF1E1E1E)
    /** Night background (slightly deeper than [Gray90] for subtle lift of [surface]). */
    val Gray100 = Color(0xFF121212)

    val Blue60 = Color(0xFF0D6EFD)
    /** Blueprint “card” surface — slightly above [Blue90]. */
    val Blue80 = Color(0xFF102A5C)
    val Blue90 = Color(0xFF081D4C)

    val Amber50 = Color(0xFFF59E0B)
    val Red50 = Color(0xFFEF4444)
    val Green50 = Color(0xFF10B981)
}

/**
 * **Level 2 — Semantic roles** (mapped in [BarRaTheme] → Material 3 [androidx.compose.material3.ColorScheme]):
 * - `background` / `onBackground` — screen canvas
 * - `surface` / `onSurface` — cards, notification neutral base
 * - `primary` / `onPrimary` — brand amber ([BarRaRef.Amber50]) on **all** themes
 * - `secondary` — product blue CTAs ([BarRaRef.Blue60])
 * - `tertiary` — success / ECO ([BarRaRef.Green50])
 * - `error` — RA / danger ([BarRaRef.Red50])
 *
 * **Level 3 — Component mapping** (use these slots in composables; no extra locals required):
 * - Floor row: active label → `primary`; active border → `primary`; default fill → `surface`
 * - Notification shade: neutral template → disable `colorized`; accent only via `setColor` / icon, not full card fill
 */
