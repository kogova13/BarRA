package com.barra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.barra.feature.rope.LocalBarRaHazeState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
fun BarRaRootBackground(
    glassEffectEnabled: Boolean,
    modifier: Modifier = Modifier,
    engineeringMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val base = MaterialTheme.colorScheme.background
    val isDark = base.luminance() < 0.5f
    val hazeState = remember { HazeState() }

    Box(modifier = modifier.fillMaxSize()) {
        if (engineeringMode) {
            // Blueprint sheet: very dark blueprint-blue base under a softly
            // smoked lighter overlay. A barely-visible grid is drawn on top so
            // the canvas reads as "technical drawing paper" without fighting
            // the foreground for attention.
            Box(Modifier.fillMaxSize().background(base))
            if (glassEffectEnabled) {
                // Very light vignette only — keeps depth without washing out the grid.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0D2449).copy(alpha = 0.14f),
                                    Color(0xFF061632).copy(alpha = 0.0f),
                                    Color(0xFF050F25).copy(alpha = 0.10f),
                                ),
                            ),
                        ),
                )
            }
            BlueprintGridOverlay()
            // Barely-visible office-building silhouette under the grid —
            // a "ghost" architectural drawing of a modern high-rise so the
            // engineering background feels like a real blueprint page
            // without distracting from the foreground UI. Uses the same
            // cool off-white as the grid at a very low alpha.
            BlueprintBuildingSilhouette()
            CompositionLocalProvider(LocalBarRaHazeState provides null) {
                content()
            }
            return@Box
        }
        val backdropBlurActive = glassEffectEnabled && !isDark
        if (glassEffectEnabled) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (backdropBlurActive) {
                            Modifier.hazeSource(state = hazeState)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (isDark) Color(0xFF000000) else base),
                )
                if (isDark) {
                    // Soft radial tint in header area to separate top controls from content.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF162033).copy(alpha = 0.34f),
                                        Color(0xFF000000).copy(alpha = 0.0f),
                                    ),
                                    radius = 780f,
                                    center = androidx.compose.ui.geometry.Offset(260f, 80f),
                                    tileMode = TileMode.Clamp,
                                ),
                            ),
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFFAFAFA),
                                        Color(0xFFF3F4F6),
                                        Color(0xFFFFFFFF),
                                    ),
                                ),
                            ),
                    )
                }
                if (isDark) {
                    Box(
                        Modifier
                            .size(280.dp)
                            .offset((-80).dp, (-80).dp)
                            .blur(72.dp)
                            .background(Color(0xFFFFD54F).copy(alpha = 0.06f), CircleShape),
                    )
                    Box(
                        Modifier
                            .size(320.dp)
                            .offset(200.dp, 280.dp)
                            .blur(72.dp)
                            .background(Color(0xFF2A3445).copy(alpha = 0.28f), CircleShape),
                    )
                    Box(
                        Modifier
                            .size(260.dp)
                            .offset((-40).dp, 520.dp)
                            .blur(72.dp)
                            .background(Color(0xFF1F1F1F).copy(alpha = 0.42f), CircleShape),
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
            }
        } else {
            Box(Modifier.fillMaxSize().background(base))
        }
        CompositionLocalProvider(
            LocalBarRaHazeState provides if (backdropBlurActive) hazeState else null,
        ) {
            content()
        }
    }
}

/**
 * Very subtle blueprint grid overlay for the engineering theme. Two tiers:
 * a fine 16.dp minor grid and a 96.dp major grid. Both use a cool off-white
 * stroke with low alpha so the grid "hints" at drafting paper without ever
 * competing with the UI above it.
 */
@Composable
private fun BlueprintGridOverlay() {
    val density = LocalDensity.current
    val minorStepPx = with(density) { 16.dp.toPx() }
    val majorStepPx = with(density) { 96.dp.toPx() }
    val minorStrokePx = with(density) { 0.6.dp.toPx() }
    val majorStrokePx = with(density) { 0.9.dp.toPx() }
    val minorColor = Color(0xFFB6C7E6).copy(alpha = 0.06f)
    val majorColor = Color(0xFFB6C7E6).copy(alpha = 0.10f)

    Canvas(modifier = Modifier.fillMaxSize()) {
        var x = 0f
        while (x <= size.width) {
            drawLine(
                color = minorColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = minorStrokePx,
            )
            x += minorStepPx
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(
                color = minorColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = minorStrokePx,
            )
            y += minorStepPx
        }
        x = 0f
        while (x <= size.width) {
            drawLine(
                color = majorColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = majorStrokePx,
            )
            x += majorStepPx
        }
        y = 0f
        while (y <= size.height) {
            drawLine(
                color = majorColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = majorStrokePx,
            )
            y += majorStepPx
        }
    }
}

/**
 * Stylised "ghost" of a modern office high-rise drawn as a blueprint
 * line drawing: a tall main body with a setback upper section, regular
 * vertical columns of windows + horizontal floor lines, a simple antenna
 * at the top. All strokes use the same off-white as [BlueprintGridOverlay]
 * at ~0.07-0.10 alpha so the silhouette "hints" at a building behind the
 * UI without ever becoming the visual focus.
 *
 * The drawing is positioned in the bottom-right quadrant and takes ~55%
 * of the viewport height so it leaves the central column of the screen
 * (where the two tapes + info block live) mostly clean.
 */
