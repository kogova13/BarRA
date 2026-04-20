package com.barra.feature.home

import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SouthEast
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.math.UnitConverter
import com.barra.core.math.analysisDurationMillis
import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.AppLocaleOption
import com.barra.core.model.AppSettings
import com.barra.core.model.AltitudeSample
import com.barra.core.model.AltitudeUnit
import com.barra.core.model.BarometerRepository
import com.barra.core.model.CalibrationState
import com.barra.core.model.ChartAggregatesRepository
import com.barra.core.model.ChartBucket
import com.barra.core.model.DevCenterStore
import com.barra.core.model.MslSourceKind
import com.barra.core.model.PowerMode
import com.barra.core.model.PowerModeController
import com.barra.core.model.PowerModeSourceAction
import com.barra.core.model.PowerModeSourceScreen
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.PressureUnit
import com.barra.core.model.SettingsRepository
import com.barra.core.model.ThemeMode
import com.barra.core.model.TrendSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class HomeChartMode { BARO, ALT }

/** Baro cares about synoptic-scale trend; never use a window shorter than 1 h. */
private const val BARO_MIN_TREND_HOURS = 1

/** Hard cap on retained live samples, independent of power-mode cadence. */
private const val LIVE_CHART_MAX_SAMPLES = 1200

private data class LiveSample(
    val timestampMillis: Long,
    val pressureHpa: Double?,
    val altitudeMeters: Double?,
    val verticalSpeedMps: Double,
)

private fun analysisHoursForMode(mode: HomeChartMode, settingsHours: Int): Int =
    when (mode) {
        HomeChartMode.BARO -> max(BARO_MIN_TREND_HOURS, settingsHours)
        HomeChartMode.ALT -> settingsHours
    }

private const val METERS_TO_FEET = 3.280839895

private enum class AltimeterSensitivityMode { ECO, ACTIVE, RA }
private val WINDOW_MINUTES_STEPS = listOf(
    10, 30, 60, 120, 180, 360, 720, 1440, 4320, 10080, 20160, 43200, 64800, 103680,
)

private fun nearestWindowMinutes(value: Int): Int =
    WINDOW_MINUTES_STEPS.minByOrNull { kotlin.math.abs(it - value) } ?: 60

private fun windowLabel(minutes: Int): String = when {
    minutes < 60 -> "${minutes}m"
    minutes < 1440 -> "${minutes / 60}h"
    else -> "${minutes / 1440}d"
}

private fun emaAltitudeMeters(prev: Double?, raw: Double, alpha: Double): Double {
    if (prev == null) return raw
    return alpha * raw + (1.0 - alpha) * prev
}

@Composable
private fun wholeAltitudeSubtitle(meters: Double, unit: AltitudeUnit): String = when (unit) {
    AltitudeUnit.METERS -> stringResource(R.string.home_altitude_whole_m, meters.roundToInt())
    AltitudeUnit.FEET -> stringResource(
        R.string.home_altitude_whole_ft,
        (meters * METERS_TO_FEET).roundToInt(),
    )
}

