package com.barra.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Mix [fraction] of white into this colour (0…1). Used for blueprint outline lifts. */
private fun Color.lightenTowardsWhite(fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red + (1f - red) * f,
        green = green + (1f - green) * f,
        blue = blue + (1f - blue) * f,
        alpha = alpha,
    )
}

/**
 * Night theme: [BarRaRef.Gray100] canvas, [BarRaRef.Gray90] surfaces; brand [primary] = amber;
 * [secondary] = product blue; [tertiary] = success green; [error] = RA red.
 */
private val DarkColors = darkColorScheme(
    primary = BarRaRef.Amber50,
    onPrimary = Color(0xFF1A1A1A),
    primaryContainer = Color(0xFF4A3D1A),
    onPrimaryContainer = Color(0xFFFFE082),
    secondary = BarRaRef.Blue60,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF1E3A5C),
    onSecondaryContainer = Color(0xFFE7F1FF),
    tertiary = BarRaRef.Green50,
    onTertiary = Color(0xFF0D2618),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = BarRaRef.Gray100,
    onBackground = Color(0xFFFFFFFF),
    surface = BarRaRef.Gray90,
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2C),
    onSurfaceVariant = Color(0xFFB0B0B0),
    surfaceContainer = Color(0xFF242424),
    surfaceContainerHigh = Color(0xFF2E2E2E),
    outline = Color(0xFF5A5A5A),
    outlineVariant = Color(0xFF3A3A3A),
    error = BarRaRef.Red50,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF5C1F1F),
    onErrorContainer = Color(0xFFFFDAD6),
)

/**
 * Day theme: [BarRaRef.GrayDayCanvas] / [BarRaRef.GrayDaySurface]; [primary] = amber (brand);
 * [secondary] = blue CTA; [tertiary] = success / ECO green.
 */
private val LightColors = lightColorScheme(
    primary = BarRaRef.Amber50,
    onPrimary = Color(0xFF1A1A1A),
    primaryContainer = Color(0xFFFFEFD6),
    onPrimaryContainer = Color(0xFF5C3D00),
    secondary = BarRaRef.Blue60,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7F1FF),
    onSecondaryContainer = Color(0xFF052C65),
    tertiary = BarRaRef.Green50,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF065F46),
    background = BarRaRef.GrayDayCanvas,
    onBackground = Color(0xFF1A1A2E),
    surface = BarRaRef.GrayDaySurface,
    onSurface = Color(0xFF1A1A2E),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF5F6368),
    surfaceContainer = Color(0xFFF3F5F8),
    surfaceContainerHigh = Color(0xFFECEFF4),
    outline = Color(0xFFDADCE0),
    outlineVariant = Color(0xFFE8EAED),
    error = BarRaRef.Red50,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD8),
    onErrorContainer = Color(0xFF410002),
)

/**
 * Engineering / blueprint: [BarRaRef.Blue90] canvas, [BarRaRef.Blue80] elevated surfaces;
 * same semantic roles for accent / success / error as other themes.
 */
private val BlueprintColors = darkColorScheme(
    primary = BarRaRef.Amber50,
    onPrimary = Color(0xFF0A1A34),
    primaryContainer = Color(0xFF4A3D1A),
    onPrimaryContainer = Color(0xFFFFE082),
    secondary = BarRaRef.Blue60,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF1A3F6E),
    onSecondaryContainer = Color(0xFFE7F1FF),
    tertiary = BarRaRef.Green50,
    onTertiary = Color(0xFF0A1A34),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = BarRaRef.Blue90,
    onBackground = Color(0xFFE8EEFB),
    surface = BarRaRef.Blue80,
    onSurface = Color(0xFFE8EEFB),
    surfaceVariant = Color(0xFF142E55),
    onSurfaceVariant = Color(0xFFB6C7E6),
    surfaceContainer = Color(0xFF0F2648),
    surfaceContainerHigh = Color(0xFF132F58),
    outline = Color(0xFF7EA1D0).lightenTowardsWhite(0.10f),
    outlineVariant = Color(0xFF41608F).lightenTowardsWhite(0.12f),
    error = BarRaRef.Red50,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF5C1F1F),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun BarRaTheme(
    darkTheme: Boolean,
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean,
    engineering: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        engineering -> BlueprintColors
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
