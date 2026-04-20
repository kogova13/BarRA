package com.barra.feature.rope

import androidx.compose.runtime.staticCompositionLocalOf
import dev.chrisbanes.haze.HazeState

/** Non-null while [com.barra.app.ui.BarRaRootBackground] exposes a haze source (classic day + glass). */
val LocalBarRaHazeState = staticCompositionLocalOf<HazeState?> { null }
