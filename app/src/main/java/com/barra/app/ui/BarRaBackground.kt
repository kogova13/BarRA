package com.barra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Composable
fun BarRaRootBackground(
    glassEffectEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val base = MaterialTheme.colorScheme.background
    val isDark = base.luminance() < 0.5f

    Box(modifier = modifier.fillMaxSize()) {
        if (glassEffectEnabled) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (isDark) {
                                listOf(
                                    Color(0xFF0A0A0A),
                                    Color(0xFF171717),
                                    Color(0xFF0A0A0A),
                                )
                            } else {
                                listOf(
                                    Color(0xFFFAFAFA),
                                    Color(0xFFF3F4F6),
                                    Color(0xFFFFFFFF),
                                )
                            },
                        ),
                    ),
            )
            if (isDark) {
                Box(
                    Modifier
                        .size(280.dp)
                        .offset((-80).dp, (-80).dp)
                        .blur(72.dp)
                        .background(Color.White.copy(alpha = 0.06f), CircleShape),
                )
                Box(
                    Modifier
                        .size(320.dp)
                        .offset(200.dp, 280.dp)
                        .blur(72.dp)
                        .background(Color(0xFF404040).copy(alpha = 0.25f), CircleShape),
                )
                Box(
                    Modifier
                        .size(260.dp)
                        .offset((-40).dp, 520.dp)
                        .blur(72.dp)
                        .background(Color(0xFF262626).copy(alpha = 0.45f), CircleShape),
                )
            } else {
                Box(
                    Modifier
                        .size(280.dp)
                        .offset((-80).dp, (-80).dp)
                        .blur(72.dp)
                        .background(Color.White.copy(alpha = 0.65f), CircleShape),
                )
                Box(
                    Modifier
                        .size(340.dp)
                        .offset(180.dp, 240.dp)
                        .blur(72.dp)
                        .background(Color(0xFFE5E7EB).copy(alpha = 0.55f), CircleShape),
                )
                Box(
                    Modifier
                        .size(280.dp)
                        .offset((-20).dp, 500.dp)
                        .blur(72.dp)
                        .background(Color(0xFFF3F4F6).copy(alpha = 0.75f), CircleShape),
                )
            }
        } else {
            Box(Modifier.fillMaxSize().background(base))
        }
        content()
    }
}