@Composable
fun HomeScreen(
    barometerRepository: BarometerRepository,
    settingsRepository: SettingsRepository,
    powerModeController: PowerModeController,
    chartAggregatesRepository: ChartAggregatesRepository,
    modifier: Modifier = Modifier,
) {
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)
    val powerModeState by powerModeController.state.collectAsStateWithLifecycle()
    val glass = settings.glassEffectEnabled
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val lineColor = if (isDark) Color(0xFF4B5563) else Color(0xFFD1D5DB)
    val axisColor = if (isDark) Color(0xFFF9FAFB) else Color(0xFF111827)

    var filtered by remember { mutableStateOf<FilteredPressureSample?>(null) }
    var altitude by remember { mutableStateOf<AltitudeSample?>(null) }
    var baroSmoothedAltM by remember { mutableStateOf<Double?>(null) }
    var altSmoothedAltM by remember { mutableStateOf<Double?>(null) }
    var calibration by remember { mutableStateOf<CalibrationState>(CalibrationState.Uncalibrated) }
    var trend by remember { mutableStateOf<TrendSummary?>(null) }
    var chartModeName by rememberSaveable { mutableStateOf(HomeChartMode.BARO.name) }
    var chartMode by remember(chartModeName) {
        mutableStateOf(
            runCatching { HomeChartMode.valueOf(chartModeName) }.getOrDefault(HomeChartMode.BARO),
        )
    }
    val scope = rememberCoroutineScope()

    var homeTrendSnapshot by remember { mutableStateOf<TrendSummary?>(null) }
    var homeTrendDebouncePrimed by remember { mutableStateOf(false) }
    var chartErrorMessage by remember { mutableStateOf<String?>(null) }
    var chartLoadRequestedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var chartUiLastPushAt by remember { mutableLongStateOf(0L) }
    var chartUiBuckets by remember { mutableStateOf<List<ChartBucket>>(emptyList()) }

    var mslDialogOpen by remember { mutableStateOf(false) }
    var aglDialogOpen by remember { mutableStateOf(false) }
    var sensitivityDialogOpen by remember { mutableStateOf(false) }
    var shownAltReminderAtMillis by rememberSaveable { mutableLongStateOf(0L) }
    var showAltMediumReminderDialog by remember { mutableStateOf(false) }
    var pinchZoomAccumulator by remember { mutableStateOf(1f) }
    var selectedWindowMinutes by rememberSaveable {
        mutableIntStateOf(nearestWindowMinutes(settings.analysisWindowHours * 60))
    }
    LaunchedEffect(settings.analysisWindowHours) {
        val target = nearestWindowMinutes(settings.analysisWindowHours * 60)
        if (target != selectedWindowMinutes) selectedWindowMinutes = target
    }

    val requestedHours = ceil(selectedWindowMinutes / 60.0).toInt()
    val analysisHours = analysisHoursForMode(chartMode, requestedHours)
    val isNonEcoAltimeterMode = chartMode == HomeChartMode.ALT && powerModeState.currentMode != PowerMode.ECO

    LaunchedEffect(barometerRepository) {
        barometerRepository.observeLivePressure().collect { filtered = it }
    }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeLiveAltitude().collect { altitude = it }
    }

    // --- Live chart buffer (ALT / RA bypass Room aggregates) ---------------
    val liveSamples = remember { mutableStateListOf<LiveSample>() }
    var raOutputAltM by remember { mutableStateOf<Double?>(null) }
    var raOutputVsMps by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(barometerRepository, powerModeState.currentMode) {
        if (powerModeState.currentMode != PowerMode.ROPE_ACTIVE) {
            raOutputAltM = null
            raOutputVsMps = null
            return@LaunchedEffect
        }
        barometerRepository.observeRaAltitudeState().collect { s ->
            raOutputAltM = s.outputAltitudeMeters
            raOutputVsMps = s.outputVerticalSpeedMps
        }
    }
    val liveWindowMs = if (settings.liveChartEnabled) {
        when (powerModeState.currentMode) {
            PowerMode.ROPE_ACTIVE -> settings.liveChartWindowRaSec * 1000L
            PowerMode.ALT_MEDIUM -> settings.liveChartWindowAltSec * 1000L
            PowerMode.ECO -> 0L
        }
    } else {
        0L
    }
    val liveChartEnabled = liveWindowMs > 0L
    LaunchedEffect(powerModeState.currentMode) {
        if (!liveChartEnabled && liveSamples.isNotEmpty()) liveSamples.clear()
    }
    LaunchedEffect(
        liveChartEnabled,
        filtered?.timestampMillis,
        altitude?.timestampMillis,
        raOutputAltM,
    ) {
        if (!liveChartEnabled) return@LaunchedEffect
        val pressure = filtered?.baroWeatherPressureHpa
        val altitudeM = when (powerModeState.currentMode) {
            PowerMode.ROPE_ACTIVE -> raOutputAltM ?: altitude?.altitudeMeters
            else -> altitude?.altitudeMeters
        }
        if (pressure == null && altitudeM == null) return@LaunchedEffect
        val ts = filtered?.timestampMillis
            ?: altitude?.timestampMillis
            ?: System.currentTimeMillis()
        val vs = when (powerModeState.currentMode) {
            PowerMode.ROPE_ACTIVE -> raOutputVsMps ?: altitude?.verticalSpeedMps ?: 0.0
            else -> altitude?.verticalSpeedMps ?: 0.0
        }
        val last = liveSamples.lastOrNull()
        if (last != null && last.timestampMillis == ts) {
            liveSamples[liveSamples.lastIndex] = LiveSample(ts, pressure, altitudeM, vs)
        } else {
            liveSamples.add(LiveSample(ts, pressure, altitudeM, vs))
        }
        val cutoff = ts - liveWindowMs
        while (liveSamples.size > 1 && liveSamples.first().timestampMillis < cutoff) {
            liveSamples.removeAt(0)
        }
        while (liveSamples.size > LIVE_CHART_MAX_SAMPLES) {
            liveSamples.removeAt(0)
        }
    }

    LaunchedEffect(
        altitude?.timestampMillis,
        altitude?.altitudeMeters,
        settings.baroAltitudeDisplaySmoothingAlpha,
        settings.altAltitudeDisplaySmoothingAlpha,
    ) {
        val sample = altitude
        if (sample == null) {
            baroSmoothedAltM = null
            altSmoothedAltM = null
            return@LaunchedEffect
        }
        val raw = sample.altitudeMeters
        baroSmoothedAltM = emaAltitudeMeters(
            baroSmoothedAltM,
            raw,
            settings.baroAltitudeDisplaySmoothingAlpha,
        )
        altSmoothedAltM = emaAltitudeMeters(
            altSmoothedAltM,
            raw,
            settings.altAltitudeDisplaySmoothingAlpha,
        )
    }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeCalibration().collect { calibration = it }
    }
    LaunchedEffect(barometerRepository, analysisHours) {
        barometerRepository.observeTrend(analysisHours).collect { trend = it }
    }

    LaunchedEffect(trend?.deltaHpa, trend?.windowHours) {
        val t = trend
        if (t == null) {
            homeTrendSnapshot = null
            homeTrendDebouncePrimed = false
            return@LaunchedEffect
        }
        if (!homeTrendDebouncePrimed) {
            homeTrendSnapshot = t
            homeTrendDebouncePrimed = true
            return@LaunchedEffect
        }
        delay(BARO_ARC_TREND_DEBOUNCE_MS)
        homeTrendSnapshot = trend
    }

    val trendForUi = homeTrendSnapshot ?: trend

    var chartAnchor by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(analysisHours, isNonEcoAltimeterMode, selectedWindowMinutes) {
        while (isActive) {
            val now = System.currentTimeMillis()
            chartLoadRequestedAt = now
            runCatching {
                if (isNonEcoAltimeterMode) {
                    chartAggregatesRepository.refreshAggregatesMinutes(selectedWindowMinutes, now)
                } else {
                    chartAggregatesRepository.refreshAggregates(analysisHours, now)
                }
            }.onSuccess {
                chartErrorMessage = null
                chartAnchor = now
            }.onFailure {
                chartErrorMessage = it.message ?: "refresh_failed"
            }
            delay(45_000L)
        }
    }

    val chartFromMillis = chartAnchor - selectedWindowMinutes * 60_000L
    val chartBucketsFlow = remember(chartFromMillis) {
        chartAggregatesRepository.observeBucketsFrom(chartFromMillis)
    }
    val chartBuckets by chartBucketsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val lastLiveTs = liveSamples.lastOrNull()?.timestampMillis ?: 0L
    val liveSamplesSize = liveSamples.size
    LaunchedEffect(
        chartBuckets,
        chartMode,
        powerModeState.currentMode,
        liveChartEnabled,
        lastLiveTs,
        liveSamplesSize,
    ) {
        val now = System.currentTimeMillis()
        val adapted: List<ChartBucket> = if (liveChartEnabled) {
            liveSamples.map { s ->
                val p = s.pressureHpa ?: 0.0
                ChartBucket(
                    bucketStartMillis = s.timestampMillis,
                    bucketEndMillis = s.timestampMillis,
                    avgPressureHpa = p,
                    minPressureHpa = p,
                    maxPressureHpa = p,
                    avgAltitudeMeters = s.altitudeMeters ?: 0.0,
                    avgVerticalSpeedMps = s.verticalSpeedMps,
                )
            }
        } else {
            adaptBucketsRetroactive(
                buckets = chartBuckets,
                displayMode = chartMode,
                powerMode = powerModeState.currentMode,
            )
        }
        // UI throttle: avoid redrawing chart too often on dense bucket updates.
        // Live mode ticks faster but still benefits from 250ms coalescing.
        if (now - chartUiLastPushAt >= 250L || chartUiBuckets.size < 2 || adapted.size < 2) {
            chartUiBuckets = adapted
            chartUiLastPushAt = now
        }
    }
    val trendForChart = remember(trendForUi, chartMode, chartUiBuckets, selectedWindowMinutes) {
        if (chartMode != HomeChartMode.BARO || chartUiBuckets.size < 2) {
            trendForUi
        } else {
            trendFromPressureBuckets(chartUiBuckets, selectedWindowMinutes / 60.0)
        }
    }
    LaunchedEffect(
        chartMode,
        powerModeState.currentMode,
        selectedWindowMinutes,
        chartUiBuckets,
        trendForChart?.deltaHpa,
    ) {
        DevCenterStore.updateSection(
            "Home chart adaptation",
            buildString {
                appendLine("mode=${chartMode.name}")
                appendLine("powerMode=${powerModeState.currentMode.name}")
                appendLine("windowMin=$selectedWindowMinutes buckets=${chartUiBuckets.size}")
                appendLine("trendDelta=${trendForChart?.deltaHpa ?: 0.0} trendHours=${trendForChart?.windowHours ?: 0}")
                if (chartUiBuckets.isNotEmpty()) {
                    appendLine("firstBucket=${chartUiBuckets.first().bucketStartMillis} lastBucket=${chartUiBuckets.last().bucketEndMillis}")
                }
            },
        )
    }

    fun refreshChartNow() {
        scope.launch {
            val now = System.currentTimeMillis()
            chartLoadRequestedAt = now
            runCatching {
                if (isNonEcoAltimeterMode) {
                    chartAggregatesRepository.refreshAggregatesMinutes(selectedWindowMinutes, now)
                } else {
                    chartAggregatesRepository.refreshAggregates(analysisHours, now)
                }
            }.onSuccess {
                chartErrorMessage = null
                chartAnchor = now
            }.onFailure {
                chartErrorMessage = it.message ?: "refresh_failed"
            }
        }
    }
    val chartLoading = chartErrorMessage == null &&
        chartUiBuckets.size < 2 &&
        (System.currentTimeMillis() - chartLoadRequestedAt <= 4_000L)

    LaunchedEffect(powerModeState.currentMode, powerModeState.lastReminderAtMillis) {
        val reminderAt = powerModeState.lastReminderAtMillis ?: return@LaunchedEffect
        if (
            powerModeState.currentMode == PowerMode.ALT_MEDIUM &&
            reminderAt > shownAltReminderAtMillis
        ) {
            shownAltReminderAtMillis = reminderAt
            showAltMediumReminderDialog = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))

        BaroHero(
            filtered = filtered,
            displayPressureHpa = filtered?.baroWeatherPressureHpa,
            pressureUnit = settings.pressureUnit,
            axisColor = axisColor,
        )

        Spacer(Modifier.height(20.dp))

        AltHero(
            altitudeMeters = altSmoothedAltM ?: altitude?.altitudeMeters,
            calibration = calibration,
            altitudeUnit = settings.altitudeUnit,
            axisColor = axisColor,
        )
        MslAglRow(
            calibration = calibration,
            glass = glass,
            axisColor = axisColor,
            lineColor = lineColor,
            onMsl = { mslDialogOpen = true },
            onAgl = { aglDialogOpen = true },
        )

        if (mslDialogOpen) {
            MslCalibrationDialog(
                calibration = calibration,
                barometerRepository = barometerRepository,
                onDismiss = { mslDialogOpen = false },
            )
        }
        if (aglDialogOpen) {
            AglCalibrationDialog(
                calibration = calibration,
                barometerRepository = barometerRepository,
                onDismiss = { aglDialogOpen = false },
            )
        }
        if (sensitivityDialogOpen) {
            AltimeterSensitivityDialog(
                currentMode = when (powerModeState.currentMode) {
                    PowerMode.ECO -> AltimeterSensitivityMode.ECO
                    PowerMode.ALT_MEDIUM -> AltimeterSensitivityMode.ACTIVE
                    PowerMode.ROPE_ACTIVE -> AltimeterSensitivityMode.RA
                },
                onDismiss = { sensitivityDialogOpen = false },
                onSelect = { mode ->
                    scope.launch {
                        when (mode) {
                            AltimeterSensitivityMode.ECO -> powerModeController.returnToEco(
                                sourceScreen = PowerModeSourceScreen.ALT,
                                sourceAction = PowerModeSourceAction.MANUAL_ECO,
                            )
                            AltimeterSensitivityMode.ACTIVE -> powerModeController.activateAltMedium(
                                sourceScreen = PowerModeSourceScreen.ALT,
                            )
                            AltimeterSensitivityMode.RA -> powerModeController.startRopeActive(
                                durationMillis = settings.ropeShortSessionMinutes * 60_000L,
                                sourceScreen = PowerModeSourceScreen.ALT,
                                sourceAction = PowerModeSourceAction.SHORT_P3,
                            )
                        }
                    }
                },
            )
        }
        if (showAltMediumReminderDialog) {
            AlertDialog(
                onDismissRequest = { showAltMediumReminderDialog = false },
                title = { Text("ALT medium") },
                text = {
                    Text("Сейчас включён режим повышенного расхода энергии. Если высокая чувствительность больше не нужна, вернитесь в ECO.")
                },
                confirmButton = {
                    TextButton(onClick = { showAltMediumReminderDialog = false }) {
                        Text("Оставить")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                powerModeController.returnToEco(
                                    sourceScreen = PowerModeSourceScreen.ALT,
                                    sourceAction = PowerModeSourceAction.MANUAL_ECO,
                                )
                            }
                            showAltMediumReminderDialog = false
                        },
                    ) {
                        Text("ECO")
                    }
                },
            )
        }

        Spacer(Modifier.height(24.dp))

        val liveWindowMinutes = (liveWindowMs / 60_000L).toInt().coerceAtLeast(1)
        val effectiveWindowMinutes = if (liveChartEnabled) liveWindowMinutes else selectedWindowMinutes
        val effectiveWindowLabel = if (liveChartEnabled) {
            if (liveWindowMs < 60_000L) "${(liveWindowMs / 1000L)}s"
            else "${(liveWindowMs / 60_000L)}m"
        } else windowLabel(selectedWindowMinutes)
        val effectiveChartEndMillis = if (liveChartEnabled && lastLiveTs > 0L) lastLiveTs else chartAnchor

        TrendAndIntervalRow(
            displayMode = chartMode,
            trend = trendForChart,
            buckets = chartUiBuckets,
            intervalMinutes = effectiveWindowMinutes,
            intervalLabel = effectiveWindowLabel,
            pressureUnit = settings.pressureUnit,
            glass = glass,
            axisColor = axisColor,
            lineColor = lineColor,
            onInc = {
                val idx = WINDOW_MINUTES_STEPS.indexOf(selectedWindowMinutes).coerceAtLeast(0)
                val next = WINDOW_MINUTES_STEPS[(idx + 1).coerceAtMost(WINDOW_MINUTES_STEPS.lastIndex)]
                if (next != selectedWindowMinutes) {
                    selectedWindowMinutes = next
                    scope.launch { settingsRepository.setAnalysisWindowHours(ceil(next / 60.0).toInt()) }
                }
            },
            onDec = {
                val idx = WINDOW_MINUTES_STEPS.indexOf(selectedWindowMinutes).coerceAtLeast(0)
                val prev = WINDOW_MINUTES_STEPS[(idx - 1).coerceAtLeast(0)]
                if (prev != selectedWindowMinutes) {
                    selectedWindowMinutes = prev
                    scope.launch { settingsRepository.setAnalysisWindowHours(ceil(prev / 60.0).toInt()) }
                }
            },
            onRefresh = { refreshChartNow() },
        )

        Spacer(Modifier.height(12.dp))

        WireframeChartCard(
            buckets = chartUiBuckets,
            displayMode = chartMode,
            intervalHours = if (liveChartEnabled) 0 else analysisHours,
            intervalMinutes = effectiveWindowMinutes,
            chartEndMillis = effectiveChartEndMillis,
            pressureUnit = settings.pressureUnit,
            altitudeUnit = settings.altitudeUnit,
            glass = glass,
            lineColor = lineColor,
            axisColor = axisColor,
            isLoading = chartLoading,
            errorMessage = chartErrorMessage,
            onLinearZoomDrag = { dragX ->
                // One-finger linear zoom: drag left => zoom in, drag right => zoom out.
                pinchZoomAccumulator += dragX * 0.55f
                val currentIdx = WINDOW_MINUTES_STEPS.indexOf(selectedWindowMinutes).coerceAtLeast(0)
                val stepPx = 84f
                val nextIdx = when {
                    pinchZoomAccumulator <= -stepPx -> (currentIdx - 1).coerceAtLeast(0)
                    pinchZoomAccumulator >= stepPx -> (currentIdx + 1).coerceAtMost(WINDOW_MINUTES_STEPS.lastIndex)
                    else -> currentIdx
                }
                if (nextIdx != currentIdx) {
                    pinchZoomAccumulator = 0f
                    val next = WINDOW_MINUTES_STEPS[nextIdx]
                    selectedWindowMinutes = next
                    scope.launch {
                        settingsRepository.setAnalysisWindowHours(ceil(next / 60.0).toInt())
                    }
                }
            },
        )

        Spacer(Modifier.height(12.dp))

        WireframeModeSegmented(
            displayMode = chartMode,
            sensitivityMode = when (powerModeState.currentMode) {
                PowerMode.ECO -> AltimeterSensitivityMode.ECO
                PowerMode.ALT_MEDIUM -> AltimeterSensitivityMode.ACTIVE
                PowerMode.ROPE_ACTIVE -> AltimeterSensitivityMode.RA
            },
            onSelectMode = {
                chartMode = it
                chartModeName = it.name
            },
            onToggleMode = {
                val next = if (chartMode == HomeChartMode.BARO) HomeChartMode.ALT else HomeChartMode.BARO
                chartMode = next
                chartModeName = next.name
            },
            onOpenSensitivityDialog = { sensitivityDialogOpen = true },
            glass = glass,
            axisColor = axisColor,
            lineColor = lineColor,
        )

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun pressureUnitLabel(unit: PressureUnit): String = when (unit) {
    PressureUnit.HPA -> stringResource(R.string.home_pressure_unit_hpa)
    PressureUnit.MMHG -> stringResource(R.string.home_pressure_unit_mmhg)
    PressureUnit.INHG -> stringResource(R.string.home_pressure_unit_inhg)
}

