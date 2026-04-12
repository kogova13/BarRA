package com.barra.app.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Чуть выше контраст вторичного текста и линий на тёмном фоне (в т.ч. «стекло»). */
private val DarkColors = darkColorScheme(
    onSurfaceVariant = Color(0xFFC8CDD5),
    outline = Color(0xFF6B7280),
    outlineVariant = Color(0xFF4B5563),
)

/** Вторичный текст на светлом читается на серых подложках. */
private val LightColors = lightColorScheme(
    onSurfaceVariant = Color(0xFF4B5563),
    outlineVariant = Color(0xFFD1D5DB),
)

@Composable
fun BarRaTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
