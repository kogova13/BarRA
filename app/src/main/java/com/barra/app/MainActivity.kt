package com.barra.app

import android.Manifest
import android.app.Activity
import android.app.ForegroundServiceStartNotAllowedException
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import com.barra.app.ui.DevScreenDialog
import com.barra.app.ui.HelpScreenDialog
import com.barra.app.ui.theme.BarRaTheme
import com.barra.core.model.AppSettings
import com.barra.core.model.BarometerRepository
import com.barra.core.model.CalibrationState
import com.barra.core.model.ChartAggregatesRepository
import com.barra.core.model.DevCenterStore
import com.barra.core.model.DiagnosticLogRepository
import com.barra.core.model.MslSourceKind
import com.barra.core.model.PowerModeController
import com.barra.core.model.RaTapeStyle
import com.barra.core.model.RopeBuildingCatalogRepository
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.RopeHistoryRepository
import com.barra.core.model.RopeWorkSessionRepository
import com.barra.core.model.RopeSessionController
import com.barra.core.model.SettingsRepository
import com.barra.core.model.ThemeMode
import com.barra.feature.home.HomeScreen
import com.barra.feature.log.LogScreen
import com.barra.feature.rope.RaScreen
import com.barra.feature.settings.SettingsScreen
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

private fun Context.tryLastKnownLatLonForAutoMsl(): Pair<Double, Double>? {
    val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (!coarse && !fine) return null
    val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    for (p in providers) {
        if (!lm.isProviderEnabled(p)) continue
        @Suppress("MissingPermission")
        val loc = lm.getLastKnownLocation(p) ?: continue
        return loc.latitude to loc.longitude
    }
    return null
}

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
                powerModeController = graph.powerModeController,
                diagnosticLogRepository = graph.diagnosticLogRepository,
                ropeSessionController = graph.ropeSessionController,
                ropeHistoryRepository = graph.ropeHistoryRepository,
                ropeBuildingRepository = graph.ropeBuildingRepository,
                ropeBuildingCatalogRepository = graph.ropeBuildingCatalogRepository,
                ropeWorkSessionRepository = graph.ropeWorkSessionRepository,
                chartAggregatesRepository = graph.chartAggregatesRepository,
                foregroundRecording = app.foregroundRecording,
                onStartBackgroundRecording = { safeStartRecordingService(this@MainActivity) },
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

/**
 * Wraps [RecordingForegroundService.start] in a try/catch that swallows
 * [ForegroundServiceStartNotAllowedException] (Android 12+, API 31).
 *
 * The call site in [BarRaApp] only invokes this while the app is in the
 * foreground, but lifecycle race conditions (e.g. the Compose effect fires
 * during ON_STOP) or OEM-specific FGS policies can still trip the exception.
 * Crashing the app for a background-tracking start attempt is worse than
 * silently dropping the start and letting the next foreground transition
 * retry, which is what this helper does.
 */