@Composable
private fun BaroHero(
    filtered: FilteredPressureSample?,
    displayPressureHpa: Double?,
    pressureUnit: PressureUnit,
    axisColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            filtered == null || displayPressureHpa == null ->
                Text(stringResource(R.string.home_waiting), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val display = UnitConverter.pressureHpaToDisplay(displayPressureHpa, pressureUnit)
                val a11yPressure = stringResource(
                    R.string.home_a11y_pressure_value,
                    "%.1f".format(display),
                    pressureUnitLabel(pressureUnit),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "%.1f".format(display),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = axisColor,
                        style = TextStyle(
                            shadow = Shadow(
                                color = axisColor.copy(alpha = 0.32f),
                                offset = Offset(0f, 0f),
                                blurRadius = 14f,
                            ),
                        ),
                    )
                    Text(
                        text = " ${pressureUnitLabel(pressureUnit)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = axisColor,
                        modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
                    )
                }
                Text(
                    text = a11yPressure,
                    color = Color.Transparent,
                    fontSize = 1.sp,
                    modifier = Modifier.semantics { contentDescription = a11yPressure },
                )
            }
        }
    }
}

@Composable
private fun AltHero(
    altitudeMeters: Double?,
    calibration: CalibrationState,
    altitudeUnit: AltitudeUnit,
    axisColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            calibration is CalibrationState.Uncalibrated ->
                Text(stringResource(R.string.home_uncalibrated_alt), color = MaterialTheme.colorScheme.onSurfaceVariant)
            altitudeMeters == null ->
                Text(stringResource(R.string.home_waiting), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val whole = when (altitudeUnit) {
                    AltitudeUnit.METERS -> altitudeMeters.roundToInt()
                    AltitudeUnit.FEET -> (altitudeMeters * METERS_TO_FEET).roundToInt()
                }
                val unitLabel = when (altitudeUnit) {
                    AltitudeUnit.METERS -> stringResource(R.string.home_alt_unit_m)
                    AltitudeUnit.FEET -> stringResource(R.string.home_alt_unit_ft)
                }
                val a11yAltitude = stringResource(
                    R.string.home_a11y_altitude_value,
                    whole.toString(),
                    unitLabel,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = whole.toString(),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = axisColor,
                        style = TextStyle(
                            shadow = Shadow(
                                color = axisColor.copy(alpha = 0.30f),
                                offset = Offset(0f, 0f),
                                blurRadius = 12f,
                            ),
                        ),
                    )
                    Text(
                        text = " $unitLabel",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = axisColor,
                        modifier = Modifier.padding(bottom = 5.dp, start = 2.dp),
                    )
                }
                Text(
                    text = a11yAltitude,
                    color = Color.Transparent,
                    fontSize = 1.sp,
                    modifier = Modifier.semantics { contentDescription = a11yAltitude },
                )
            }
        }
    }
}

