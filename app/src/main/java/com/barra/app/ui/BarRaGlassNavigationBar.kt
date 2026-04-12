package com.barra.app.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun BarRaGlassNavigationBar(
    glassEffectEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    NavigationBar(
        modifier = modifier,
        containerColor = if (glassEffectEnabled) {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.62f)
        } else {
            NavigationBarDefaults.containerColor
        },
        tonalElevation = if (glassEffectEnabled) 0.dp else NavigationBarDefaults.Elevation,
        content = content,
    )
}