@Composable
private fun BlueprintBuildingSilhouette() {
    val density = LocalDensity.current
    val strokePx = with(density) { 1.dp.toPx() }
    val thinStrokePx = with(density) { 0.6.dp.toPx() }
    val outline = Color(0xFFB6C7E6).copy(alpha = 0.12f)
    val detail = Color(0xFFB6C7E6).copy(alpha = 0.07f)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val W = size.width
        val H = size.height
        // Reference drawing canvas — bottom-right quadrant of the screen.
        val buildingH = H * 0.58f
        val buildingTop = H - buildingH - H * 0.12f
        val buildingBottom = H - H * 0.06f
        val mainW = W * 0.42f
        val mainLeft = W * 0.32f
        val mainRight = mainLeft + mainW
        val setbackH = buildingH * 0.28f
        val setbackW = mainW * 0.52f
        val setbackLeft = mainLeft + (mainW - setbackW) * 0.15f
        val setbackRight = setbackLeft + setbackW
        val setbackTop = buildingTop
        val setbackBottom = setbackTop + setbackH
        val mainBodyTop = setbackBottom

        // Antenna.
        drawLine(
            color = outline,
            start = Offset((setbackLeft + setbackRight) / 2f, setbackTop - H * 0.06f),
            end = Offset((setbackLeft + setbackRight) / 2f, setbackTop),
            strokeWidth = strokePx,
        )
        // Setback (upper) block outline.
        drawRectOutline(setbackLeft, setbackTop, setbackRight, setbackBottom, outline, strokePx)
        // Main body outline.
        drawRectOutline(mainLeft, mainBodyTop, mainRight, buildingBottom, outline, strokePx)

        // Horizontal floor lines — evenly spaced across the main body.
        val mainFloors = 14
        val mainFloorStep = (buildingBottom - mainBodyTop) / mainFloors
        var fy = mainBodyTop + mainFloorStep
        repeat(mainFloors - 1) {
            drawLine(
                color = detail,
                start = Offset(mainLeft, fy),
                end = Offset(mainRight, fy),
                strokeWidth = thinStrokePx,
            )
            fy += mainFloorStep
        }
        // Vertical window columns on the main body.
        val mainCols = 6
        val mainColStep = (mainRight - mainLeft) / mainCols
        var cx = mainLeft + mainColStep
        repeat(mainCols - 1) {
            drawLine(
                color = detail,
                start = Offset(cx, mainBodyTop),
                end = Offset(cx, buildingBottom),
                strokeWidth = thinStrokePx,
            )
            cx += mainColStep
        }
        // Setback floor / window lines (fewer, tighter).
        val setFloors = 5
        val setFloorStep = (setbackBottom - setbackTop) / setFloors
        var sy = setbackTop + setFloorStep
        repeat(setFloors - 1) {
            drawLine(
                color = detail,
                start = Offset(setbackLeft, sy),
                end = Offset(setbackRight, sy),
                strokeWidth = thinStrokePx,
            )
            sy += setFloorStep
        }
        val setCols = 3
        val setColStep = (setbackRight - setbackLeft) / setCols
        var scx = setbackLeft + setColStep
        repeat(setCols - 1) {
            drawLine(
                color = detail,
                start = Offset(scx, setbackTop),
                end = Offset(scx, setbackBottom),
                strokeWidth = thinStrokePx,
            )
            scx += setColStep
        }

        // Adjacent short building on the left to give the skyline a bit of
        // depth — shares the same ground line.
        val shortLeft = W * 0.08f
        val shortRight = mainLeft - W * 0.02f
        val shortTop = buildingBottom - buildingH * 0.55f
        drawRectOutline(shortLeft, shortTop, shortRight, buildingBottom, outline, strokePx)
        val shortFloors = 7
        val shortFloorStep = (buildingBottom - shortTop) / shortFloors
        var syy = shortTop + shortFloorStep
        repeat(shortFloors - 1) {
            drawLine(
                color = detail,
                start = Offset(shortLeft, syy),
                end = Offset(shortRight, syy),
                strokeWidth = thinStrokePx,
            )
            syy += shortFloorStep
        }
        val shortCols = 3
        val shortColStep = (shortRight - shortLeft) / shortCols
        var scxx = shortLeft + shortColStep
        repeat(shortCols - 1) {
            drawLine(
                color = detail,
                start = Offset(scxx, shortTop),
                end = Offset(scxx, buildingBottom),
                strokeWidth = thinStrokePx,
            )
            scxx += shortColStep
        }

        // Ground baseline spanning both buildings.
        drawLine(
            color = outline,
            start = Offset(W * 0.04f, buildingBottom),
            end = Offset(W * 0.96f, buildingBottom),
            strokeWidth = strokePx,
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRectOutline(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
    strokeWidth: Float,
) {
    drawLine(color, Offset(left, top), Offset(right, top), strokeWidth)
    drawLine(color, Offset(right, top), Offset(right, bottom), strokeWidth)
    drawLine(color, Offset(right, bottom), Offset(left, bottom), strokeWidth)
    drawLine(color, Offset(left, bottom), Offset(left, top), strokeWidth)
}