private object PressureArcBezier {
    const val LIMB_W = 240f
    private val p0 = Offset(0f, 3f)
    private val p1 = Offset(LIMB_W / 2f, 21f)
    private val p2 = Offset(LIMB_W, 3f)

    fun point(tt: Float): Offset {
        val u = 1f - tt
        val x = u * u * p0.x + 2f * u * tt * p1.x + tt * tt * p2.x
        val y = u * u * p0.y + 2f * u * tt * p1.y + tt * tt * p2.y
        return Offset(x, y)
    }

    fun tangent(tt: Float): Offset {
        val dx = 2f * (1f - tt) * (p1.x - p0.x) + 2f * tt * (p2.x - p1.x)
        val dy = 2f * (1f - tt) * (p1.y - p0.y) + 2f * tt * (p2.y - p1.y)
        return Offset(dx, dy)
    }

    fun gapCenterScreen(markerT: Float, widthPx: Float, heightPx: Float): Offset {
        val scale = widthPx / LIMB_W
        val ty = heightPx * 0.35f
        fun toScreen(o: Offset) = Offset(o.x * scale, o.y * scale + ty)
        val ahead = 0.15f
        val behind = 0.1125f
        val gapStart = max(0f, markerT - behind)
        val gapEnd = min(1f, markerT + ahead)
        val centerT = (gapStart + gapEnd) / 2f
        return toScreen(point(centerT))
    }
}

/**
 * Discrete tiers from pressure trend (decorative). Same thresholds as former arc icons.
 */
private fun baroTrendTier(trend: TrendSummary?): Int {
    if (trend == null) return 4
    val hours = trend.windowHours.coerceAtLeast(1)
    val rateHpaPerHour = trend.deltaHpa / hours
    return when {
        rateHpaPerHour < -1.15 -> 0
        rateHpaPerHour < -0.55 -> 1
        rateHpaPerHour < -0.15 -> 2
        rateHpaPerHour < 0.28 -> 3
        else -> 4
    }
}

private fun baroTrendIcon(tier: Int): ImageVector = when (tier.coerceIn(0, 4)) {
    0 -> Icons.Outlined.Thunderstorm
    1 -> Icons.Outlined.Bolt
    2 -> Icons.Outlined.WaterDrop
    3 -> Icons.Outlined.Cloud
    else -> Icons.Outlined.WbCloudy
}

/** Arc gap center along the Bezier, one slot per trend tier (left = stronger fall). */
private fun baroArcTForTier(tier: Int): Float {
    val t = tier.coerceIn(0, 4)
    val positions = floatArrayOf(0.14f, 0.30f, 0.48f, 0.66f, 0.82f)
    return positions[t]
}

private fun adaptBucketsRetroactive(
    buckets: List<ChartBucket>,
    displayMode: HomeChartMode,
    powerMode: PowerMode,
): List<ChartBucket> {
    if (buckets.size < 3) return buckets
    val (medianWindow, emaAlpha, spikeSigma) = when (powerMode) {
        PowerMode.ECO -> Triple(9, 0.18, 1.1)
        PowerMode.ALT_MEDIUM -> Triple(5, 0.36, 1.6)
        PowerMode.ROPE_ACTIVE -> {
            // Keep RA responsive but clip tap/squeeze spikes.
            if (displayMode == HomeChartMode.ALT) Triple(3, 0.62, 1.2) else Triple(3, 0.50, 1.4)
        }
    }
    val source = when (displayMode) {
        HomeChartMode.BARO -> buckets.map { it.avgPressureHpa }
        HomeChartMode.ALT -> buckets.map { it.avgAltitudeMeters }
    }
    val transformed = transformSeries(source, medianWindow, emaAlpha, spikeSigma)
    return buckets.mapIndexed { i, b ->
        when (displayMode) {
            HomeChartMode.BARO -> b.copy(
                avgPressureHpa = transformed[i],
                minPressureHpa = minOf(b.minPressureHpa, transformed[i]),
                maxPressureHpa = maxOf(b.maxPressureHpa, transformed[i]),
            )
            HomeChartMode.ALT -> b.copy(avgAltitudeMeters = transformed[i])
        }
    }
}

private fun transformSeries(
    values: List<Double>,
    medianWindow: Int,
    emaAlpha: Double,
    spikeSigma: Double,
): List<Double> {
    if (values.isEmpty()) return values
    val med = movingMedian(values, medianWindow.coerceAtLeast(3))
    val deltas = med.zipWithNext { a, b -> kotlin.math.abs(b - a) }
    val scale = (deltas.average().takeIf { it.isFinite() && it > 1e-9 } ?: 1e-3) * spikeSigma
    val clipped = med.mapIndexed { i, v ->
        if (i == 0) v else {
            val prev = med[i - 1]
            v.coerceIn(prev - scale, prev + scale)
        }
    }
    return ema(clipped, emaAlpha.coerceIn(0.08, 0.9))
}

private fun movingMedian(values: List<Double>, window: Int): List<Double> {
    val r = window / 2
    return values.indices.map { i ->
        val from = (i - r).coerceAtLeast(0)
        val to = (i + r).coerceAtMost(values.lastIndex)
        val slice = values.subList(from, to + 1).sorted()
        slice[slice.size / 2]
    }
}

private fun ema(values: List<Double>, alpha: Double): List<Double> {
    var prev = values.first()
    return values.map { v ->
        val next = alpha * v + (1.0 - alpha) * prev
        prev = next
        next
    }
}

private fun trendFromPressureBuckets(
    buckets: List<ChartBucket>,
    windowHours: Double,
): TrendSummary {
    val start = buckets.first().avgPressureHpa
    val end = buckets.last().avgPressureHpa
    return TrendSummary(
        windowHours = windowHours.coerceAtLeast(0.5).toInt().coerceAtLeast(1),
        startPressureHpa = start,
        endPressureHpa = end,
        deltaHpa = end - start,
        computedAtMillis = buckets.last().bucketEndMillis,
    )
}

/** After local motion stops changing the computed trend for this long, commit arc + icon. */
private const val BARO_ARC_TREND_DEBOUNCE_MS = 1_800L

/** Smoothed vertical speed (m/s) must exceed this to switch into climb / descend. */
private const val ALT_STAIRS_HYST_ENTER_MPS = 0.042

/** Smoothed |v| below this snaps the hysteresis state to “level”. */
private const val ALT_STAIRS_HYST_IDLE_MPS = 0.020

/** Commit ladder pose only after the hysteresis state stays stable this long. */
private const val ALT_STAIRS_DEBOUNCE_MS = 1_400L

private val AltStairPolyNorm: List<Offset> = listOf(
    Offset(0.18f, 0.78f),
    Offset(0.42f, 0.78f),
    Offset(0.42f, 0.58f),
    Offset(0.66f, 0.58f),
    Offset(0.66f, 0.40f),
    Offset(0.88f, 0.40f),
)

private fun altStairsHysteresisDir(prev: Int, smoothedVmps: Double): Int = when {
    smoothedVmps > ALT_STAIRS_HYST_ENTER_MPS -> 1
    smoothedVmps < -ALT_STAIRS_HYST_ENTER_MPS -> -1
    abs(smoothedVmps) < ALT_STAIRS_HYST_IDLE_MPS -> 0
    else -> prev
}

private fun offsetAlongStairPolyline(
    fraction: Float,
    width: Float,
    height: Float,
    normPoints: List<Offset>,
): Offset {
    if (normPoints.size < 2) return Offset.Zero
    val pts = normPoints.map { Offset(it.x * width, it.y * height) }
    val segLens = pts.zipWithNext { a, b ->
        hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
    }
    val total = segLens.sum().coerceAtLeast(1e-4f)
    var remaining = fraction.coerceIn(0f, 1f) * total
    for (i in segLens.indices) {
        val len = segLens[i]
        if (remaining <= len) {
            val t = if (len > 1e-4f) remaining / len else 0f
            val a = pts[i]
            val b = pts[i + 1]
            return Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        }
        remaining -= len
    }
    return pts.last()
}

