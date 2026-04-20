package com.barra.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barra.app.R
import com.barra.core.model.ThemeMode

@Composable
fun BarRaTopBar(
    title: String,
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onHelpClick: () -> Unit,
    onDevClick: () -> Unit,
    modifier: Modifier = Modifier,
    extraAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (title.equals("Ra", ignoreCase = true) || title.contains("Вер")) {
            RaBrandMark(
                text = "BarRa",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        } else {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TopIconPill(onClick = onDevClick, iconSize = 22.dp) {
                Icon(
                    imageVector = Icons.Outlined.BugReport,
                    contentDescription = "Dev",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (extraAction != null) {
                extraAction()
            }
            TopIconPill(onClick = onHelpClick, iconSize = 22.dp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = "Help",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp),
                )
            }
            var menuExpanded by remember { mutableStateOf(false) }
            val themeTriggerIcon = when (themeMode) {
                ThemeMode.LIGHT -> Icons.Outlined.LightMode
                ThemeMode.DARK -> Icons.Outlined.DarkMode
                ThemeMode.ENGINEERING -> Icons.Outlined.Engineering
                ThemeMode.SYSTEM -> {
                    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    if (isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode
                }
            }
            Box {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clickable { menuExpanded = true },
                ) {
                    Icon(
                        imageVector = themeTriggerIcon,
                        contentDescription = stringResource(R.string.top_theme_bp_label),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .size(22.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.top_theme_day)) },
                        onClick = {
                            onThemeModeSelected(ThemeMode.LIGHT)
                            menuExpanded = false
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.LightMode, contentDescription = null)
                        },
                        trailingIcon = {
                            if (themeMode == ThemeMode.LIGHT) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.top_theme_night)) },
                        onClick = {
                            onThemeModeSelected(ThemeMode.DARK)
                            menuExpanded = false
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.DarkMode, contentDescription = null)
                        },
                        trailingIcon = {
                            if (themeMode == ThemeMode.DARK) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.top_theme_blueprint)) },
                        onClick = {
                            onThemeModeSelected(ThemeMode.ENGINEERING)
                            menuExpanded = false
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Engineering, contentDescription = null)
                        },
                        trailingIcon = {
                            if (themeMode == ThemeMode.ENGINEERING) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TopIconPill(
    onClick: () -> Unit,
    iconSize: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.padding(start = 6.dp),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(iconSize + 18.dp)) {
            content()
        }
    }
}

/**
 * Same pill as used for Dev/Help/Theme, exposed to callers that need to render a
 * context-specific toggle between Dev and Help (e.g. the RA tape-style switcher).
 */
@Composable
fun BarRaTopBarActionPill(
    onClick: () -> Unit,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp,
    content: @Composable () -> Unit,
) {
    TopIconPill(onClick = onClick, iconSize = iconSize, content = content)
}
