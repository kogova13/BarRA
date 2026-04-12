package com.barra.app

import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.barra.app.ui.BarRaBottomNav
import com.barra.app.ui.BarRaNavItem
import com.barra.app.ui.BarRaRootBackground
import com.barra.app.ui.BarRaTopBar
import com.barra.app.ui.theme.BarRaTheme
import com.barra.core.model.AppSettings
import com.barra.core.model.BarometerRepository
import com.barra.core.model.ChartAggregatesRepository
import com.barra.core.model.LogRepository
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.RopeHistoryRepository
import com.barra.core.model.RopeSessionController
import com.barra.core.model.SettingsRepository
import com.barra.core.model.ThemeMode
import com.barra.feature.home.HomeScreen
import com.barra.feature.log.LogScreen
import com.barra.feature.rope.RopeScreen
import com.barra.feature.settings.SettingsScreen
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as BarRaApplication
        if (savedInstanceState == null) {
            app.graphHolder.acquire()
        }
        enableEdgeToEdge()
        setContent {
            val graph = app.graphHolder.requireGraph()
            BarRaApp(
                settingsRepository = graph.settingsRepository,
                barometerRepository = graph.barometerRepository,
                logRepository = graph.logRepository,
                ropeSessionController = graph.ropeSessionController,
                ropeHistoryRepository = graph.ropeHistoryRepository,
                ropeBuildingRepository = graph.ropeBuildingRepository,
                chartAggregatesRepository = graph.chartAggregatesRepository,
                foregroundRecording = app.foregroundRecording,
                onStartBackgroundRecording = { RecordingForegroundService.start(this@MainActivity) },
                onStopBackgroundRecording = { RecordingForegroundService.stop(this@MainActivity) },
            )
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            (application as BarRaApplication).graphHolder.release()
        }
        super.onDestroy()
    }
}

private enum class Tab(
    val route: String,
    val topTitleRes: Int,
    val navLabelRes: Int,
) {
    HOME("home", R.string.top_title_home, R.string.nav_home),
    ROPE("rope", R.string.top_title_rope, R.string.nav_rope),
    LOG("log", R.string.top_title_log, R.string.nav_log),
    SETTINGS("settings", R.string.top_title_settings, R.string.nav_settings),
}

private val tabRoutes = listOf(Tab.HOME, Tab.ROPE, Tab.LOG, Tab.SETTINGS)

@Composable
fun BarRaApp(
    settingsRepository: SettingsRepository,
    barometerRepository: BarometerRepository,
    logRepository: LogRepository,
    ropeSessionController: RopeSessionController,
    ropeHistoryRepository: RopeHistoryRepository,
    ropeBuildingRepository: RopeBuildingRepository,
    chartAggregatesRepository: ChartAggregatesRepository,
    foregroundRecording: StateFlow<Boolean>,
    onStartBackgroundRecording: () -> Unit,
    onStopBackgroundRecording: () -> Unit,
) {
    val appSettings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)

    LaunchedEffect(appSettings.appLocale) {
        AppLocaleController.apply(appSettings.appLocale)
    }

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (appSettings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val dynamicColor = appSettings.dynamicColorsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val navItems = listOf(
        BarRaNavItem(Tab.HOME.route, stringResource(Tab.HOME.navLabelRes), Icons.Filled.Home),
        BarRaNavItem(Tab.ROPE.route, stringResource(Tab.ROPE.navLabelRes), Icons.Outlined.Waves),
        BarRaNavItem(Tab.LOG.route, stringResource(Tab.LOG.navLabelRes), Icons.AutoMirrored.Filled.List),
        BarRaNavItem(Tab.SETTINGS.route, stringResource(Tab.SETTINGS.navLabelRes), Icons.Filled.Settings),
    )

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    BarRaTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                // Light theme: тёмные иконки в статус-баре и навигации; тёмная тема — светлые.
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
        BarRaRootBackground(glassEffectEnabled = appSettings.glassEffectEnabled) {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination
            val selectedRoute = tabRoutes.firstOrNull { tab ->
                currentDestination?.hierarchy?.any { it.route == tab.route } == true
            }?.route ?: Tab.HOME.route

            val topTitleRes = tabRoutes.firstOrNull { it.route == selectedRoute }?.topTitleRes
                ?: Tab.HOME.topTitleRes
            val topTitle = stringResource(topTitleRes)

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                bottomBar = {
                    BarRaBottomNav(
                        glassEffectEnabled = appSettings.glassEffectEnabled,
                        items = navItems,
                        selectedRoute = selectedRoute,
                        onSelect = { route ->
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                },
            ) { innerPadding ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    BarRaTopBar(
                        title = topTitle,
                        onToggleTheme = {
                            scope.launch {
                                when (appSettings.themeMode) {
                                    ThemeMode.SYSTEM -> {
                                        if (systemDark) {
                                            settingsRepository.setThemeMode(ThemeMode.LIGHT)
                                        } else {
                                            settingsRepository.setThemeMode(ThemeMode.DARK)
                                        }
                                    }
                                    ThemeMode.DARK -> settingsRepository.setThemeMode(ThemeMode.LIGHT)
                                    ThemeMode.LIGHT -> settingsRepository.setThemeMode(ThemeMode.DARK)
                                }
                            }
                        },
                    )
                    NavHost(
                        navController = navController,
                        startDestination = Tab.HOME.route,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        composable(Tab.HOME.route) {
                            HomeScreen(
                                barometerRepository = barometerRepository,
                                settingsRepository = settingsRepository,
                                chartAggregatesRepository = chartAggregatesRepository,
                            )
                        }
                        composable(Tab.ROPE.route) {
                            RopeScreen(
                                barometerRepository = barometerRepository,
                                ropeSessionController = ropeSessionController,
                                ropeHistoryRepository = ropeHistoryRepository,
                                ropeBuildingRepository = ropeBuildingRepository,
                                settingsRepository = settingsRepository,
                                foregroundRecordingActiveFlow = foregroundRecording,
                                onStartBackgroundRecording = onStartBackgroundRecording,
                                onStopBackgroundRecording = onStopBackgroundRecording,
                            )
                        }
                        composable(Tab.LOG.route) { LogScreen(logRepository = logRepository) }
                        composable(Tab.SETTINGS.route) {
                            SettingsScreen(settingsRepository = settingsRepository)
                        }
                    }
                }
            }
        }
    }
}