private fun DrawScope.drawStickFigureOnStairs(
    feetCenter: Offset,
    color: Color,
    densityPx: Float,
    walkPhase: Float,
    descending: Boolean,
) {
    val s = densityPx
    val dir = if (descending) -1f else 1f
    val swing = sin((walkPhase * 2f * PI).toFloat()) * 0.4f
    val headR = 3.4f * s
    val hip = Offset(feetCenter.x, feetCenter.y - 6f * s)
    val neck = Offset(feetCenter.x, feetCenter.y - 13f * s)
    val headC = Offset(feetCenter.x, neck.y - headR - 1.2f * s)
    drawCircle(color, headR, headC, style = Stroke(width = 2f * s, cap = StrokeCap.Round))
    drawLine(color, neck, hip, 2f * s, cap = StrokeCap.Round)
    val spread = 5.5f * s * dir
    val lf = Offset(
        feetCenter.x - spread * 0.55f + swing * 3.2f * s * dir,
        feetCenter.y,
    )
    val rf = Offset(
        feetCenter.x + spread * 0.55f - swing * 3.2f * s * dir,
        feetCenter.y,
    )
    drawLine(color, hip, lf, 2f * s, cap = StrokeCap.Round)
    drawLine(color, hip, rf, 2f * s, cap = StrokeCap.Round)
    val shoulder = Offset(neck.x, neck.y + 2.5f * s)
    val armSwing = sin(((walkPhase + 0.25f) * 2f * PI).toFloat()) * 2.8f * s
    drawLine(
        color,
        shoulder,
        Offset(shoulder.x - 6.5f * s * dir, shoulder.y + 5f * s + armSwing),
        2f * s,
        cap = StrokeCap.Round,
    )
    drawLine(
        color,
        shoulder,
        Offset(shoulder.x + 6.5f * s * dir, shoulder.y + 5f * s - armSwing),
        2f * s,
        cap = StrokeCap.Round,
    )
}

@Composable
private fun AltitudeStairsIndicator(
    verticalSpeedMps: Double,
    sampleTimestampMillis: Long,
    enabled: Boolean,
    axisColor: Color,
) {
    val decorDesc = stringResource(R.string.home_alt_stairs_decor)
    var smoothedVs by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(enabled, sampleTimestampMillis, verticalSpeedMps) {
        if (!enabled) {
            smoothedVs = 0.0
            return@LaunchedEffect
        }
        smoothedVs = 0.14 * verticalSpeedMps + 0.86 * smoothedVs
    }

    var hysteresisDir by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled, smoothedVs) {
        if (!enabled) {
            hysteresisDir = 0
            return@LaunchedEffect
        }
        hysteresisDir = altStairsHysteresisDir(hysteresisDir, smoothedVs)
    }

    var committedDir by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled, hysteresisDir) {
        if (!enabled) {
            committedDir = 0
            return@LaunchedEffect
        }
        val target = hysteresisDir
        delay(ALT_STAIRS_DEBOUNCE_MS)
        if (hysteresisDir == target) committedDir = target
    }

    val targetAlong = when (committedDir) {
        1 -> 1f
        -1 -> 0f
        else -> 0.5f
    }
    val alongStairs by animateFloatAsState(
        targetValue = targetAlong,
        animationSpec = tween(2_200, easing = FastOutSlowInEasing),
        label = "altStairsAlong",
    )

    val infinite = rememberInfiniteTransition(label = "altStairsWalk")
    val walkPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "walkPhase",
    )

    val density = LocalDensity.current
    val dPx = density.density

    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .semantics { contentDescription = decorDesc },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .border(1.dp, axisColor.copy(alpha = 0.35f), CircleShape)
                .background(axisColor.copy(alpha = 0.06f)),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val strokeW = 2f * dPx
                val stairColor = axisColor.copy(alpha = 0.5f)
                fun n2s(o: Offset) = Offset(o.x * w, o.y * h)
                val sp = AltStairPolyNorm.map { n2s(it) }
                for (i in 0 until sp.size - 1) {
                    drawLine(stairColor, sp[i], sp[i + 1], strokeW, cap = StrokeCap.Round)
                }
                val base = offsetAlongStairPolyline(alongStairs, w, h, AltStairPolyNorm)
                val bob = if (committedDir != 0) {
                    sin(walkPhase * 2f * PI).toFloat() * 2.6f * dPx
                } else {
                    0f
                }
                val feet = base.copy(y = base.y + bob)
                drawStickFigureOnStairs(
                    feetCenter = feet,
                    color = axisColor.copy(alpha = 0.92f),
                    densityPx = dPx,
                    walkPhase = walkPhase,
                    descending = committedDir < 0,
                )
            }
        }
    }
}

@Composable
private fun PressureArcIndicator(axisColor: Color, trend: TrendSummary?) {
    val displayTier = baroTrendTier(trend)
    val targetT = baroArcTForTier(displayTier)
    val markerT by animateFloatAsState(
        targetValue = targetT,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "baroArcT",
    )

    val density = LocalDensity.current
    val weatherIcon = baroTrendIcon(displayTier)
    val decorDesc = stringResource(R.string.home_arc_weather_decor)

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val iconCenter = remember(markerT, wPx, hPx) {
            PressureArcBezier.gapCenterScreen(markerT, wPx, hPx)
        }

        Canvas(Modifier.fillMaxSize()) {
            val scale = size.width / PressureArcBezier.LIMB_W
            val ty = size.height * 0.35f

            fun toScreen(o: Offset) = Offset(o.x * scale, o.y * scale + ty)

            val tt = markerT
            val ahead = 0.15f
            val behind = 0.1125f
            val gapStart = max(0f, tt - behind)
            val gapEnd = min(1f, tt + ahead)
            val segs = listOf(0f to gapStart, gapEnd to 1f).filter { it.second > it.first }

            segs.forEach { (a, b) ->
                val path = Path()
                val steps = 32
                for (i in 0..steps) {
                    val t = a + (b - a) * (i / steps.toFloat())
                    val p = toScreen(PressureArcBezier.point(t))
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(
                    path = path,
                    color = axisColor.copy(alpha = 0.7f),
                    style = Stroke(width = 2f * density.density, cap = StrokeCap.Round),
                )
            }

            // Trend chevron sits on the gap edge: rising → right end (+t along curve), falling → left end (−t).
            val deltaHpa = trend?.deltaHpa ?: 0.0
            val rising = deltaHpa >= 0.0
            val arrowEdgeT = if (rising) gapEnd else gapStart
            val ap = toScreen(PressureArcBezier.point(arrowEdgeT))
            val tang = PressureArcBezier.tangent(arrowEdgeT)
            val len = hypot(tang.x.toDouble(), tang.y.toDouble()).toFloat().coerceAtLeast(1e-3f)
            val dirX = (if (rising) tang.x else -tang.x) / len
            val dirY = (if (rising) tang.y else -tang.y) / len
            val ang = atan2(dirY.toDouble(), dirX.toDouble()).toFloat()

            rotateRad(ang, ap) {
                val s = density.density
                // Tip at origin, opening backward along −X so the tick reads as “along” the arc toward the trend.
                val ah = Path().apply {
                    moveTo(5f * s, -4f * s)
                    lineTo(0f, 0f)
                    lineTo(5f * s, 4f * s)
                }
                drawPath(
                    ah,
                    color = axisColor,
                    style = Stroke(
                        width = 1.8f * s,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }

        Icon(
            imageVector = weatherIcon,
            contentDescription = decorDesc,
            tint = axisColor.copy(alpha = 0.85f),
            modifier = Modifier
                .size(22.dp)
                .offset {
                    val half = 11.dp.roundToPx()
                    IntOffset(
                        (iconCenter.x - half).roundToInt(),
                        (iconCenter.y - half).roundToInt(),
                    )
                },
        )
    }
}

@Composable
private fun MslAglRow(
    calibration: CalibrationState,
    glass: Boolean,
    axisColor: Color,
    lineColor: Color,
    onMsl: () -> Unit,
    onAgl: () -> Unit,
) {
    val mslSel = calibration is CalibrationState.SeaLevel
    val aglSel = calibration is CalibrationState.ObjectBase
    val mslSourceKind = (calibration as? CalibrationState.SeaLevel)?.sourceKind
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val mslButtonModifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(1.dp, lineColor, CircleShape)
            .clickable(onClick = onMsl)
            .then(
                if (glass) {
                    Modifier.background(
                        if (mslSel) axisColor.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.08f),
                        CircleShape,
                    )
                } else {
                    Modifier.background(
                        if (mslSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape,
                    )
                },
            )
        Box {
            Box(mslButtonModifier, contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.home_msl),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (mslSel) axisColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (mslSel && mslSourceKind != null) {
                MslSourceBadge(
                    sourceKind = mslSourceKind,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-4).dp, y = 4.dp),
                )
            }
        }

        val aglButtonModifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(1.dp, lineColor, CircleShape)
            .clickable(onClick = onAgl)
            .then(
                if (glass) {
                    Modifier.background(
                        if (aglSel) axisColor.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.08f),
                        CircleShape,
                    )
                } else {
                    Modifier.background(
                        if (aglSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape,
                    )
                },
            )
        Box(aglButtonModifier, contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.home_agl),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (aglSel) axisColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MslSourceBadge(
    sourceKind: MslSourceKind,
    modifier: Modifier = Modifier,
) {
    val style = when (sourceKind) {
        MslSourceKind.OPEN_METEO -> {
            BadgeStyle(
                backgroundColor = Color(0xFF06B6D4).copy(alpha = 0.18f),
                borderColor = Color(0xFF06B6D4),
                icon = Icons.Outlined.Language,
                iconTint = Color(0xFF0284C7),
                contentDescription = stringResource(R.string.home_msl_source_open_meteo_badge),
            )
        }
        MslSourceKind.METAR -> {
            BadgeStyle(
                backgroundColor = Color(0xFFEAB308),
                borderColor = Color(0xFFF59E0B),
                icon = Icons.Outlined.Flight,
                iconTint = Color(0xFF7C2D12),
                contentDescription = stringResource(R.string.home_msl_source_metar_badge),
            )
        }
        MslSourceKind.MANUAL -> {
            BadgeStyle(
                backgroundColor = Color(0xFFEF4444),
                borderColor = Color(0xFFDC2626),
                icon = Icons.Outlined.PanTool,
                iconTint = Color.White,
                contentDescription = stringResource(R.string.home_msl_source_manual_badge),
            )
        }
    }
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .border(2.dp, style.borderColor, CircleShape)
            .background(style.backgroundColor, CircleShape)
            .semantics { this.contentDescription = style.contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.iconTint,
            modifier = Modifier.size(10.dp),
        )
    }
}

private data class BadgeStyle(
    val backgroundColor: Color,
    val borderColor: Color,
    val icon: ImageVector,
    val iconTint: Color,
    val contentDescription: String,
)

@Composable
private fun AltimeterSensitivityDialog(
    currentMode: AltimeterSensitivityMode,
    onDismiss: () -> Unit,
    onSelect: (AltimeterSensitivityMode) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_sensitivity_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    AltimeterSensitivityMode.ECO to stringResource(R.string.home_sensitivity_eco),
                    AltimeterSensitivityMode.ACTIVE to stringResource(R.string.home_sensitivity_active),
                    AltimeterSensitivityMode.RA to stringResource(R.string.home_sensitivity_ra),
                ).forEach { (mode, label) ->
                    TextButton(
                        onClick = {
                            onSelect(mode)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (mode == currentMode) "• $label" else label,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.calib_close))
            }
        },
    )
}

