package com.barra.feature.home

import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SouthEast
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.barra.core.model.MslSourceKind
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class HomeDisplayMode { BARO, ALT }

/** Baro cares about synoptic-scale trend; never use a window shorter than 1 h. */
private const val BARO_MIN_TREND_HOURS = 1

private fun analysisHoursForMode(mode: HomeDisplayMode, settingsHours: Int): Int =
    when (mode) {
        HomeDisplayMode.BARO -> max(BARO_MIN_TREND_HOURS, settingsHours)
        HomeDisplayMode.ALT -> settingsHours
    }

private const val METERS_TO_FEET = 3.280839895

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
    chartAggregatesRepository: ChartAggregatesRepository,
    modifier: Modifier = Modifier,
) {
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)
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
    var displayMode by remember { mutableStateOf(HomeDisplayMode.BARO) }
    val scope = rememberCoroutineScope()

    var homeTrendSnapshot by remember { mutableStateOf<TrendSummary?>(null) }
    var homeTrendDebouncePrimed by remember { mutableStateOf(false) }

    var mslDialogOpen by remember { mutableStateOf(false) }
    var aglDialogOpen by remember { mutableStateOf(false) }

    val analysisHours = analysisHoursForMode(displayMode, settings.analysisWindowHours)

    LaunchedEffect(barometerRepository) {
        barometerRepository.observeLivePressure().collect { filtered = it }
    }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeLiveAltitude().collect { altitude = it }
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
    LaunchedEffect(analysisHours) {
        while (isActive) {
            val now = System.currentTimeMillis()
            chartAggregatesRepository.refreshAggregates(analysisHours, now)
            chartAnchor = now
            delay(45_000L)
        }
    }

    val chartFromMillis = chartAnchor - analysisDurationMillis(analysisHours)
    val chartBucketsFlow = remember(chartFromMillis) {
        chartAggregatesRepository.observeBucketsFrom(chartFromMillis)
    }
    val chartBuckets by chartBucketsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    fun refreshChartNow() {
        scope.launch {
            val now = System.currentTimeMillis()
            chartAggregatesRepository.refreshAggregates(analysisHours, now)
            chartAnchor = now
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

        when (displayMode) {
            HomeDisplayMode.BARO -> BaroHero(
                filtered = filtered,
                displayPressureHpa = filtered?.baroWeatherPressureHpa,
                pressureUnit = settings.pressureUnit,
                axisColor = axisColor,
            )
            HomeDisplayMode.ALT -> AltHero(
                altitudeMeters = altSmoothedAltM ?: altitude?.altitudeMeters,
                calibration = calibration,
                altitudeUnit = settings.altitudeUnit,
                axisColor = axisColor,
            )
        }

        if (displayMode == HomeDisplayMode.BARO) {
            PressureArcIndicator(axisColor = axisColor, trend = trendForUi)
        } else {
            Spacer(Modifier.height(44.dp))
        }

        Spacer(Modifier.height(20.dp))

        when (displayMode) {
            HomeDisplayMode.BARO -> {
                Text(
                    text = when {
                        calibration is CalibrationState.Uncalibrated ->
                            stringResource(R.string.home_uncalibrated_alt)
                        altitude == null -> stringResource(R.string.home_waiting)
                        else -> {
                            val m = baroSmoothedAltM ?: altitude!!.altitudeMeters
                            wholeAltitudeSubtitle(m, settings.altitudeUnit)
                        }
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = axisColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            HomeDisplayMode.ALT -> MslAglRow(
                calibration = calibration,
                glass = glass,
                axisColor = axisColor,
                lineColor = lineColor,
                onMsl = { mslDialogOpen = true },
                onAgl = { aglDialogOpen = true },
            )
        }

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

        Spacer(Modifier.height(24.dp))

        TrendAndIntervalRow(
            displayMode = displayMode,
            trend = trendForUi,
            buckets = chartBuckets,
            intervalHours = analysisHours,
            pressureUnit = settings.pressureUnit,
            glass = glass,
            axisColor = axisColor,
            lineColor = lineColor,
            onInc = {
                scope.launch {
                    settingsRepository.setAnalysisWindowHours(AnalysisWindowHours.next(settings.analysisWindowHours))
                }
            },
            onDec = {
                scope.launch {
                    settingsRepository.setAnalysisWindowHours(AnalysisWindowHours.prev(settings.analysisWindowHours))
                }
            },
            onRefresh = { refreshChartNow() },
        )

        Spacer(Modifier.height(12.dp))

        WireframeChartCard(
            buckets = chartBuckets,
            displayMode = displayMode,
            intervalHours = analysisHours,
            chartEndMillis = chartAnchor,
            pressureUnit = settings.pressureUnit,
            altitudeUnit = settings.altitudeUnit,
            glass = glass,
            lineColor = lineColor,
            axisColor = axisColor,
        )

        Spacer(Modifier.height(12.dp))

        WireframeModeSegmented(
            displayMode = displayMode,
            onSelectMode = { displayMode = it },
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
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "%.1f".format(display),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = axisColor,
                    )
                    Text(
                        text = " ${pressureUnitLabel(pressureUnit)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = axisColor,
                        modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
                    )
                }
                if (filtered.shockContaminated) {
                    Text(
                        stringResource(R.string.home_shock_warning),
                        color = Color(0xFFF87171),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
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
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = whole.toString(),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = axisColor,
                    )
                    Text(
                        text = " $unitLabel",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = axisColor,
                        modifier = Modifier.padding(bottom = 5.dp, start = 2.dp),
                    )
                }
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

/** After local motion stops changing the computed trend for this long, commit arc + icon. */
private const val BARO_ARC_TREND_DEBOUNCE_MS = 1_800L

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
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            Triple(stringResource(R.string.home_msl), mslSel, onMsl),
            Triple(stringResource(R.string.home_agl), aglSel, onAgl),
        ).forEach { (label, sel, onClick) ->
            val mod = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(1.dp, lineColor, CircleShape)
                .clickable(onClick = onClick)
                .then(
                    if (glass) {
                        Modifier.background(
                            if (sel) axisColor.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.08f),
                            CircleShape,
                        )
                    } else {
                        Modifier.background(
                            if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            CircleShape,
                        )
                    },
                )
            Box(mod, contentAlignment = Alignment.Center) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (sel) {
                        axisColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun TrendAndIntervalRow(
    displayMode: HomeDisplayMode,
    trend: TrendSummary?,
    buckets: List<ChartBucket>,
    intervalHours: Int,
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
        HomeDisplayMode.BARO -> {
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
                R.string.home_trend_hpa_hours,
                sign,
                abs(dDisplay),
                pressureUnitLabel(pressureUnit),
                intervalHours,
            )
        }
        HomeDisplayMode.ALT -> {
            val alts = buckets.map { it.avgAltitudeMeters }
            val deltaM = if (alts.size >= 2) alts.last() - alts.first() else 0.0
            up = deltaM >= 0
            val sign = when {
                deltaM > 1e-6 -> "+"
                deltaM < -1e-6 -> "−"
                else -> ""
            }
            chipText = stringResource(
                R.string.home_trend_m_hours,
                sign,
                abs(deltaM),
                intervalHours,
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

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IntervalIconButton(lineColor, glass, onInc, Icons.Filled.Add, stringResource(R.string.home_content_desc_inc_interval))
            IntervalIconButton(lineColor, glass, onDec, Icons.Filled.Remove, stringResource(R.string.home_content_desc_dec_interval))
            IntervalIconButton(lineColor, glass, onRefresh, Icons.Outlined.Refresh, stringResource(R.string.home_content_desc_refresh_chart))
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
            .size(40.dp)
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
    displayMode: HomeDisplayMode,
    intervalHours: Int,
    chartEndMillis: Long,
    pressureUnit: PressureUnit,
    altitudeUnit: AltitudeUnit,
    glass: Boolean,
    lineColor: Color,
    axisColor: Color,
) {
    val cardShape = RoundedCornerShape(24.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, lineColor, cardShape)
            .then(
                if (glass) Modifier.background(Color.White.copy(alpha = 0.15f), cardShape)
                else Modifier.background(MaterialTheme.colorScheme.surfaceVariant, cardShape),
            )
            .padding(12.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(300f / 140f),
        ) {
            if (buckets.size < 2) {
                Text(
                    stringResource(R.string.home_chart_collecting),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                WireframeChartCanvas(
                    buckets = buckets,
                    displayMode = displayMode,
                    intervalHours = intervalHours,
                    chartEndMillis = chartEndMillis,
                    pressureUnit = pressureUnit,
                    altitudeUnit = altitudeUnit,
                    lineColor = lineColor,
                    axisColor = axisColor,
                )
            }
        }
    }
}

@Composable
private fun WireframeChartCanvas(
    buckets: List<ChartBucket>,
    displayMode: HomeDisplayMode,
    intervalHours: Int,
    chartEndMillis: Long,
    pressureUnit: PressureUnit,
    altitudeUnit: AltitudeUnit,
    lineColor: Color,
    axisColor: Color,
) {
    val values = remember(buckets, displayMode, pressureUnit, altitudeUnit) {
        when (displayMode) {
            HomeDisplayMode.BARO -> buckets.map { UnitConverter.pressureHpaToDisplay(it.avgPressureHpa, pressureUnit) }
            HomeDisplayMode.ALT -> buckets.map { UnitConverter.altitudeMetersToDisplay(it.avgAltitudeMeters, altitudeUnit) }
        }
    }
    val rawMin = values.minOrNull()!!
    val rawMax = values.maxOrNull()!!
    val pad = 0.5
    var yMin = floor((rawMin - pad) * 2) / 2
    var yMax = ceil((rawMax + pad) * 2) / 2
    if (yMax == yMin) yMax = yMin + 1
    val yTicks = 5
    val yStep = (yMax - yMin) / (yTicks - 1)
    val yTickVals = List(yTicks) { i -> yMin + i * yStep }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val xTickLabels = remember(intervalHours, chartEndMillis) {
        val start = chartEndMillis - intervalHours * 3_600_000L
        List(6) { i ->
            val t = start + (i / 5.0 * intervalHours * 3_600_000L).toLong()
            timeFmt.format(Date(t))
        }
    }

    val density = LocalDensity.current
    Canvas(Modifier.fillMaxSize()) {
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

        for (i in 0..5) {
            val xv = mLeft + (i / 5f) * plotW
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
        drawPath(
            path,
            axisColor,
            style = Stroke(width = 1.5f * d, cap = StrokeCap.Round),
        )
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
private fun WireframeModeSegmented(
    displayMode: HomeDisplayMode,
    onSelectMode: (HomeDisplayMode) -> Unit,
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
                Pair(HomeDisplayMode.BARO, stringResource(R.string.home_mode_baro)),
                Pair(HomeDisplayMode.ALT, stringResource(R.string.home_mode_alt)),
            )
            items.forEachIndexed { idx, (mode, label) ->
                val sel = displayMode == mode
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
                        .clickable { onSelectMode(mode) }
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
                    Text(
                        label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (sel) {
                            axisColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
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
}

private object PreviewChartAggregatesRepository : ChartAggregatesRepository {
    override suspend fun refreshAggregates(analysisWindowHours: Int, nowMillis: Long) {}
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
    override suspend fun setPollingMode(mode: com.barra.core.model.PollingMode) {}
    override suspend fun setMedianWindowSize(size: Int) {}
    override suspend fun setIirAlpha(alpha: Double) {}
    override suspend fun setShockThresholdMps2(threshold: Double) {}
    override suspend fun setBaroSlowIirAlpha(alpha: Double) {}
    override suspend fun setBaroInputMaxSlopeHpaPerSec(value: Double) {}
    override suspend fun setBaroStationaryAccelToleranceMps2(value: Double) {}
    override suspend fun setBaroFreezeWhenMoving(enabled: Boolean) {}
    override suspend fun setBaroMovingSlopeFactor(value: Double) {}
    override suspend fun setBaroAltitudeDisplaySmoothingAlpha(alpha: Double) {}
    override suspend fun setAltAltitudeDisplaySmoothingAlpha(alpha: Double) {}
    override suspend fun setRopeTrackingEnabled(enabled: Boolean) {}
}

@Preview(showBackground = true, backgroundColor = 0xFF171717)
@Composable
private fun HomeScreenPreview() {
    MaterialTheme(colorScheme = lightColorScheme()) {
        HomeScreen(
            barometerRepository = PreviewBarometerRepository,
            settingsRepository = PreviewSettingsRepository,
            chartAggregatesRepository = PreviewChartAggregatesRepository,
        )
    }
}