private fun safeStartRecordingService(activity: Activity) {
    try {
        RecordingForegroundService.start(activity)
    } catch (t: Throwable) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            t is ForegroundServiceStartNotAllowedException
        ) {
            timber.log.Timber.w(t, "Foreground service start denied by OS; will retry on next foreground")
        } else {
            timber.log.Timber.w(t, "Unexpected error starting recording foreground service")
        }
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
    powerModeController: PowerModeController,
    diagnosticLogRepository: DiagnosticLogRepository,
    ropeSessionController: RopeSessionController,
    ropeHistoryRepository: RopeHistoryRepository,
    ropeBuildingRepository: RopeBuildingRepository,
    ropeBuildingCatalogRepository: RopeBuildingCatalogRepository,
    ropeWorkSessionRepository: RopeWorkSessionRepository,
    chartAggregatesRepository: ChartAggregatesRepository,
    foregroundRecording: StateFlow<Boolean>,
    onStartBackgroundRecording: () -> Unit,
    onStopBackgroundRecording: () -> Unit,
) {
    val appSettings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)
    val foregroundActive by foregroundRecording.collectAsStateWithLifecycle(initialValue = false)
    val effectivePollingMode by powerModeController.effectivePollingMode.collectAsStateWithLifecycle(initialValue = com.barra.core.model.PollingMode.ECO)
    val powerState by powerModeController.state.collectAsStateWithLifecycle()
    val calibration by barometerRepository.observeCalibration()
        .collectAsStateWithLifecycle(initialValue = CalibrationState.Uncalibrated)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val autoMslAttempted = remember { androidx.compose.runtime.mutableStateOf(false) }
    var appInForeground by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> appInForeground = true
                Lifecycle.Event.ON_STOP -> appInForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(appSettings.appLocale) {
        AppLocaleController.apply(appSettings.appLocale)
    }
    // Android 12+ forbids startForegroundService() from a backgrounded app unless
    // the app has a special exemption. We therefore start the FGS while the app is
    // still in the foreground (when the setting is on) and keep it running even
    // after the app backgrounds. The service is only stopped when the user
    // explicitly disables `backgroundTrackingEnabled`.
    LaunchedEffect(appSettings.backgroundTrackingEnabled, foregroundActive, appInForeground) {
        if (appSettings.backgroundTrackingEnabled && appInForeground && !foregroundActive) {
            onStartBackgroundRecording()
        } else if (!appSettings.backgroundTrackingEnabled && foregroundActive) {
            onStopBackgroundRecording()
        }
    }
    LaunchedEffect(calibration) {
        if (autoMslAttempted.value) return@LaunchedEffect
        autoMslAttempted.value = true
        if (calibration !is CalibrationState.Uncalibrated) return@LaunchedEffect
        val coords = context.tryLastKnownLatLonForAutoMsl() ?: return@LaunchedEffect
        val (lat, lon) = coords
        val suggested = barometerRepository.fetchSuggestedMslOpenMeteo(lat, lon).getOrNull() ?: return@LaunchedEffect
        barometerRepository.applyMslCalibration(
            referencePressureHpa = suggested,
            sourceKind = MslSourceKind.OPEN_METEO,
            sourceDetail = "%.5f,%.5f".format(Locale.US, lat, lon),
        )
    }
    LaunchedEffect(appSettings, effectivePollingMode, powerState) {
        DevCenterStore.updateSection(
            "Power pipeline",
            buildString {
                appendLine("powerMode=${appSettings.powerMode.name}")
                appendLine("effectivePollingMode=${effectivePollingMode.name}")
                appendLine("altMediumReminderMin=${appSettings.altMediumReminderMinutes}")
                appendLine("raReminderMin=${appSettings.ropeActiveReminderMinutes}")
                appendLine("confirmTimeoutMin=${appSettings.powerModeConfirmationTimeoutMinutes}")
                appendLine("raShortSessionMin=${appSettings.ropeShortSessionMinutes}")
                appendLine("raQuickDurations=${appSettings.ropeQuickDurationsMinutes}")
                appendLine("bgTracking=${appSettings.backgroundTrackingEnabled}")
                appendLine("bgEcoSampleMs=${appSettings.backgroundEcoSamplePeriodMs}")
                appendLine("awaitingConfirmation=${powerState.awaitingUserConfirmation}")
                appendLine("ropeRemainingMs=${powerState.ropeSessionRemainingMillis}")
                appendLine("ropeDurationMs=${powerState.ropeSessionDurationMillis}")
                appendLine("lastReminderAtMs=${powerState.lastReminderAtMillis}")
                appendLine("confirmDeadlineAtMs=${powerState.confirmationDeadlineAtMillis}")
                appendLine("lastUserAckAtMs=${powerState.lastUserAckAtMillis}")
                appendLine("enteredAtMs=${powerState.enteredAtMillis} expiresAtMs=${powerState.expiresAtMillis}")
                appendLine("source=${powerState.sourceScreen.name}/${powerState.sourceAction.name}")
            },
        )
    }

    val systemDark = isSystemInDarkTheme()
    val engineeringMode = appSettings.themeMode == ThemeMode.ENGINEERING
    val darkTheme = when (appSettings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
        // Blueprint sheet is dark-ish, so system bars must use light content.
        ThemeMode.ENGINEERING -> true
    }
    // Static semantic palettes from BarRaColorTokens / Theme.kt — dynamic Material colors disabled
    // so Day / Night / Engineering stay aligned with reference tokens.
    val dynamicColor = false

    val navItems = listOf(
        BarRaNavItem(Tab.HOME.route, stringResource(Tab.HOME.navLabelRes), Icons.Filled.Home),
        BarRaNavItem(Tab.ROPE.route, stringResource(Tab.ROPE.navLabelRes), Icons.Outlined.Waves),
        BarRaNavItem(Tab.LOG.route, stringResource(Tab.LOG.navLabelRes), Icons.AutoMirrored.Filled.List),
        BarRaNavItem(Tab.SETTINGS.route, stringResource(Tab.SETTINGS.navLabelRes), Icons.Filled.Settings),
    )

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    BarRaTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        engineering = engineeringMode,
    ) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                // Light theme: тёмные иконки в статус-баре и навигации; тёмная тема — светлые.
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
        BarRaRootBackground(
            glassEffectEnabled = appSettings.glassEffectEnabled,
            engineeringMode = engineeringMode,
        ) {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination
            val selectedRoute = tabRoutes.firstOrNull { tab ->
                currentDestination?.hierarchy?.any { it.route == tab.route } == true
            }?.route ?: Tab.HOME.route

            val topTitleRes = tabRoutes.firstOrNull { it.route == selectedRoute }?.topTitleRes
                ?: Tab.HOME.topTitleRes
            val topTitle = stringResource(topTitleRes)
            var showHelp by remember { mutableStateOf(false) }
            var showDev by remember { mutableStateOf(false) }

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
                        themeMode = appSettings.themeMode,
                        onThemeModeSelected = { mode ->
                            scope.launch { settingsRepository.setThemeMode(mode) }
                        },
                        onHelpClick = { showHelp = true },
                        onDevClick = { showDev = true },
                    )
                    if (showHelp) {
                        HelpScreenDialog(onClose = { showHelp = false })
                    }
                    if (showDev) {
                        DevScreenDialog(
                            onClose = { showDev = false },
                            settingsRepository = settingsRepository,
                        )
                    }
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
                                powerModeController = powerModeController,
                                chartAggregatesRepository = chartAggregatesRepository,
                            )
                        }
                        composable(Tab.ROPE.route) {
                            RaScreen(
                                barometerRepository = barometerRepository,
                                powerModeController = powerModeController,
                                settingsRepository = settingsRepository,
                                ropeBuildingRepository = ropeBuildingRepository,
                                ropeBuildingCatalogRepository = ropeBuildingCatalogRepository,
                            )
                        }
                        composable(Tab.LOG.route) {
                            LogScreen(diagnosticLogRepository = diagnosticLogRepository)
                        }
                        composable(Tab.SETTINGS.route) {
                            SettingsScreen(
                                settingsRepository = settingsRepository,
                                powerModeController = powerModeController,
                            )
                        }
                    }
                }
            }
        }
    }
}