@Composable
private fun TrendAndIntervalRow(
    displayMode: HomeChartMode,
    trend: TrendSummary?,
    buckets: List<ChartBucket>,
    intervalMinutes: Int,
    intervalLabel: String,
    pressureUnit: PressureUnit,
    glass: Boolean,
    axisColor: Color,
    lineColor: Color,
    onInc: () -> Unit,
    onDec: () -> Unit,
    onRefresh: () -> Unit,
) {
    val up: Boolean
    val chipText: String
    when (displayMode) {
        HomeChartMode.BARO -> {
            val dHpa = trend?.deltaHpa ?: 0.0
            up = dHpa >= 0
            val dDisplay = trend?.let {
                UnitConverter.pressureHpaToDisplay(it.endPressureHpa, pressureUnit) -
                    UnitConverter.pressureHpaToDisplay(it.startPressureHpa, pressureUnit)
            } ?: 0.0
            val sign = when {
                dDisplay > 1e-6 -> "+"
                dDisplay < -1e-6 -> "−"
                else -> ""
            }
            chipText = stringResource(
                R.string.home_trend_hpa_window,
                sign,
                abs(dDisplay),
                pressureUnitLabel(pressureUnit),
                intervalLabel,
            )
        }
        HomeChartMode.ALT -> {
            val alts = buckets.map { it.avgAltitudeMeters }
            val deltaM = if (alts.size >= 2) alts.last() - alts.first() else 0.0
            up = deltaM >= 0
            val sign = when {
                deltaM > 1e-6 -> "+"
                deltaM < -1e-6 -> "−"
                else -> ""
            }
            chipText = stringResource(
                R.string.home_trend_m_window,
                sign,
                abs(deltaM),
                intervalLabel,
            )
        }
    }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, lineColor, RoundedCornerShape(50))
                .then(
                    if (glass) Modifier.background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                    else Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50)),
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (up) Icons.Outlined.NorthEast else Icons.Outlined.SouthEast,
                contentDescription = null,
                tint = axisColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                chipText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = axisColor,
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IntervalIconButton(
                    lineColor,
                    glass,
                    onDec,
                    Icons.Filled.Remove,
                    stringResource(R.string.home_content_desc_dec_interval),
                )
                IntervalIconButton(
                    lineColor,
                    glass,
                    onInc,
                    Icons.Filled.Add,
                    stringResource(R.string.home_content_desc_inc_interval),
                )
                IntervalIconButton(
                    lineColor,
                    glass,
                    onRefresh,
                    Icons.Outlined.Refresh,
                    stringResource(R.string.home_content_desc_refresh_chart),
                )
            }
            Text(
                text = intervalLabel,
                fontSize = 12.sp,
                color = axisColor.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 4.dp, end = 6.dp),
            )
        }
    }
}

