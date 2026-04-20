package com.barra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BarRaBottomNav(
    glassEffectEnabled: Boolean,
    items: List<BarRaNavItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassBg = Brush.verticalGradient(
        colorStops = if (isDark) {
            arrayOf(
                0.0f to Color.White.copy(alpha = 0.18f),
                0.22f to Color.White.copy(alpha = 0.08f),
                0.58f to MaterialTheme.colorScheme.surface.copy(alpha = 0.08f),
                1.0f to Color.Black.copy(alpha = 0.18f),
            )
        } else {
            arrayOf(
                0.0f to Color.White.copy(alpha = 0.72f),
                0.35f to Color.White.copy(alpha = 0.48f),
                1.0f to MaterialTheme.colorScheme.surface.copy(alpha = 0.38f),
            )
        },
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(
                elevation = if (glassEffectEnabled) 14.dp else 0.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.18f),
            )
            .clip(shape)
            .background(
                if (glassEffectEnabled) {
                    glassBg
                } else {
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface,
                        ),
                    )
                },
                shape,
            )
            .border(
                width = 1.dp,
                color = if (isDark) {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = shape,
            )
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { item ->
            val sel = item.route == selectedRoute
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(item.route) }
                    .background(
                        if (sel) {
                            if (glassEffectEnabled) Color.White.copy(alpha = if (isDark) 0.16f else 0.55f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                        } else {
                            Color.Transparent
                        },
                        RoundedCornerShape(16.dp),
                    )
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val tint = if (sel) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (item.route == "rope") {
                    RaBrandMark(
                        text = "RA",
                        tint = tint,
                    )
                } else {
                    Icon(
                        item.icon,
                        contentDescription = item.label,
                        modifier = Modifier.size(22.dp),
                        tint = tint,
                    )
                    Text(
                        item.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tint,
                    )
                }
            }
        }
    }
}

data class BarRaNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)