@Composable
private fun IntervalIconButton(
    lineColor: Color,
    glass: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, lineColor, RoundedCornerShape(12.dp))
            .then(
                if (glass) Modifier.background(Color.White.copy(alpha = 0.12f))
                else Modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun WireframeChartCard(
    buckets: List<ChartBucket>,
    displayMode: HomeChartMode,
    intervalHours: Int,
    intervalMinutes: Int,
    chartEndMillis: Long,
    pressureUnit: PressureUnit,
    altitudeUnit: AltitudeUnit,
    glass: Boolean,
    lineColor: Color,
    axisColor: Color,
    isLoading: Boolean,
    errorMessage: String?,
    onLinearZoomDrag: (Float) -> Unit,
) {
    val cardShape = RoundedCornerShape(28.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, lineColor, cardShape)
            .then(
                if (glass) Modifier.background(Color.White.copy(alpha = 0.15f), cardShape)
                else Modifier.background(MaterialTheme.colorScheme.surface, cardShape),
            )
            .padding(12.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(300f / 140f),
        ) {
            if (errorMessage != null) {
                Text(
                    stringResource(R.string.home_chart_error),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center),
                    textAlign = TextAlign.Center,
                )
            } else if (isLoading) {
                Text(
                    stringResource(R.string.home_chart_loading),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else if (buckets.size < 2) {
                Text(
                    stringResource(R.string.home_chart_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                WireframeChartCanvas(
                    buckets = buckets,
                    displayMode = displayMode,
                    intervalHours = intervalHours,
                    intervalMinutes = intervalMinutes,
                    chartEndMillis = chartEndMillis,
                    pressureUnit = pressureUnit,
                    altitudeUnit = altitudeUnit,
                    lineColor = lineColor,
                    axisColor = axisColor,
                    onLinearZoomDrag = onLinearZoomDrag,
                )
            }
        }
    }
}

/**
 * If [values] span is dominated by short tails vs the central band (p6–p94), return Y bounds
 * from that band so repeated ~2–3 m motion is not visually crushed on the altimeter chart.
 */
private fun robustAltitudeChartYRange(values: List<Double>, pad: Double): Pair<Double, Double>? {
    if (values.size < 12) return null
    val sorted = values.sorted()
    val gMin = sorted.first()
    val gMax = sorted.last()
    val span = gMax - gMin
    if (span < 0.35) return null
    val n = sorted.size
    val iLo = ((n - 1) * 0.06).toInt().coerceIn(0, n - 1)
    val iHi = ((n - 1) * 0.94).toInt().coerceIn(0, n - 1)
    val pLo = sorted[iLo]
    val pHi = sorted[iHi]
    val robustSpan = (pHi - pLo).coerceAtLeast(1e-6)
    if (span < 2.0 * robustSpan) return null
    return Pair(pLo - pad, pHi + pad)
}

@Composable
private fun WireframeChartCanvas(
    buckets: List<ChartBucket>,
    displayMode: HomeChartMode,
    intervalHours: Int,
    intervalMinutes: Int,
    chartEndMillis: Long,
    pressureUnit: PressureUnit,
    altitudeUnit: AltitudeUnit,
    lineColor: Color,
    axisColor: Color,
    onLinearZoomDrag: (Float) -> Unit,
) {
    val values = remember(buckets, displayMode, pressureUnit, altitudeUnit) {
        when (displayMode) {
            HomeChartMode.BARO -> buckets.map { UnitConverter.pressureHpaToDisplay(it.avgPressureHpa, pressureUnit) }
            HomeChartMode.ALT -> buckets.map { UnitConverter.altitudeMetersToDisplay(it.avgAltitudeMeters, altitudeUnit) }
        }
    }
    val rawMin = values.minOrNull()!!
    val rawMax = values.maxOrNull()!!
    val pad = 0.5
    val robustAlt = if (displayMode == HomeChartMode.ALT) {
        robustAltitudeChartYRange(values, pad)
    } else {
        null
    }
    var yMin: Double
    var yMax: Double
    if (robustAlt != null) {
        yMin = floor(robustAlt.first * 2) / 2
        yMax = ceil(robustAlt.second * 2) / 2
    } else {
        yMin = floor((rawMin - pad) * 2) / 2
        yMax = ceil((rawMax + pad) * 2) / 2
    }
    if (yMax == yMin) yMax = yMin + 1
    val clipLineToPlot = robustAlt != null
    val yTicks = 5
    val yStep = (yMax - yMin) / (yTicks - 1)
    val yTickVals = List(yTicks) { i -> yMin + i * yStep }

    val timeFmt = remember(intervalHours) {
        when {
            intervalHours <= 24 -> SimpleDateFormat("HH:mm", Locale.getDefault())
            intervalHours <= 168 -> SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
            else -> SimpleDateFormat("dd MMM", Locale.getDefault())
        }
    }
    val xTickLabels = remember(intervalMinutes, chartEndMillis) {
        val start = chartEndMillis - intervalMinutes * 60_000L
        val tickCount = when {
            intervalMinutes >= 14 * 24 * 60 -> 4
            intervalMinutes >= 3 * 24 * 60 -> 5
            else -> 6
        }
        List(tickCount) { i ->
            val denom = (tickCount - 1).coerceAtLeast(1)
            val t = start + (i / denom.toDouble() * intervalMinutes * 60_000L).toLong()
            timeFmt.format(Date(t))
        }
    }

    val density = LocalDensity.current
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { _, dragAmount ->
                        onLinearZoomDrag(dragAmount.x)
                    },
                    onDragEnd = {},
                    onDragCancel = {},
                )
            },
    ) {
        val d = density.density
        val vbW = size.width
        val vbH = size.height
        val mLeft = 44f * d
        val mRight = 10f * d
        val mTop = 10f * d
        val xLabelReserve = 28f * d
        val plotBottom = vbH - xLabelReserve
        val plotW = vbW - mLeft - mRight
        val plotH = (plotBottom - mTop).coerceAtLeast(1f)

        fun xPx(i: Int, lastIdx: Int): Float =
            mLeft + (if (lastIdx == 0) 0f else i.toFloat() / lastIdx) * plotW

        fun yPx(v: Double): Float =
            mTop + plotH - ((v - yMin) / (yMax - yMin)).toFloat() * plotH

        for (i in xTickLabels.indices) {
            val denom = (xTickLabels.lastIndex).coerceAtLeast(1)
            val xv = mLeft + (i / denom.toFloat()) * plotW
            drawLine(lineColor, Offset(xv, mTop), Offset(xv, plotBottom), strokeWidth = 0.5f * d)
        }
        yTickVals.forEach { v ->
            val yy = yPx(v)
            drawLine(lineColor, Offset(mLeft, yy), Offset(vbW - mRight, yy), strokeWidth = 0.5f * d)
        }
        drawLine(axisColor, Offset(mLeft, mTop), Offset(mLeft, plotBottom), strokeWidth = 1f * d)
        drawLine(axisColor, Offset(mLeft, plotBottom), Offset(vbW - mRight, plotBottom), strokeWidth = 1f * d)

        val yTextSize = 11f * d
        val paint = AndroidPaint().apply {
            isAntiAlias = true
            textSize = yTextSize
            color = colorArgb(axisColor)
            textAlign = AndroidPaint.Align.RIGHT
        }
        yTickVals.forEach { v ->
            val yy = yPx(v)
            drawContext.canvas.nativeCanvas.drawText(
                "%.1f".format(v),
                mLeft - 6f * d,
                yy + 3.5f * d,
                paint,
            )
        }
        val xTextSize = 11f * d
        paint.textSize = xTextSize
        paint.textAlign = AndroidPaint.Align.CENTER
        paint.color = colorArgb(axisColor.copy(alpha = 0.92f))
        val xLabelBaseline = plotBottom + xTextSize + 5f * d
        xTickLabels.forEachIndexed { i, lab ->
            val xv = xPx(i, xTickLabels.lastIndex)
            drawContext.canvas.nativeCanvas.drawText(
                lab,
                xv,
                xLabelBaseline,
                paint,
            )
        }

        val path = Path()
        val li = values.lastIndex.coerceAtLeast(1)
        values.forEachIndexed { i, v ->
            val x = xPx(i, li)
            val y = yPx(v)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val stroke = Stroke(width = 1.5f * d, cap = StrokeCap.Round)
        if (clipLineToPlot) {
            clipRect(mLeft, mTop, vbW - mRight, plotBottom) {
                drawPath(path, axisColor, style = stroke)
            }
        } else {
            drawPath(path, axisColor, style = stroke)
        }
    }
}

private fun colorArgb(c: Color): Int {
    val a = (c.alpha * 255).toInt() and 0xff
    val r = (c.red * 255).toInt() and 0xff
    val g = (c.green * 255).toInt() and 0xff
    val b = (c.blue * 255).toInt() and 0xff
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun WireframeModeSegmented(
    displayMode: HomeChartMode,
    sensitivityMode: AltimeterSensitivityMode,
    onSelectMode: (HomeChartMode) -> Unit,
    onToggleMode: () -> Unit,
    onOpenSensitivityDialog: () -> Unit,
    glass: Boolean,
    axisColor: Color,
    lineColor: Color,
) {
    val shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .fillMaxWidth(0.65f)
                .border(1.dp, lineColor, shape)
                .clip(shape),
        ) {
            val items = listOf(
                Pair(HomeChartMode.BARO, stringResource(R.string.home_mode_baro)),
                Pair(HomeChartMode.ALT, stringResource(R.string.home_mode_alt)),
            )
            items.forEachIndexed { idx, (mode, label) ->
                val sel = displayMode == mode
                val isAltButton = mode == HomeChartMode.ALT
                if (idx > 0) {
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .align(Alignment.CenterVertically)
                            .background(lineColor),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .combinedClickable(
                            onClick = {
                                if (isAltButton) onToggleMode() else onSelectMode(mode)
                            },
                            onDoubleClick = {
                                if (isAltButton) onOpenSensitivityDialog()
                            },
                        )
                        .background(
                            if (sel) {
                                if (glass) axisColor.copy(alpha = 0.08f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isAltButton) {
                        val modeColor = when (sensitivityMode) {
                            AltimeterSensitivityMode.ECO -> MaterialTheme.colorScheme.tertiary
                            AltimeterSensitivityMode.ACTIVE -> MaterialTheme.colorScheme.primary
                            AltimeterSensitivityMode.RA -> MaterialTheme.colorScheme.error
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (sel) axisColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Icon(
                                imageVector = Icons.Outlined.BatteryFull,
                                contentDescription = stringResource(R.string.home_sensitivity_open),
                                tint = modeColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        Text(
                            label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sel) axisColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private object PreviewBarometerRepository : BarometerRepository {
    override fun observeLivePressure() = flowOf(
        FilteredPressureSample(
            System.currentTimeMillis(),
            1024.25,
            shockContaminated = false,
            baroWeatherPressureHpa = 1024.1,
        ),
    )
    override fun observeLiveAltitude() = flowOf(
        AltitudeSample(System.currentTimeMillis(), 24.5, verticalSpeedMps = 0.1),
    )
    override fun observeAltitudeForRopeDisplay() = observeLiveAltitude()
    override fun observeProcessingProfile() = flowOf(com.barra.core.model.ProcessingProfile.ECO)
    override fun observeTrend(windowHours: Int) = flowOf(
        TrendSummary(
            windowHours = windowHours,
            startPressureHpa = 1024.0,
            endPressureHpa = 1024.45,
            deltaHpa = 0.45,
            computedAtMillis = System.currentTimeMillis(),
        ),
    )
    override fun observeCalibration() = flowOf(
        CalibrationState.SeaLevel(referencePressureHpa = 1013.25, calibratedAtMillis = 0L),
    )
    override suspend fun setSeaLevelCalibration(referencePressureHpa: Double?) {}
    override suspend fun setObjectBaseCalibration() {}
    override suspend fun applyMslCalibration(
        referencePressureHpa: Double,
        sourceKind: MslSourceKind,
        sourceDetail: String?,
    ) {
    }
    override suspend fun fetchSuggestedMslOpenMeteo(latitude: Double, longitude: Double) =
        Result.success(1013.25)
    override suspend fun fetchSuggestedMslMetar(icao: String) = Result.success(1012.0)
    override fun peekLastFilteredPressureHpa(): Double? = 1024.25
    override suspend fun resetAglCalibration() {}
    override suspend fun startAglDemMetNoAlignment(
        latitude: Double,
        longitude: Double,
        maxHpaPerHour: Double,
        gpsQualitySummary: String?,
    ): Result<Unit> = Result.success(Unit)
    override fun cancelAglDemAlignment() {}
    override fun notifyRaCalibrationApplied(newHcalibMeters: Double) {}
}

private object PreviewChartAggregatesRepository : ChartAggregatesRepository {
    override suspend fun refreshAggregates(analysisWindowHours: Int, nowMillis: Long) {}
    override suspend fun refreshAggregatesMinutes(analysisWindowMinutes: Int, nowMillis: Long) {}
    override fun observeBucketsFrom(fromMillisInclusive: Long) = flowOf(
        listOf(
            ChartBucket(0L, 1L, 1022.0, 1021.0, 1023.0, 20.0, 0.0),
            ChartBucket(1L, 2L, 1023.2, 1022.5, 1023.5, 22.0, 0.0),
            ChartBucket(2L, 3L, 1024.0, 1023.0, 1024.5, 24.0, 0.0),
            ChartBucket(3L, 4L, 1024.25, 1024.0, 1024.6, 24.5, 0.0),
        ),
    )
}

private object PreviewSettingsRepository : SettingsRepository {
    override val settings = flowOf(
        AppSettings.Default.copy(glassEffectEnabled = true, analysisWindowHours = 6),
    )
    override suspend fun setThemeMode(mode: ThemeMode) {}
    override suspend fun setDynamicColorsEnabled(enabled: Boolean) {}
    override suspend fun setGlassEffectEnabled(enabled: Boolean) {}
    override suspend fun setAppLocale(locale: AppLocaleOption) {}
    override suspend fun setPressureUnit(unit: PressureUnit) {}
    override suspend fun setAltitudeUnit(unit: AltitudeUnit) {}
    override suspend fun setAnalysisWindowHours(hours: Int) {}
    override suspend fun setPowerMode(mode: com.barra.core.model.PowerMode) {}
    override suspend fun setAltMediumReminderMinutes(value: Int) {}
    override suspend fun setRopeActiveReminderMinutes(value: Int) {}
    override suspend fun setPowerModeConfirmationTimeoutMinutes(value: Int) {}
    override suspend fun setRopeShortSessionMinutes(value: Int) {}
    override suspend fun setRopeQuickDurationsMinutes(values: List<Int>) {}
    override suspend fun setTargetSoundMode(mode: com.barra.core.model.TargetSoundMode) {}
    override suspend fun setTargetDistanceThresholdsMeters(values: List<Int>) {}
    override suspend fun setTargetVoiceUnit(unit: com.barra.core.model.TargetVoiceUnit) {}
    override suspend fun setTargetVoiceFloorStep(step: Int) {}
    override suspend fun setTargetArrivalThresholdM(value: Float) {}
    override suspend fun setMedianWindowSize(size: Int) {}
    override suspend fun setIirAlpha(alpha: Double) {}
    override suspend fun setShockThresholdMps2(threshold: Double) {}
    override suspend fun setJerkThresholdMps3(threshold: Double) {}
    override suspend fun setJerkHoldMillis(value: Int) {}
    override suspend fun setBaroSlowIirAlpha(alpha: Double) {}
    override suspend fun setBaroInputMaxSlopeHpaPerSec(value: Double) {}
    override suspend fun setBaroStationaryAccelToleranceMps2(value: Double) {}
    override suspend fun setBaroFreezeWhenMoving(enabled: Boolean) {}
    override suspend fun setBaroMovingSlopeFactor(value: Double) {}
    override suspend fun setBaroAltitudeDisplaySmoothingAlpha(alpha: Double) {}
    override suspend fun setAltAltitudeDisplaySmoothingAlpha(alpha: Double) {}
    override suspend fun setRopeStationaryVsThresholdMps(value: Double) {}
    override suspend fun setRopeStationaryClampM(value: Double) {}
    override suspend fun setRopeFloorDebounceMs(value: Int) {}
    override suspend fun setRopeAlarmDebounceMs(value: Int) {}
    override suspend fun setRopePostCalibrateLockMs(value: Int) {}
    override suspend fun setRopeShockFreezeMs(value: Int) {}
    override suspend fun setRopeSpikeVsThresholdMps(value: Double) {}
    override suspend fun setRopeKalmanMeasurementSigmaM(value: Double) {}
    override suspend fun setRopeKalmanProcessAccelSigmaMps2(value: Double) {}
    override suspend fun setRaStrictRealtimeEnabled(enabled: Boolean) {}
    override suspend fun setRaGradientClampMaxVsMps(value: Double) {}
    override suspend fun setRaPostKalmanShockMaxStepM(value: Double) {}
    override suspend fun setRaShockStreakCap(value: Int) {}
    override suspend fun setRaShockStaleResetMs(value: Int) {}
    override suspend fun setRaZuptLinzVarMax(value: Double) {}
    override suspend fun setRaZuptHoldMs(value: Int) {}
    override suspend fun setRaZuptMeasurementRV(value: Double) {}
    override suspend fun setRaJerkRVarAlpha(value: Double) {}
    override suspend fun setRaShockRMaxMultiplier(value: Double) {}
    override suspend fun setRaShockRModerateMultiplier(value: Double) {}
    override suspend fun setRaBurstRMaxMultiplier(value: Double) {}
    override suspend fun setRaBurstRTaperMultiplier(value: Double) {}
    override suspend fun setRaPressureSpikeJumpM(value: Double) {}
    override suspend fun setRaPressureSpikeIgnoreMs(value: Int) {}
    override suspend fun setBackgroundTrackingEnabled(enabled: Boolean) {}
    override suspend fun setBackgroundEcoSamplePeriodMs(value: Int) {}
    override suspend fun setRopeOperatorUiEnabled(enabled: Boolean) {}
    override suspend fun setLiveChartEnabled(enabled: Boolean) {}
    override suspend fun setLiveChartWindowRaSec(seconds: Int) {}
    override suspend fun setLiveChartWindowAltSec(seconds: Int) {}
    override suspend fun setRaRawDataWriteDecimation(value: Int) {}
    override suspend fun setMaintenanceEnabled(enabled: Boolean) {}
    override suspend fun setRawRetentionDays(days: Int) {}
    override suspend fun setAggregatedRetentionDays(days: Int) {}
    override suspend fun setDiagLogRetentionDays(days: Int) {}
    override suspend fun setVacuumEveryDays(days: Int) {}
    override suspend fun setLastVacuumMillis(value: Long) {}
    override suspend fun setLastMaintenanceRunMillis(value: Long) {}
    override suspend fun setRaTapeStyle(style: com.barra.core.model.RaTapeStyle) {}
    override suspend fun setRaDevRaFilterHudEnabled(enabled: Boolean) {}
    override suspend fun applyPowerModeFilterPreset(mode: com.barra.core.model.PowerMode) {}
    override suspend fun applyRaTestPreset(preset: com.barra.core.model.RaTestPreset) {}
    override suspend fun saveAdvancedFiltersSnapshot() {}
    override suspend fun restoreAdvancedFiltersSnapshot() {}
    override suspend fun resetAdvancedFiltersToDefault() {}
}

private object PreviewPowerModeController : PowerModeController {
    override val state = kotlinx.coroutines.flow.MutableStateFlow(
        com.barra.core.model.PowerModeState(
            currentMode = PowerMode.ECO,
            enteredAtMillis = System.currentTimeMillis(),
        ),
    )
    override val effectivePollingMode = flowOf(com.barra.core.model.PollingMode.ECO)
    override suspend fun activateAltMedium(sourceScreen: PowerModeSourceScreen) {}
    override suspend fun startRopeActive(
        durationMillis: Long,
        sourceScreen: PowerModeSourceScreen,
        sourceAction: PowerModeSourceAction,
    ) {}
    override suspend fun confirmContinuation() {}
    override suspend fun returnToEco(
        sourceScreen: PowerModeSourceScreen,
        sourceAction: PowerModeSourceAction,
    ) {}
}

@Preview(showBackground = true, backgroundColor = 0xFF171717)
@Composable
private fun HomeScreenPreview() {
    MaterialTheme(colorScheme = lightColorScheme()) {
        HomeScreen(
            barometerRepository = PreviewBarometerRepository,
            settingsRepository = PreviewSettingsRepository,
            powerModeController = PreviewPowerModeController,
            chartAggregatesRepository = PreviewChartAggregatesRepository,
        )
    }
}
