package com.barra.feature.rope

import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.BarometerRepository
import com.barra.core.model.DevCenterStore
import com.barra.core.model.effectiveRaTapeStyle
import com.barra.core.model.PowerMode
import com.barra.core.model.PowerModeController
import com.barra.core.model.PowerModeSourceAction
import com.barra.core.model.PowerModeSourceScreen
import com.barra.core.model.RaCoordinateSystem
import com.barra.core.model.RaTargetType
import com.barra.core.model.RopeCalibrationTarget
import com.barra.core.model.RopeBuildingCatalogRepository
import com.barra.core.model.RopeBuildingProfile
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.AppSettings
import com.barra.core.model.RaAltitudeState
import com.barra.core.model.RaTapeStyle
import com.barra.core.model.SettingsRepository
import com.barra.core.model.TargetSoundMode
import com.barra.core.model.TargetVoiceUnit
import com.barra.core.model.ThemeMode
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.CupertinoMaterials
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private data class UiFloor(
    val number: Int,
    val meters: Double,
    val hasPoi: Boolean,
)

private data class RaPalette(
    val screenBg: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val tapeBgTop: Color,
    val tapeBgMid: Color,
    val tapeBgBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val tickColor: Color,
    val isLightTheme: Boolean,
    /** P1–P4: border + captions. Day = deep gray; night/engineering = ivory. */
    val pPillInk: Color,
    /** Centre FLOOR/ALT numbers + labels + classic tape “you are here” chrome. Day = deep gray; else brand amber. */
    val centerReadoutInk: Color,
)

/** Classic day: charcoal for P-pills + centre readout (not brand amber). */
private val RaDayDeepGray = Color(0xFF2A2A30)

@Composable
private fun raPalette(): RaPalette {
    val cs = MaterialTheme.colorScheme
    val isLightTheme = cs.background.luminance() > 0.5f
    val secondaryText = if (isLightTheme) cs.onSurface.copy(alpha = 0.84f) else cs.onSurfaceVariant
    val pPillInk = if (isLightTheme) RaDayDeepGray else RaIvoryBorder
    val centerReadoutInk = if (isLightTheme) RaDayDeepGray else cs.primary
    return RaPalette(
        screenBg = cs.background,
        cardBg = if (isLightTheme) cs.surface.copy(alpha = 0.42f) else cs.surface.copy(alpha = 0.92f),
        cardBorder = cs.outline.copy(alpha = 0.45f),
        tapeBgTop = if (isLightTheme) cs.surfaceVariant.copy(alpha = 0.38f) else cs.surfaceVariant.copy(alpha = 0.65f),
        tapeBgMid = if (isLightTheme) cs.surface.copy(alpha = 0.30f) else cs.surface.copy(alpha = 0.95f),
        tapeBgBottom = if (isLightTheme) cs.surfaceVariant.copy(alpha = 0.38f) else cs.surfaceVariant.copy(alpha = 0.65f),
        textPrimary = cs.onSurface,
        textSecondary = secondaryText,
        tickColor = cs.onSurface.copy(alpha = 0.78f),
        isLightTheme = isLightTheme,
        pPillInk = pPillInk,
        centerReadoutInk = centerReadoutInk,
    )
}

private enum class RaMotionMode(val label: String) {
    Live("live"),
    Settle("settle"),
    Recalibration("recal"),
}

private enum class DensityLock(val label: String) {
    Auto("auto"),
    Compact("compact"),
    Normal("normal"),
    Dense("dense"),
}

private fun buildingZeroReferenceM(profile: RopeBuildingProfile): Double =
    profile.floorHeights["0"]
        ?: profile.groundM
        ?: profile.floorHeights.values.minOrNull()
        ?: 0.0

private fun buildCoordinateM(profile: RopeBuildingProfile, absoluteHeightM: Double): Double =
    absoluteHeightM - buildingZeroReferenceM(profile)

private fun profileBuildHeightForCalibration(
    profile: RopeBuildingProfile,
    selection: P2CalibrationSelection,
    floorsAbsDesc: List<UiFloor>,
): Double? = when (selection.target) {
    RopeCalibrationTarget.GROUND -> profile.groundM?.let { buildCoordinateM(profile, it) } ?: 0.0
    RopeCalibrationTarget.ROOF -> {
        profile.roofM?.let { buildCoordinateM(profile, it) }
            ?: floorsAbsDesc.firstOrNull()?.meters?.let { buildCoordinateM(profile, it) }
    }
    RopeCalibrationTarget.FLOOR -> {
        val floorNum = selection.floorNumber ?: return null
        val explicit = profile.floorHeights[floorNum.toString()]
        if (explicit != null) {
            buildCoordinateM(profile, explicit)
        } else {
            floorsAbsDesc.firstOrNull { it.number == floorNum }?.meters?.let { buildCoordinateM(profile, it) }
        }
    }
}

private enum class BuildingCompletenessState {
    NONE,
    MINIMAL,
    COMPLETE,
}

private enum class RaInvariantIssueType {
    MissingCalibration,
    MissingFloorGeometry,
}

private enum class ArchiveSortMode(val label: String) {
    Updated("date"),
    Frequency("frequency"),
    Name("name"),
    Floors("floors"),
}

private data class P2CalibrationSelection(
    val target: RopeCalibrationTarget,
    val floorNumber: Int? = null,
)

private data class TargetUiState(
    val type: RaTargetType,
    val floorNumber: Int? = null,
    val shortName: String? = null,
    val targetHeightM: Double,
    val distanceM: Double,
    val reached: Boolean,
)

private fun P2CalibrationSelection.shortLabel(): String = when (target) {
    RopeCalibrationTarget.GROUND -> "GND"
    RopeCalibrationTarget.ROOF -> "RF"
    RopeCalibrationTarget.FLOOR -> {
        val floor = floorNumber
        when (floor) {
            null -> "FLR"
            0 -> "F0"
            else -> "F$floor"
        }
    }
}

private fun RopeBuildingProfile.completenessState(): BuildingCompletenessState {
    val hasAnyData = name.isNotBlank() ||
        roofM != null ||
        groundM != null ||
        floorHeights.isNotEmpty() ||
        hasZeroFloor ||
        catalogBuildingId != null
    if (!hasAnyData) return BuildingCompletenessState.NONE

    val hasLowerReference = groundM != null || hasZeroFloor || floorHeights.containsKey("0")
    val explicitFloorCount = floorHeights.keys.count { it.toIntOrNull() != null }
    val hasRoof = roofM != null
    return if (hasLowerReference && explicitFloorCount >= 2 && hasRoof) {
        BuildingCompletenessState.COMPLETE
    } else {
        BuildingCompletenessState.MINIMAL
    }
}

private fun com.barra.core.model.RopeBuildingSummary.completenessState(): BuildingCompletenessState = when {
    markerCount <= 0 && estFloorsCount == null && estHeightM == null -> BuildingCompletenessState.NONE
    hasZeroFloor && (estFloorsCount ?: 0) >= 2 && estHeightM != null -> BuildingCompletenessState.COMPLETE
    else -> BuildingCompletenessState.MINIMAL
}

private fun BuildingCompletenessState.tint(cs: ColorScheme): Color = when (this) {
    BuildingCompletenessState.NONE -> cs.onSurfaceVariant
    BuildingCompletenessState.MINIMAL -> cs.primary
    BuildingCompletenessState.COMPLETE -> cs.tertiary
}

/** Brand accent — matches `BarRaRef.Amber50` / `MaterialTheme.colorScheme.primary`. */
private val RaBrandAccent = Color(0xFFF59E0B)
private val RaFrameGray = Color(0xFF6B7280)

/**
 * Warm ivory used as the inactive border colour for every P1..P4 pill so
 * the silhouette reads on both light and dark surfaces without shouting.
 */
private val RaIvoryBorder = Color(0xFFF1E8D0)

/** Tape capsule borders + ticks / ruler strokes (ivory on blueprint or dark glass). */
private val RaTapeIvoryBorderStrong = RaIvoryBorder.copy(alpha = 0.88f)
private val RaTapeIvoryStroke = RaIvoryBorder.copy(alpha = 0.78f)
private val RaTapeIvoryMuted = RaIvoryBorder.copy(alpha = 0.52f)

/** Engineering theme: dimmer ivory for side tape scale content. */
private val RaTapeIvoryEngStrong = RaIvoryBorder.copy(alpha = 0.58f)
private val RaTapeIvoryEngStroke = RaIvoryBorder.copy(alpha = 0.50f)
private val RaTapeIvoryEngMuted = RaIvoryBorder.copy(alpha = 0.38f)

/**
 * Shared rounded-capsule rounding for the three glass columns
 * (FLOOR / center / ALTITUDE). 36.dp keeps the end caps visibly rounded
 * ("tunnel-like") without collapsing to a full semicircle — the tapes
 * still have enough usable straight section to render content cleanly at
 * the ends without getting clipped by an aggressive arc.
 */
private val RaGlassShape = RoundedCornerShape(36.dp)

private fun technoPanelDraftBrush(palette: RaPalette): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to palette.textPrimary.copy(alpha = 0.09f),
        0.45f to palette.textPrimary.copy(alpha = 0.03f),
        1.0f to palette.textPrimary.copy(alpha = 0.10f),
    ),
)

/** Day: frosted glass — mostly transparent with a light mist (not opaque white). */
private fun lightFogPanelBrush(): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.White.copy(alpha = 0.10f),
        0.35f to Color(0xFF94A3B8).copy(alpha = 0.05f),
        0.65f to Color(0xFFCBD5E1).copy(alpha = 0.06f),
        1.0f to Color.White.copy(alpha = 0.09f),
    ),
)

private fun lightFogButtonBrush(): Brush = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.11f),
        Color(0xFF94A3B8).copy(alpha = 0.045f),
    ),
)

private fun buttonGlassBrush(palette: RaPalette, engineeringTheme: Boolean): Brush =
    if (engineeringTheme) {
        val c = palette.cardBg.copy(alpha = 0.30f)
        Brush.verticalGradient(listOf(c, c))
    } else {
        if (palette.isLightTheme) {
            lightFogButtonBrush()
        } else {
            Brush.verticalGradient(
                listOf(
                    palette.cardBg.copy(alpha = 0.14f),
                    palette.cardBg.copy(alpha = 0.06f),
                ),
            )
        }
    }

/** Engineering: flat surface tint (no white frost). Classic: soft card or fog on day. */
private fun panelGlassBrush(palette: RaPalette, engineeringTheme: Boolean): Brush =
    if (engineeringTheme) {
        val c = palette.cardBg.copy(alpha = 0.44f)
        Brush.verticalGradient(listOf(c, c))
    } else {
        if (palette.isLightTheme) {
            lightFogPanelBrush()
        } else {
            Brush.verticalGradient(
                listOf(
                    palette.cardBg.copy(alpha = 0.20f),
                    palette.cardBg.copy(alpha = 0.06f),
                    palette.cardBg.copy(alpha = 0.20f),
                ),
            )
        }
    }

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun raTapeGlassModifier(
    shape: Shape,
    palette: RaPalette,
    engineeringTheme: Boolean,
): Modifier {
    val hazeState = LocalBarRaHazeState.current
    val classicDay = palette.isLightTheme && !engineeringTheme
    val brush = panelGlassBrush(palette, engineeringTheme)
    val surface = MaterialTheme.colorScheme.surface
    return if (classicDay && hazeState != null) {
        Modifier
            .border(1.dp, Color.Transparent, shape)
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = CupertinoMaterials.ultraThin(containerColor = surface.copy(alpha = 0.90f)),
            )
    } else {
        Modifier
            .border(1.dp, Color.Transparent, shape)
            .background(brush, shape)
            .clip(shape)
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun raPButtonGlassModifier(
    shape: Shape,
    palette: RaPalette,
    engineeringTheme: Boolean,
): Modifier {
    val hazeState = LocalBarRaHazeState.current
    val classicDay = palette.isLightTheme && !engineeringTheme
    val brush = buttonGlassBrush(palette, engineeringTheme)
    val surface = MaterialTheme.colorScheme.surface
    return if (classicDay && hazeState != null) {
        Modifier
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = CupertinoMaterials.ultraThin(containerColor = surface.copy(alpha = 0.88f)),
            )
    } else {
        Modifier
            .clip(shape)
            .background(brush, shape)
    }
}

private fun RaMotionMode.accentColor(primary: Color, neutral: Color): Color = when (this) {
    RaMotionMode.Live -> primary
    RaMotionMode.Settle -> neutral
    RaMotionMode.Recalibration -> primary.copy(alpha = 0.78f)
}

private fun RaMotionMode.glowAlpha(): Float = when (this) {
    RaMotionMode.Live -> 0.28f
    RaMotionMode.Settle -> 0.16f
    RaMotionMode.Recalibration -> 0.38f
}

private fun RaMotionMode.tapeAnimationSpec(): AnimationSpec<Float> = when (this) {
    RaMotionMode.Live -> spring(
        dampingRatio = 0.92f,
        stiffness = Spring.StiffnessMedium,
    )
    RaMotionMode.Settle -> spring(
        dampingRatio = 0.90f,
        stiffness = Spring.StiffnessLow,
    )
    RaMotionMode.Recalibration -> spring(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessVeryLow,
    )
}

private fun RaMotionMode.centerIntAnimationSpec(): AnimationSpec<Int> = when (this) {
    RaMotionMode.Live -> spring(
        dampingRatio = 0.92f,
        stiffness = Spring.StiffnessMedium,
    )
    RaMotionMode.Settle -> spring(
        dampingRatio = 0.90f,
        stiffness = Spring.StiffnessLow,
    )
    RaMotionMode.Recalibration -> spring(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessVeryLow,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaScreen(
    barometerRepository: BarometerRepository,
    powerModeController: PowerModeController,
    settingsRepository: SettingsRepository,
    ropeBuildingRepository: RopeBuildingRepository,
    ropeBuildingCatalogRepository: RopeBuildingCatalogRepository,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = raPalette()
    val scope = rememberCoroutineScope()
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = com.barra.core.model.AppSettings.Default)
    val engineeringTheme = settings.themeMode == ThemeMode.ENGINEERING
    // Blueprint theme implicitly pins the RA tape to the engineering variant,
    // even if the user's standalone `raTapeStyle` preference says otherwise.
    val effectiveTapeStyle = settings.effectiveRaTapeStyle()
    val powerModeState by powerModeController.state.collectAsStateWithLifecycle()
    val profile by ropeBuildingRepository.profile.collectAsStateWithLifecycle(initialValue = RopeBuildingProfile.Empty)
    val savedNames by ropeBuildingRepository.libraryNames.collectAsStateWithLifecycle(initialValue = emptyList())
    val catalogSummaries by ropeBuildingCatalogRepository.observeSummaries().collectAsStateWithLifecycle(initialValue = emptyList())
    var raAltitudeState by remember { mutableStateOf<RaAltitudeState?>(null) }
    var showP1Menu by remember { mutableStateOf(false) }
    var showNewBuildingWizard by remember { mutableStateOf(false) }
    var showEditBuildingWizard by remember { mutableStateOf(false) }
    var showManualModelDialog by remember { mutableStateOf(false) }
    var showLoadDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showP2CalibrationDialog by remember { mutableStateOf(false) }
    var showP3DurationDialog by remember { mutableStateOf(false) }
    var showP4TargetDialog by remember { mutableStateOf(false) }
    var showP4SettingsDialog by remember { mutableStateOf(false) }
    var targetFloorDraft by remember { mutableStateOf("0") }
    var targetNameFloorDraft by remember { mutableStateOf("") }
    var targetNameDraft by remember { mutableStateOf("") }
    var shownRopeReminderAtMillis by remember { mutableLongStateOf(0L) }
    var showRopeReminderDialog by remember { mutableStateOf(false) }
    var wizardResetNonce by remember { mutableIntStateOf(0) }
    var buildingHint by remember { mutableStateOf<String?>(null) }
    var archiveSortMode by remember { mutableStateOf(ArchiveSortMode.Updated) }
    var loadSearchQuery by remember { mutableStateOf("") }
    var selectedLoadBuildingId by remember { mutableStateOf<String?>(null) }
    val completenessState = remember(profile) { profile.completenessState() }
    val buildingModeEnabled = completenessState != BuildingCompletenessState.NONE
    val floorsAbsDesc = remember(profile, buildingModeEnabled) {
        if (buildingModeEnabled) profile.toUiFloorsDesc() else emptyList()
    }
    val buildingZeroRefM = remember(profile) { buildingZeroReferenceM(profile) }
    val floors = remember(floorsAbsDesc, buildingZeroRefM) {
        floorsAbsDesc.map { it.copy(meters = it.meters - buildingZeroRefM) }
    }
    var p2Selection by remember {
        mutableStateOf(P2CalibrationSelection(target = RopeCalibrationTarget.FLOOR, floorNumber = 0))
    }
    var p2FloorDraft by remember { mutableStateOf("0") }
    LaunchedEffect(barometerRepository) {
        // RA uses normalized rope-ready contract: raw + Kalman + output + freeze diagnostics.
        barometerRepository.observeRaAltitudeState().collect { raAltitudeState = it }
    }
    LaunchedEffect(ropeBuildingCatalogRepository) {
        ropeBuildingCatalogRepository.importLegacyProfilesIfEmpty(
            ropeBuildingRepository.loadAllLibraryProfiles() + listOf(profile),
        )
    }

    val altitude = raAltitudeState?.toAltitudeSample()
    val barometerAltitudeMeters = raAltitudeState?.outputAltitudeMeters ?: 0.0
    val hasRaBuildingCalibration = remember(profile) {
        profile.raCoordinateSystem == RaCoordinateSystem.BUILDING &&
            profile.raCalibSensorM != null &&
            profile.raCalibBuildM != null
    }
    val raInvariantIssue = remember(profile, floors) {
        when {
            profile.raCoordinateSystem == RaCoordinateSystem.BUILDING && !hasRaBuildingCalibration ->
                RaInvariantIssueType.MissingCalibration
            profile.raCoordinateSystem == RaCoordinateSystem.BUILDING && floors.isEmpty() ->
                RaInvariantIssueType.MissingFloorGeometry
            else -> null
        }
    }
    val raPrecisionReady = raInvariantIssue == null
    val raInstrumentM = remember(barometerAltitudeMeters, hasRaBuildingCalibration, profile.raCalibSensorM, profile.raCalibBuildM) {
        if (!hasRaBuildingCalibration) {
            barometerAltitudeMeters
        } else {
            barometerAltitudeMeters - (profile.raCalibSensorM ?: 0.0) + (profile.raCalibBuildM ?: 0.0)
        }
    }
    var currentFloorNumber by remember { mutableIntStateOf(floors.firstOrNull()?.number ?: 0) }
    var previousAltitude by remember { mutableStateOf(barometerAltitudeMeters) }
    var smoothedDelta by remember { mutableStateOf(0.0) }
    var motionMode by remember { mutableStateOf(RaMotionMode.Settle) }
    var densityLock by remember { mutableStateOf(DensityLock.Auto) }
    var lastPowerModeForRa by remember { mutableStateOf(powerModeState.currentMode) }
    var zBeforeModeSwitch by remember { mutableStateOf<Double?>(null) }
    val p2CalibrationAllowed = powerModeState.currentMode == PowerMode.ROPE_ACTIVE
    val perfLogEnabled by DevCenterStore.logEnabled.collectAsStateWithLifecycle(initialValue = true)
    val diagAltHistory = remember { mutableStateListOf<Double>() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            val z = raAltitudeState?.outputAltitudeMeters ?: continue
            diagAltHistory.add(z)
            while (diagAltHistory.size > 60) diagAltHistory.removeAt(0)
        }
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val visualAltitudeMeters by animateFloatAsState(
        targetValue = raInstrumentM.toFloat(),
        animationSpec = motionMode.tapeAnimationSpec(),
        label = "ra_barometer_visual_altitude",
    )
    LaunchedEffect(Unit) {
        // "Sample age" display only needs second-level precision; previously we ticked at
        // 250 ms which caused 4 Hz recompositions even when no new sensor samples arrived.
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val lastSampleAgeMs = raAltitudeState?.timestampMillis?.let { (nowMs - it).coerceAtLeast(0L) }
    LaunchedEffect(floors, raInstrumentM) {
        if (floors.isNotEmpty()) {
            currentFloorNumber = floors.minByOrNull { abs(it.meters - raInstrumentM) }?.number ?: currentFloorNumber
        } else {
            currentFloorNumber = 0
        }
    }
    LaunchedEffect(barometerAltitudeMeters) {
        val delta = abs(barometerAltitudeMeters - previousAltitude)
        smoothedDelta = smoothedDelta * 0.70 + delta * 0.30
        // Wider bands so hand jitter / UI taps do not flip the tape into “live elevator” motion.
        motionMode = when {
            smoothedDelta > 6.2 -> RaMotionMode.Recalibration
            smoothedDelta > 0.58 -> RaMotionMode.Live
            smoothedDelta < 0.18 -> RaMotionMode.Settle
            else -> motionMode
        }
        previousAltitude = barometerAltitudeMeters
    }
    LaunchedEffect(raInstrumentM, hasRaBuildingCalibration) {
        if (hasRaBuildingCalibration) {
            zBeforeModeSwitch = raInstrumentM
        }
    }
    // Stationary sensor-drift advisor.
    // When the device is stationary (Settle) for ≥ 10 s inside RA, with a valid
    // building calibration and a known floor nearby, we compare the current RA
    // reading to the nearest-floor Z. If the deviation is > 1 m the barometer
    // has likely drifted (weather, case pressure, thermal creep) and a fresh
    // P2-calibration is recommended. Toast is throttled to once per 5 min per
    // "drift event" to avoid nagging.
    var driftStationaryEnteredAtMs by remember { mutableStateOf<Long?>(null) }
    var driftLastHintAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(motionMode) {
        driftStationaryEnteredAtMs = if (motionMode == RaMotionMode.Settle) {
            System.currentTimeMillis()
        } else {
            null
        }
    }
    LaunchedEffect(raInstrumentM, motionMode, hasRaBuildingCalibration, powerModeState.currentMode) {
        if (powerModeState.currentMode != PowerMode.ROPE_ACTIVE) return@LaunchedEffect
        if (!hasRaBuildingCalibration) return@LaunchedEffect
        if (motionMode != RaMotionMode.Settle) return@LaunchedEffect
        val settleEntered = driftStationaryEnteredAtMs ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - settleEntered < 10_000L) return@LaunchedEffect
        if (now - driftLastHintAtMs < 5 * 60_000L) return@LaunchedEffect
        val nearest = floors.minByOrNull { abs(it.meters - raInstrumentM) } ?: return@LaunchedEffect
        val drift = raInstrumentM - nearest.meters
        if (abs(drift) <= 1.0) return@LaunchedEffect
        driftLastHintAtMs = now
        Toast.makeText(
            context,
            "Датчик сместился (Δ=%+.1fм от этажа %d). Рекомендуется P2-калибровка."
                .format(Locale.US, drift, nearest.number),
            Toast.LENGTH_LONG,
        ).show()
        DevCenterStore.appendLog(
            "ra.drift.hint drift=%+.3f nearestFloor=%d raM=%.3f".format(
                Locale.US, drift, nearest.number, raInstrumentM,
            ),
        )
    }
    LaunchedEffect(powerModeState.currentMode, hasRaBuildingCalibration, barometerAltitudeMeters, profile.raCalibBuildM) {
        val prevMode = lastPowerModeForRa
        val nowMode = powerModeState.currentMode
        if (prevMode == nowMode) return@LaunchedEffect
        lastPowerModeForRa = nowMode
        if (!hasRaBuildingCalibration) return@LaunchedEffect
        val zCalib = profile.raCalibBuildM ?: return@LaunchedEffect
        val desiredZ = zBeforeModeSwitch ?: return@LaunchedEffect
        val rebasedCalibH = barometerAltitudeMeters - desiredZ + zCalib
        val oldCalibH = profile.raCalibSensorM ?: return@LaunchedEffect
        val roofZ = profile.roofM?.minus(buildingZeroRefM)
        val minFloorZ = floors.minOfOrNull { it.meters } ?: 0.0
        val maxFloorZ = floors.maxOfOrNull { it.meters } ?: roofZ ?: 0.0
        val maxZ = max(maxFloorZ, roofZ ?: maxFloorZ)
        val guardMinZ = minFloorZ - 2.0
        val guardMaxZ = maxZ + 2.0
        if (desiredZ < guardMinZ || desiredZ > guardMaxZ) {
            DevCenterStore.appendLog(
                "ra.rebase.rejected mode:${prevMode.name}->${nowMode.name} desiredZ=${"%.3f".format(Locale.US, desiredZ)} outside=[${"%.3f".format(Locale.US, guardMinZ)}..${"%.3f".format(Locale.US, guardMaxZ)}]",
            )
            return@LaunchedEffect
        }
        if (abs(rebasedCalibH - oldCalibH) < 0.12) return@LaunchedEffect
        ropeBuildingRepository.updateProfile {
            it.copy(
                raCalibSensorM = rebasedCalibH,
            )
        }
        DevCenterStore.appendLog(
            "ra.rebase.applied mode:${prevMode.name}->${nowMode.name} Hcalib:${"%.3f".format(Locale.US, oldCalibH)}->${"%.3f".format(Locale.US, rebasedCalibH)} Zkeep=${"%.3f".format(Locale.US, desiredZ)}",
        )
    }
    // Auto-clear the active RA target on RA → non-RA transitions. Guidance sound is
    // already silenced by the voice effect when `buildingModeEnabled`/`raPrecisionReady`
    // drop, but the target + marker stays visually "armed" after leaving RA — which is
    // misleading and caused stale directions when the user returned later. We keep
    // `targetShortNames` so user-assigned names survive across sessions.
    var raTargetAutoClearPrevMode by remember { mutableStateOf(powerModeState.currentMode) }
    LaunchedEffect(powerModeState.currentMode) {
        val prev = raTargetAutoClearPrevMode
        val now = powerModeState.currentMode
        raTargetAutoClearPrevMode = now
        if (prev == PowerMode.ROPE_ACTIVE && now != PowerMode.ROPE_ACTIVE) {
            val hasTarget = profile.targetType != null ||
                profile.activeTargetFloorNumber != null ||
                profile.targetFloorNumbers.isNotEmpty() ||
                profile.targetPositionM != null
            if (hasTarget) {
                ropeBuildingRepository.updateProfile {
                    it.copy(
                        targetType = null,
                        targetFloorKey = null,
                        targetFloorNumbers = emptyList(),
                        activeTargetFloorNumber = null,
                        targetPositionM = null,
                    )
                }
                DevCenterStore.appendLog("ra.target.auto_clear mode:${prev.name}->${now.name}")
            }
        }
    }
    LaunchedEffect(
        powerModeState.currentMode,
        powerModeState.awaitingUserConfirmation,
        powerModeState.lastReminderAtMillis,
    ) {
        val reminderAt = powerModeState.lastReminderAtMillis ?: return@LaunchedEffect
        if (
            powerModeState.currentMode == PowerMode.ROPE_ACTIVE &&
            powerModeState.awaitingUserConfirmation &&
            reminderAt > shownRopeReminderAtMillis
        ) {
            shownRopeReminderAtMillis = reminderAt
            showRopeReminderDialog = true
        }
        if (!powerModeState.awaitingUserConfirmation || powerModeState.currentMode != PowerMode.ROPE_ACTIVE) {
            showRopeReminderDialog = false
        }
    }

    val currentFloor = floors.firstOrNull { it.number == currentFloorNumber } ?: floors.firstOrNull()
    val floorPosition = remember(floors, raInstrumentM) {
        altitudeToFloorTapeIndex(floors, raInstrumentM)
    }
    val targetUiState = remember(profile, floors, raInstrumentM, settings.targetArrivalThresholdM, raPrecisionReady) {
        if (!raPrecisionReady) return@remember null
        val activeFloor = profile.resolvedActiveTargetFloorNumber() ?: profile.targetFloorKey?.toIntOrNull()
        val targetHeight = when (profile.targetType) {
            RaTargetType.FLOOR_TARGET -> {
                activeFloor?.let { n -> floors.firstOrNull { it.number == n }?.meters }
            }
            RaTargetType.POSITION_TARGET -> profile.targetPositionM
            null -> null
        }
        if (targetHeight == null) {
            null
        } else {
            TargetUiState(
                type = profile.targetType ?: RaTargetType.POSITION_TARGET,
                floorNumber = activeFloor,
                shortName = activeFloor?.let { profile.targetShortNames[it.toString()] },
                targetHeightM = targetHeight,
                distanceM = abs(raInstrumentM - targetHeight),
                reached = abs(raInstrumentM - targetHeight) <= settings.targetArrivalThresholdM,
            )
        }
    }
    val perfProbeState = rememberUpdatedState(
        mapOf(
            "sampleTs" to (altitude?.timestampMillis?.toString() ?: "0"),
            "sampleAgeMs" to (lastSampleAgeMs?.toString() ?: "n/a"),
            "baroM" to String.format(Locale.US, "%.2f", barometerAltitudeMeters),
            "raM" to String.format(Locale.US, "%.2f", raInstrumentM),
            "coord" to profile.raCoordinateSystem.name,
            "calibH" to (profile.raCalibSensorM?.let { String.format(Locale.US, "%.2f", it) } ?: "n/a"),
            "calibZ" to (profile.raCalibBuildM?.let { String.format(Locale.US, "%.2f", it) } ?: "n/a"),
            "visualM" to String.format(Locale.US, "%.2f", visualAltitudeMeters),
            "mode" to motionMode.name,
            "power" to powerModeState.currentMode.name,
            "await" to powerModeState.awaitingUserConfirmation.toString(),
            "targetDistM" to (targetUiState?.distanceM?.let { String.format(Locale.US, "%.1f", it) } ?: "n/a"),
            "density" to densityLock.label,
            "deltaSmooth" to String.format(Locale.US, "%.3f", smoothedDelta),
        ),
    )
    LaunchedEffect(perfLogEnabled) {
        if (!perfLogEnabled) return@LaunchedEffect
        var prevSampleTs = altitude?.timestampMillis
        while (perfLogEnabled) {
            val probe = perfProbeState.value
            val currentSampleTs = probe["sampleTs"]?.toLongOrNull()
            val samplePeriodMs = if (currentSampleTs != null && prevSampleTs != null && currentSampleTs > prevSampleTs!!) {
                currentSampleTs - prevSampleTs!!
            } else {
                -1L
            }
            prevSampleTs = currentSampleTs ?: prevSampleTs
            val runtime = Runtime.getRuntime()
            val usedHeapMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
            val totalHeapMb = runtime.totalMemory() / (1024 * 1024)
            val cpuCores = runtime.availableProcessors()
            val line =
                "t=${System.currentTimeMillis()} " +
                    "battery[sAge=${probe["sampleAgeMs"]}ms;sPeriod=$samplePeriodMs;power=${probe["power"]};mode=${probe["mode"]};await=${probe["await"]};d=${probe["targetDistM"]}m] " +
                    "res[heap=${usedHeapMb}MB/${totalHeapMb}MB;threads=${Thread.activeCount()};cores=$cpuCores;dens=${probe["density"]};smooth=${probe["deltaSmooth"]}]"
            DevCenterStore.appendLog(line)
            delay(3_000)
        }
    }
    LaunchedEffect(
        barometerAltitudeMeters,
        raInstrumentM,
        visualAltitudeMeters,
        currentFloorNumber,
        floorPosition,
        targetUiState?.distanceM,
        targetUiState?.reached,
        densityLock,
        motionMode,
        powerModeState.currentMode,
        profile,
        profile.raCoordinateSystem,
        profile.raCalibSensorM,
        profile.raCalibBuildM,
    ) {
        val nearestFloor = floors.minByOrNull { abs(it.meters - raInstrumentM) }
        val computedTapeIndex = altitudeToFloorTapeIndex(floors, raInstrumentM)
        val deltaToAnchor = profile.anchorM?.let { barometerAltitudeMeters - it }
        val deltaToGround = profile.groundM?.let { barometerAltitudeMeters - it }
        val zeroFloorHeight = profile.floorHeights["0"]
        DevCenterStore.updateSection(
            "RA runtime",
            buildString {
                appendLine(
                    "baro=${"%.2f".format(Locale.US, barometerAltitudeMeters)} " +
                        "ra=${"%.2f".format(Locale.US, raInstrumentM)} " +
                        "coord=${profile.raCoordinateSystem.name} " +
                        "calibH=${profile.raCalibSensorM?.let { "%.2f".format(Locale.US, it) } ?: "n/a"} " +
                        "calibZ=${profile.raCalibBuildM?.let { "%.2f".format(Locale.US, it) } ?: "n/a"}",
                )
                appendLine("visual=${"%.2f".format(Locale.US, visualAltitudeMeters.toDouble())}")
                appendLine("floor=$currentFloorNumber floorPos=${"%.2f".format(Locale.US, floorPosition)}")
                appendLine("density=${densityLock.name} motion=${motionMode.name}")
                appendLine("power=${powerModeState.currentMode.name}")
                appendLine("sampleAgeMs=${lastSampleAgeMs ?: -1}")
            },
        )
        DevCenterStore.updateSection(
            "RA profile",
            buildString {
                appendLine("name=${profile.name}")
                appendLine("ground=${profile.groundM} roof=${profile.roofM} anchor=${profile.anchorM}")
                appendLine("hasZero=${profile.hasZeroFloor}")
                appendLine("floors=${profile.floorHeights.toSortedMap()}")
                appendLine("targets=${profile.resolvedTargetFloorNumbers()} active=${profile.resolvedActiveTargetFloorNumber()}")
            },
        )
        DevCenterStore.updateSection(
            "RA target",
            buildString {
                appendLine("targetType=${profile.targetType}")
                appendLine("targetFloorKey=${profile.targetFloorKey} targetPosM=${profile.targetPositionM}")
                appendLine("uiState=${targetUiState?.let { "dist=${"%.2f".format(Locale.US, it.distanceM)} reached=${it.reached}" } ?: "null"}")
            },
        )
        DevCenterStore.updateSection(
            "RA centering debug",
            buildString {
                appendLine(
                    "coord=${profile.raCoordinateSystem.name} " +
                        "baroM=${"%.2f".format(Locale.US, barometerAltitudeMeters)} " +
                        "raM=${"%.2f".format(Locale.US, raInstrumentM)} " +
                        "calibH=${profile.raCalibSensorM?.let { "%.2f".format(Locale.US, it) } ?: "n/a"} " +
                        "calibZ=${profile.raCalibBuildM?.let { "%.2f".format(Locale.US, it) } ?: "n/a"} " +
                        "visualM=${"%.2f".format(Locale.US, visualAltitudeMeters.toDouble())}",
                )
                appendLine("uiFloor=$currentFloorNumber uiFloorPos=${"%.2f".format(Locale.US, floorPosition)} tapeIndex=${"%.2f".format(Locale.US, computedTapeIndex)}")
                appendLine("nearestFloor=${nearestFloor?.number ?: -1} nearestFloorM=${nearestFloor?.meters?.let { "%.2f".format(Locale.US, it) } ?: "n/a"}")
                appendLine("groundM=${profile.groundM?.let { "%.2f".format(Locale.US, it) } ?: "null"} zeroFloorM=${zeroFloorHeight?.let { "%.2f".format(Locale.US, it) } ?: "null"}")
                appendLine("deltaToGroundM=${deltaToGround?.let { "%.2f".format(Locale.US, it) } ?: "n/a"} deltaToAnchorM=${deltaToAnchor?.let { "%.2f".format(Locale.US, it) } ?: "n/a"}")
                appendLine("floorsCount=${floors.size} hasZero=${profile.hasZeroFloor} anchorM=${profile.anchorM}")
            },
        )
        DevCenterStore.updateSection(
            "RA coordinate state",
            buildString {
                val hCalib = profile.raCalibSensorM
                val zCalib = profile.raCalibBuildM
                val offset = if (hCalib != null && zCalib != null) zCalib - hCalib else null
                appendLine("active=${profile.raCoordinateSystem.name} calibType=${profile.raCalibrationType?.name ?: "null"}")
                appendLine("H_calib=${hCalib?.let { "%.3f".format(Locale.US, it) } ?: "null"}")
                appendLine("Z_calib=${zCalib?.let { "%.3f".format(Locale.US, it) } ?: "null"}")
                appendLine("offset(Z-H)=${offset?.let { "%.3f".format(Locale.US, it) } ?: "null"}")
                appendLine("H_current=${"%.3f".format(Locale.US, barometerAltitudeMeters)} Z_current=${"%.3f".format(Locale.US, raInstrumentM)}")
            },
        )
    }
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85) }
    DisposableEffect(Unit) {
        onDispose { toneGen.release() }
    }
    val variableTone = remember { RopeVariableTonePlayer() }
    DisposableEffect(Unit) {
        variableTone.start()
        onDispose { variableTone.stopAndRelease() }
    }
    val tts = remember {
        mutableStateOf<TextToSpeech?>(null)
    }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) {
            if (it == TextToSpeech.SUCCESS) {
                tts.value?.language = Locale.getDefault()
            }
        }
        tts.value = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            tts.value = null
        }
    }
    var targetArrivalAnnounced by remember(profile.targetType, profile.targetFloorKey, profile.targetPositionM) {
        mutableStateOf(false)
    }
    var firstAnnouncedDistanceM by remember(profile.targetType, profile.targetFloorKey, profile.targetPositionM) {
        mutableStateOf<Int?>(null)
    }
    var nextAnnouncementDistanceM by remember(profile.targetType, profile.targetFloorKey, profile.targetPositionM) {
        mutableStateOf<Int?>(null)
    }
    var targetVoiceLeadSpoken by remember(profile.targetType, profile.targetFloorKey, profile.targetPositionM) {
        mutableStateOf(false)
    }
    var lastAnnouncedFloor by remember(profile.targetType, profile.targetFloorKey, profile.targetPositionM) {
        mutableStateOf<Int?>(null)
    }
    // Per-floor cooldown (ms) — blocks re-announcing the same floor that was just spoken.
    // Fixes the "floor oscillation" case: when the altitude readout wobbles around a floor
    // boundary (e.g. 4 ↔ 5 ↔ 4 from taps or elevator dead-zone), TTS used to queue the
    // same floor many times because the step guard only compared to the *previous* floor.
    val floorAnnounceCooldownMs = 5_000L
    val announcedFloorAtMs = remember(profile.targetType, profile.targetFloorKey, profile.targetPositionM) {
        mutableStateMapOf<Int, Long>()
    }
    LaunchedEffect(
        targetUiState?.distanceM,
        settings.targetSoundMode,
        settings.targetVoiceUnit,
        settings.targetVoiceFloorStep,
        settings.targetArrivalThresholdM,
    ) {
        val target = targetUiState
        if (target == null || settings.targetSoundMode == TargetSoundMode.OFF || !buildingModeEnabled || !raPrecisionReady) {
            variableTone.targetVolume = 0f
            targetArrivalAnnounced = false
            firstAnnouncedDistanceM = null
            nextAnnouncementDistanceM = null
            targetVoiceLeadSpoken = false
            lastAnnouncedFloor = null
            announcedFloorAtMs.clear()
            return@LaunchedEffect
        }
        val distance = target.distanceM
        val roundedDistance = floor(distance).toInt().coerceAtLeast(0)
        if (nextAnnouncementDistanceM == null && !target.reached) {
            val start = roundedDistance.coerceAtLeast(1)
            firstAnnouncedDistanceM = start
            nextAnnouncementDistanceM = start
        }
        val (crossedDynamicMarks, nextCursor) = TargetGuidanceEngine.computeCrossedDistanceMarks(
            roundedDistanceM = roundedDistance,
            currentCursor = nextAnnouncementDistanceM,
            arrivalThresholdM = settings.targetArrivalThresholdM,
        )
        if (crossedDynamicMarks.isNotEmpty()) nextAnnouncementDistanceM = nextCursor
        val floorStep = settings.targetVoiceFloorStep.coerceIn(1, 3)
        val nearestCurrentFloor = floors.minByOrNull { abs(it.meters - raInstrumentM) }?.number
        when (settings.targetSoundMode) {
            TargetSoundMode.BEEP -> {
                val startThreshold = (firstAnnouncedDistanceM ?: roundedDistance.coerceAtLeast(1)).toDouble().coerceAtLeast(3.0)
                if (distance <= startThreshold && !target.reached) {
                    val tone = TargetGuidanceEngine.proximityTone(
                        distanceM = distance,
                        startM = startThreshold,
                        baseHz = 480.0,
                        hzSpan = 1650.0,
                        baseVolume = 0.07f,
                        volumeSpan = 0.34f,
                    )
                    variableTone.targetHz = tone.hz
                    variableTone.targetVolume = if (distance <= 6.0) maxOf(tone.volume, 0.24f) else tone.volume
                    if (crossedDynamicMarks.isNotEmpty()) {
                        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 90)
                    }
                } else {
                    variableTone.targetVolume = 0f
                    if (target.reached && !targetArrivalAnnounced) {
                        toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 220)
                        targetArrivalAnnounced = true
                    }
                }
            }
            TargetSoundMode.VOICE -> {
                variableTone.targetVolume = 0f
                if (settings.targetVoiceUnit == TargetVoiceUnit.DISTANCE) {
                    crossedDynamicMarks.forEach { threshold ->
                        val message = if (!targetVoiceLeadSpoken) {
                            targetVoiceLeadSpoken = true
                            context.getString(R.string.ra_target_voice_distance_meters, threshold)
                        } else {
                            threshold.toString()
                        }
                        tts.value?.speak(
                            message,
                            TextToSpeech.QUEUE_ADD,
                            null,
                            "target_$threshold",
                        )
                    }
                } else {
                    val floor = nearestCurrentFloor
                    if (floor != null) {
                        val nowMs = System.currentTimeMillis()
                        val last = lastAnnouncedFloor
                        val stepOk = last == null || abs(floor - last) >= floorStep
                        // Enforce direction-of-travel: once we've announced floor N on the
                        // way up/down toward the target, drifting back to N-1 / N+1 because
                        // of oscillations must NOT trigger a re-announcement. We only speak
                        // a new floor when it's between the last one and the target (i.e.
                        // the travel has actually progressed toward the goal).
                        val targetFloor = (target.targetHeightM.let { th ->
                            floors.minByOrNull { abs(it.meters - th) }?.number
                        })
                        val directionOk = if (last == null || targetFloor == null) {
                            true
                        } else {
                            val goingUp = targetFloor > last
                            val goingDown = targetFloor < last
                            when {
                                goingUp -> floor > last
                                goingDown -> floor < last
                                else -> floor != last
                            }
                        }
                        val lastTimeForFloor = announcedFloorAtMs[floor]
                        val cooldownOk = lastTimeForFloor == null ||
                            (nowMs - lastTimeForFloor) >= floorAnnounceCooldownMs
                        if (stepOk && directionOk && cooldownOk) {
                            tts.value?.speak(
                                context.getString(R.string.ra_target_voice_floor_number, floor),
                                TextToSpeech.QUEUE_ADD,
                                null,
                                "target_floor_$floor",
                            )
                            lastAnnouncedFloor = floor
                            announcedFloorAtMs[floor] = nowMs
                        }
                    }
                }
                if (target.reached && !targetArrivalAnnounced) {
                    tts.value?.speak(
                        context.getString(R.string.ra_target_voice_arrived),
                        TextToSpeech.QUEUE_ADD,
                        null,
                        "target_arrived",
                    )
                    targetArrivalAnnounced = true
                }
            }
            TargetSoundMode.OFF -> Unit
        }
    }
    LaunchedEffect(targetUiState?.reached, profile.autoSelectNextTarget, profile.targetType, profile.targetFloorNumbers, profile.activeTargetFloorNumber) {
        val target = targetUiState ?: return@LaunchedEffect
        if (!raPrecisionReady) return@LaunchedEffect
        if (!target.reached) return@LaunchedEffect
        if (!profile.autoSelectNextTarget || profile.targetType != RaTargetType.FLOOR_TARGET) return@LaunchedEffect
        val active = profile.resolvedActiveTargetFloorNumber() ?: return@LaunchedEffect
        val remaining = profile.resolvedTargetFloorNumbers().filter { it != active }
        if (remaining.isEmpty()) return@LaunchedEffect
        val next = remaining.minByOrNull { n ->
            val h = floors.firstOrNull { it.number == n }?.meters ?: Double.MAX_VALUE
            abs(h - raInstrumentM)
        } ?: return@LaunchedEffect
        ropeBuildingRepository.updateProfile {
            it.copy(
                activeTargetFloorNumber = next,
                targetFloorKey = next.toString(),
            )
        }
    }

    val successTint = MaterialTheme.colorScheme.tertiary
    // Engineering: transparent root so BarRaRootBackground grid/building show through.
    // Day/light RA: same so the shell background shows; night keeps a solid underlay for contrast.
    val raRootBg = if (engineeringTheme || palette.isLightTheme) Color.Transparent else palette.screenBg
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(raRootBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (raInvariantIssue != null) {
            val issueText = when (raInvariantIssue) {
                RaInvariantIssueType.MissingCalibration -> stringResource(R.string.ra_invariant_missing_calibration)
                RaInvariantIssueType.MissingFloorGeometry -> stringResource(R.string.ra_invariant_missing_geometry)
            }
            val cs = MaterialTheme.colorScheme
            Card(
                colors = CardDefaults.cardColors(containerColor = cs.primaryContainer.copy(alpha = 0.9f)),
                border = BorderStroke(1.dp, cs.primary),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = issueText,
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
        if (settings.raStrictRealtimeEnabled) {
            val cs = MaterialTheme.colorScheme
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = "STRICT REALTIME",
                    color = cs.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(cs.primary.copy(alpha = 0.18f))
                        .border(1.dp, cs.primary.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            // Tapes use `fillMaxHeight()` so they stretch to the full row
            // height; the centre capsule wraps its own content (P1..P4 + the
            // BLOCK / BUILDING readout) and is vertically centred between
            // the two tapes so the top / bottom caps hug the buttons.
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (effectiveTapeStyle == RaTapeStyle.ENGINEERING) {
                EngineeringFloorColumn(
                    floors = floors,
                    centerIndex = floorPosition,
                    targetIndex = targetUiState?.targetHeightM?.let { altitudeToFloorTapeIndex(floors, it) },
                    targetType = targetUiState?.type,
                    targetReached = targetUiState?.reached == true,
                    successColor = successTint,
                    motionMode = motionMode,
                    palette = palette,
                    engineeringTheme = engineeringTheme,
                    hasRoof = profile.roofM != null,
                    onSelect = { currentFloorNumber = it },
                    modifier = Modifier.width(130.dp),
                )
            } else {
                FloorColumn(
                    floors = floors,
                    centerIndex = floorPosition,
                    targetIndex = targetUiState?.targetHeightM?.let { altitudeToFloorTapeIndex(floors, it) },
                    targetType = targetUiState?.type,
                    targetReached = targetUiState?.reached == true,
                    successColor = successTint,
                    motionMode = motionMode,
                    densityLock = densityLock,
                    palette = palette,
                    engineeringTheme = engineeringTheme,
                    onSelect = { currentFloorNumber = it },
                    modifier = Modifier.width(82.dp),
                )
            }

            CenterMarker(
                floorValue = currentFloor?.number ?: 0,
                altitudeValue = visualAltitudeMeters.toDouble(),
                coordinateSystem = profile.raCoordinateSystem,
                motionMode = motionMode,
                palette = palette,
                engineeringTheme = engineeringTheme,
                buildingState = completenessState,
                onP1Click = { showP1Menu = true },
                buildingModeEnabled = buildingModeEnabled,
                p2StatusLabel = p2Selection.shortLabel(),
                onP2Click = {
                    if (!p2CalibrationAllowed) {
                        buildingHint = "Калибровка P2 доступна только в режиме RA (ROPE_ACTIVE)."
                        return@CenterMarker
                    }
                    // Anchor on the RAW barometer altitude (pre-Kalman) so the fresh calibration
                    // point is a clean physical reading — if Kalman has accumulated drift under
                    // burst/taps, using its output would bake that error into H_calib.
                    val alt = raAltitudeState?.rawAltitudeMeters ?: altitude?.altitudeMeters
                    if (alt == null) {
                        buildingHint = "Нет текущих данных высоты для калибровки."
                    } else {
                        val floor = p2Selection.floorNumber ?: p2FloorDraft.toIntOrNull()
                        val selection = p2Selection.copy(floorNumber = floor)
                        val zBuildCalib = profileBuildHeightForCalibration(profile, selection, floorsAbsDesc)
                        if (zBuildCalib == null) {
                            buildingHint = "Не удалось определить высоту точки калибровки в системе здания."
                            return@CenterMarker
                        }
                        scope.launch {
                            ropeBuildingRepository.updateProfile { p ->
                                p.copy(
                                    anchorM = alt,
                                    hasZeroFloor = p.hasZeroFloor || selection.floorNumber == 0 || selection.target == RopeCalibrationTarget.GROUND,
                                    raCoordinateSystem = RaCoordinateSystem.BUILDING,
                                    raCalibrationType = selection.target,
                                    raCalibSensorM = alt,
                                    raCalibBuildM = zBuildCalib,
                                )
                            }
                            barometerRepository.notifyRaCalibrationApplied(alt)
                            driftLastHintAtMs = System.currentTimeMillis()
                            DevCenterStore.appendLog(
                                "ra.calib.applied source=P2_INLINE type=${selection.target.name} H=${"%.3f".format(Locale.US, alt)} Z=${"%.3f".format(Locale.US, zBuildCalib)}",
                            )
                            buildingHint = "I'm here: режим RA переведён в координаты здания."
                        }
                    }
                },
                onP2DoubleClick = {
                    if (!p2CalibrationAllowed) {
                        buildingHint = "Калибровка P2 доступна только в режиме RA (ROPE_ACTIVE)."
                    } else {
                        showP2CalibrationDialog = true
                    }
                },
                onP2LongClick = {
                    scope.launch {
                        ropeBuildingRepository.updateProfile {
                            it.copy(
                                anchorM = null,
                                raCoordinateSystem = RaCoordinateSystem.GLOBAL,
                                raCalibrationType = null,
                                raCalibSensorM = null,
                                raCalibBuildM = null,
                            )
                        }
                        DevCenterStore.appendLog("ra.calib.cleared source=P2_LONG")
                    }
                    currentFloorNumber = 0
                    buildingHint = "Возврат к глобальной системе координат."
                },
                powerMode = powerModeState.currentMode,
                ropeRemainingMillis = powerModeState.ropeSessionRemainingMillis,
                ropeAwaitingConfirmation = powerModeState.awaitingUserConfirmation,
                successColor = successTint,
                onP3Click = {
                    scope.launch {
                        powerModeController.startRopeActive(
                            durationMillis = settings.ropeShortSessionMinutes * 60_000L,
                            sourceScreen = PowerModeSourceScreen.RA,
                            sourceAction = PowerModeSourceAction.SHORT_P3,
                        )
                    }
                },
                onP3DoubleClick = { showP3DurationDialog = true },
                onP3LongClick = {
                    scope.launch {
                        powerModeController.returnToEco(
                            sourceScreen = PowerModeSourceScreen.RA,
                            sourceAction = PowerModeSourceAction.MANUAL_ECO,
                        )
                    }
                },
                targetState = targetUiState,
                onP4Click = { showP4TargetDialog = true },
                onP4LongClick = onP4LongClick@{
                    val hasTarget = profile.targetType != null ||
                        profile.activeTargetFloorNumber != null ||
                        profile.targetFloorNumbers.isNotEmpty() ||
                        profile.targetPositionM != null
                    if (!hasTarget) return@onP4LongClick
                    scope.launch {
                        ropeBuildingRepository.updateProfile {
                            it.copy(
                                targetType = null,
                                targetFloorKey = null,
                                targetFloorNumbers = emptyList(),
                                activeTargetFloorNumber = null,
                                targetPositionM = null,
                            )
                        }
                    }
                    Toast.makeText(context, "Цель очищена", Toast.LENGTH_SHORT).show()
                },
                devFilterHudEnabled = settings.raDevRaFilterHudEnabled,
                raAltitudeState = raAltitudeState,
                raPipelineActive = powerModeState.currentMode == PowerMode.ROPE_ACTIVE,
                diagAltitudeHistoryM = diagAltHistory,
                appSettings = settings,
                settingsRepository = settingsRepository,
                modifier = Modifier.weight(1f),
            )

            if (effectiveTapeStyle == RaTapeStyle.ENGINEERING) {
                EngineeringAltitudeColumn(
                    currentValue = visualAltitudeMeters.toDouble(),
                    floors = floors,
                    targetAltitudeM = targetUiState?.targetHeightM,
                    targetType = targetUiState?.type,
                    targetReached = targetUiState?.reached == true,
                    successColor = successTint,
                    motionMode = motionMode,
                    palette = palette,
                    engineeringTheme = engineeringTheme,
                    roofM = profile.roofM,
                    modifier = Modifier.width(104.dp),
                )
            } else {
                AltitudeColumn(
                    currentValue = visualAltitudeMeters.toDouble(),
                    floors = floors,
                    targetAltitudeM = targetUiState?.targetHeightM,
                    targetType = targetUiState?.type,
                    targetReached = targetUiState?.reached == true,
                    successColor = successTint,
                    motionMode = motionMode,
                    densityLock = densityLock,
                    palette = palette,
                    engineeringTheme = engineeringTheme,
                    roofM = profile.roofM,
                    modifier = Modifier.width(104.dp),
                )
            }
        }

        targetUiState?.let { target ->
            val titleText = when (target.type) {
                RaTargetType.FLOOR_TARGET -> {
                    val base = stringResource(R.string.ra_target_banner_floor, target.floorNumber ?: 0)
                    target.shortName?.takeIf { it.isNotBlank() }?.let { "$base · $it" } ?: base
                }
                RaTargetType.POSITION_TARGET -> stringResource(R.string.ra_target_banner_position)
            }
            AlertBanner(
                title = titleText,
                value = if (target.reached) {
                    stringResource(R.string.ra_target_arrived)
                } else {
                    stringResource(R.string.ra_target_distance_meters, target.distanceM.roundToInt())
                },
                accent = if (target.reached) successTint else RaBrandAccent,
            )
        }

    }

    if (showP1Menu) {
        AlertDialog(
            onDismissRequest = { showP1Menu = false },
            title = { Text("Здание") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Состояние: ${completenessState.name}", color = completenessState.tint(MaterialTheme.colorScheme))
                    TextButton(
                        onClick = {
                            wizardResetNonce += 1
                            showNewBuildingWizard = true
                            showP1Menu = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BuildingFromFolderIcon(
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Новое здание")
                        }
                    }
                    TextButton(
                        onClick = {
                            showManualModelDialog = true
                            showP1Menu = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Из головы (ручная модель)") }
                    TextButton(
                        onClick = {
                            wizardResetNonce += 1
                            showEditBuildingWizard = true
                            showP1Menu = false
                        },
                        enabled = completenessState != BuildingCompletenessState.NONE,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Редактор здания") }
                    TextButton(
                        onClick = {
                            showLoadDialog = true
                            showP1Menu = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Загрузить") }
                    TextButton(
                        onClick = {
                            scope.launch {
                                ropeBuildingRepository.saveCurrentToLibrary()
                                val gps = context.tryReadLastKnownGps()
                                val savedId = ropeBuildingCatalogRepository.upsertBuildingFromProfile(
                                    profile = profile,
                                    gpsLat = gps?.latitude,
                                    gpsLon = gps?.longitude,
                                    gpsAccuracyM = gps?.accuracyM,
                                    gpsTimestampMillis = gps?.timeMillis,
                                )
                                ropeBuildingRepository.updateProfile { it.copy(catalogBuildingId = savedId) }
                                buildingHint = "Здание сохранено."
                            }
                            showP1Menu = false
                        },
                        enabled = completenessState != BuildingCompletenessState.NONE && profile.name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Сохранить") }
                    TextButton(
                        onClick = {
                            showDeleteConfirm = true
                            showP1Menu = false
                        },
                        enabled = !profile.catalogBuildingId.isNullOrBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Удалить из архива") }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showP1Menu = false }) { Text("Закрыть") }
            },
        )
    }

    if (showNewBuildingWizard) {
        AlertDialog(
            onDismissRequest = { showNewBuildingWizard = false },
            title = { Text("Новое здание") },
            text = {
                RopeNewBuildingWizard(
                    resetNonce = wizardResetNonce,
                    altitudeSample = altitude,
                    initialProfile = RopeBuildingProfile.Empty,
                    editorTitle = "Новое здание",
                    onCancel = { showNewBuildingWizard = false },
                    onFinished = { newProfile ->
                        scope.launch {
                            ropeBuildingRepository.updateProfile { newProfile }
                            buildingHint = "Профиль здания создан."
                        }
                        showNewBuildingWizard = false
                    },
                )
            },
            confirmButton = {},
            dismissButton = {},
        )
    }

    if (showEditBuildingWizard) {
        AlertDialog(
            onDismissRequest = { showEditBuildingWizard = false },
            title = { Text("Редактор здания") },
            text = {
                RopeNewBuildingWizard(
                    resetNonce = wizardResetNonce,
                    altitudeSample = altitude,
                    initialProfile = profile,
                    editorTitle = "Редактор здания",
                    onCancel = { showEditBuildingWizard = false },
                    onFinished = { editedProfile ->
                        scope.launch {
                            ropeBuildingRepository.updateProfile { editedProfile.copy(catalogBuildingId = profile.catalogBuildingId) }
                            buildingHint = "Профиль здания обновлен."
                        }
                        showEditBuildingWizard = false
                    },
                )
            },
            confirmButton = {},
            dismissButton = {},
        )
    }

    if (showManualModelDialog) {
        var nameDraft by remember { mutableStateOf(profile.name) }
        var floorsDraft by remember {
            mutableStateOf(
                profile.floorHeights.keys
                    .mapNotNull { it.toIntOrNull() }
                    .let { floors ->
                        if (floors.isEmpty()) "" else floors.size.toString()
                    },
            )
        }
        var floorHeightDraft by remember { mutableStateOf("3.0") }
        var hasZeroDraft by remember { mutableStateOf(profile.hasZeroFloor) }
        var roofDraft by remember { mutableStateOf(profile.roofM?.toString().orEmpty()) }
        var customHeightsDraft by remember { mutableStateOf("") }
        var hint by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showManualModelDialog = false },
            title = { Text("Создать из головы") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Название") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = floorsDraft,
                        onValueChange = { floorsDraft = it.filter { c -> c.isDigit() } },
                        label = { Text("Количество этажей") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = floorHeightDraft,
                        onValueChange = { floorHeightDraft = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                        label = { Text("Высота типового этажа, м") },
                        singleLine = true,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Есть нулевой этаж")
                        Switch(checked = hasZeroDraft, onCheckedChange = { hasZeroDraft = it })
                    }
                    OutlinedTextField(
                        value = roofDraft,
                        onValueChange = { roofDraft = it.filter { c -> c.isDigit() || c == '.' || c == ',' || c == '-' } },
                        label = { Text("Отметка верхней точки, м (опц.)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = customHeightsDraft,
                        onValueChange = { customHeightsDraft = it },
                        label = { Text("Индивидуальные высоты (этаж=м)") },
                        supportingText = { Text("Пример: 2=4.2;5=5.1") },
                    )
                    hint?.let {
                        Text(it, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val floorsCount = floorsDraft.toIntOrNull()?.coerceAtLeast(1)
                    val floorH = floorHeightDraft.replace(',', '.').toDoubleOrNull()
                    val roofInput = roofDraft.trim().takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDoubleOrNull()
                    val customStepHeights = parseManualFloorOverridesRa(customHeightsDraft)
                    if (floorsCount == null || floorH == null || floorH <= 0.5) {
                        hint = "Проверьте этажность и высоту этажа."
                        return@TextButton
                    }
                    if (customHeightsDraft.isNotBlank() && customStepHeights.isEmpty()) {
                        hint = "Формат: 2=4.2;5=5.1"
                        return@TextButton
                    }
                    val floorMap = linkedMapOf<String, Double>()
                    if (hasZeroDraft) {
                        var runningHeight = 0.0
                        for (floor in 0..floorsCount) {
                            if (floor == 0) {
                                floorMap[floor.toString()] = 0.0
                            } else {
                                runningHeight += customStepHeights[floor] ?: floorH
                                floorMap[floor.toString()] = runningHeight
                            }
                        }
                    } else {
                        var runningHeight = 0.0
                        for (idx in 1..floorsCount) {
                            if (idx == 1) {
                                floorMap[idx.toString()] = 0.0
                            } else {
                                runningHeight += customStepHeights[idx] ?: floorH
                                floorMap[idx.toString()] = runningHeight
                            }
                        }
                    }
                    val computedRoof = (floorMap.values.maxOrNull() ?: 0.0) + floorH
                    scope.launch {
                        ropeBuildingRepository.updateProfile { p ->
                            p.copy(
                                name = nameDraft.trim().ifEmpty { p.name },
                                floorHeights = floorMap,
                                hasZeroFloor = hasZeroDraft,
                                groundM = 0.0,
                                roofM = roofInput ?: computedRoof,
                            )
                        }
                        buildingHint = "Ручная модель здания создана."
                    }
                    showManualModelDialog = false
                }) { Text("Применить") }
            },
            dismissButton = {
                TextButton(onClick = { showManualModelDialog = false }) { Text("Отмена") }
            },
        )
    }

    if (showLoadDialog) {
        AlertDialog(
            onDismissRequest = { showLoadDialog = false },
            title = { Text("Загрузить здание") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (savedNames.isEmpty()) {
                        Text("Сохраненных зданий пока нет.")
                    } else {
                        OutlinedTextField(
                            value = loadSearchQuery,
                            onValueChange = { loadSearchQuery = it },
                            label = { Text("Поиск: название/адрес") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ArchiveSortMode.entries.forEach { mode ->
                                val active = mode == archiveSortMode
                                TextButton(onClick = { archiveSortMode = mode }) {
                                    Text(
                                        text = if (active) "• ${mode.label}" else mode.label,
                                        color = if (active) RaBrandAccent else palette.textSecondary,
                                    )
                                }
                            }
                        }
                        val sortedSummaries = when (archiveSortMode) {
                            ArchiveSortMode.Updated -> catalogSummaries.sortedByDescending { it.updatedAtMillis }
                            ArchiveSortMode.Frequency -> catalogSummaries
                                .sortedWith(
                                    compareByDescending<com.barra.core.model.RopeBuildingSummary> { it.useCount }
                                        .thenByDescending { it.lastUsedAtMillis },
                                )
                            ArchiveSortMode.Name -> catalogSummaries.sortedBy { it.name.lowercase() }
                            ArchiveSortMode.Floors -> catalogSummaries
                                .sortedWith(
                                    compareByDescending<com.barra.core.model.RopeBuildingSummary> { it.estFloorsCount ?: -1 }
                                        .thenBy { it.name.lowercase() },
                                )
                        }
                        val query = loadSearchQuery.trim().lowercase()
                        val visibleSummaries = if (query.isBlank()) {
                            sortedSummaries
                        } else {
                            sortedSummaries.filter { summary ->
                                summary.name.lowercase().contains(query) ||
                                    (summary.address?.lowercase()?.contains(query) == true)
                            }
                        }
                        if (visibleSummaries.isNotEmpty()) {
                            visibleSummaries.forEach { summary ->
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val loaded = ropeBuildingCatalogRepository.profileFromBuildingId(summary.id)
                                            if (loaded != null) {
                                                ropeBuildingCatalogRepository.markBuildingUsed(summary.id)
                                                ropeBuildingRepository.updateProfile {
                                                    loaded.copy(catalogBuildingId = summary.id)
                                                }
                                                buildingHint = "Здание загружено: ${summary.name}"
                                                selectedLoadBuildingId = summary.id
                                            } else {
                                                buildingHint = "Не удалось загрузить ${summary.name}"
                                            }
                                        }
                                        showLoadDialog = false
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (selectedLoadBuildingId == summary.id) 1.dp else 0.dp,
                                            color = if (selectedLoadBuildingId == summary.id) RaBrandAccent else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp),
                                        ),
                                ) {
                                    val state = summary.completenessState()
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(summary.name)
                                            Text(
                                                text = state.name,
                                                color = state.tint(MaterialTheme.colorScheme),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                        Text(
                                            text = "floors:${summary.estFloorsCount ?: "-"} · markers:${summary.markerCount} · uses:${summary.useCount}",
                                            color = palette.textSecondary,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Text(
                                            text = summary.address?.takeIf { it.isNotBlank() } ?: "Адрес: n/a",
                                            color = palette.textSecondary,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                        )
                                        Text(
                                            text = if (summary.gpsLat != null && summary.gpsLon != null) {
                                                "GPS: yes · %.5f, %.5f".format(summary.gpsLat, summary.gpsLon)
                                            } else {
                                                "GPS: no"
                                            },
                                            color = palette.textSecondary,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                        } else {
                            savedNames.forEach { name ->
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val ok = ropeBuildingRepository.loadFromLibrary(name)
                                            buildingHint = if (ok) "Здание загружено: $name" else "Не удалось загрузить $name"
                                        }
                                        showLoadDialog = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(name) }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showLoadDialog = false }) { Text("Закрыть") }
            },
        )
    }

    if (showDeleteConfirm) {
        val currentName = profile.name.ifBlank { "текущее здание" }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Удалить из архива") },
            text = { Text("Удалить \"$currentName\" из архива?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val id = profile.catalogBuildingId
                            if (!id.isNullOrBlank()) {
                                ropeBuildingCatalogRepository.deleteBuilding(id)
                                ropeBuildingRepository.updateProfile { RopeBuildingProfile.Empty }
                                buildingHint = "Здание удалено из архива."
                            }
                        }
                        showDeleteConfirm = false
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Отмена") }
            },
        )
    }

    LaunchedEffect(buildingHint) {
        val hint = buildingHint ?: return@LaunchedEffect
        Toast.makeText(context, hint, Toast.LENGTH_SHORT).show()
        buildingHint = null
    }

    if (showP2CalibrationDialog) {
        val floorsForDialog = floorsAbsDesc.ifEmpty { floors }
        val p2SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val applyP2Selection: (P2CalibrationSelection, Boolean) -> Unit = { rawSelection, closeSheet ->
            if (!p2CalibrationAllowed) {
                buildingHint = "Калибровка P2 доступна только в режиме RA (ROPE_ACTIVE)."
                if (closeSheet) showP2CalibrationDialog = false
            } else {
                // See inline P2 handler above: we use the raw pre-Kalman altitude as the
                // calibration anchor and ask the repository to re-sync Kalman to this value.
                val alt = raAltitudeState?.rawAltitudeMeters ?: altitude?.altitudeMeters
                if (alt == null) {
                    buildingHint = "Нет текущих данных высоты для калибровки."
                    if (closeSheet) showP2CalibrationDialog = false
                } else {
                    val floor = rawSelection.floorNumber ?: p2FloorDraft.toIntOrNull()
                    val selection = rawSelection.copy(floorNumber = floor)
                    val zBuildCalib = profileBuildHeightForCalibration(profile, selection, floorsAbsDesc)
                    if (zBuildCalib == null) {
                        buildingHint = "Не удалось определить высоту точки калибровки в системе здания."
                        if (closeSheet) showP2CalibrationDialog = false
                    } else {
                        scope.launch {
                            ropeBuildingRepository.updateProfile { p ->
                                p.copy(
                                    anchorM = alt,
                                    hasZeroFloor = p.hasZeroFloor || selection.floorNumber == 0 || selection.target == RopeCalibrationTarget.GROUND,
                                    raCoordinateSystem = RaCoordinateSystem.BUILDING,
                                    raCalibrationType = selection.target,
                                    raCalibSensorM = alt,
                                    raCalibBuildM = zBuildCalib,
                                )
                            }
                            barometerRepository.notifyRaCalibrationApplied(alt)
                            driftLastHintAtMs = System.currentTimeMillis()
                            DevCenterStore.appendLog(
                                "ra.calib.applied source=P2_DIALOG type=${selection.target.name} H=${"%.3f".format(Locale.US, alt)} Z=${"%.3f".format(Locale.US, zBuildCalib)}",
                            )
                            buildingHint = "Калибровка I'm here выполнена: RA в координатах здания."
                        }
                        if (closeSheet) showP2CalibrationDialog = false
                    }
                }
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showP2CalibrationDialog = false },
            sheetState = p2SheetState,
        ) {
            Text(
                text = "I'm here",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 380.dp, max = 500.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FloorPickerMiniScheme(
                        floors = floorsForDialog,
                        selectedFloor = p2Selection.floorNumber,
                        onSelectFloor = { selected ->
                            p2FloorDraft = selected.toString()
                            p2Selection = P2CalibrationSelection(RopeCalibrationTarget.FLOOR, selected)
                        },
                        onDoubleSelectFloor = { selected ->
                            p2FloorDraft = selected.toString()
                            val selection = P2CalibrationSelection(RopeCalibrationTarget.FLOOR, selected)
                            p2Selection = selection
                            applyP2Selection(selection, true)
                        },
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Выбери, где ты сейчас находишься в системе здания.")
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { p2Selection = P2CalibrationSelection(RopeCalibrationTarget.GROUND) },
                        ) { Text("Я на земле") }
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { p2Selection = P2CalibrationSelection(RopeCalibrationTarget.ROOF) },
                        ) { Text("Крыша") }
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                p2FloorDraft = "0"
                                p2Selection = P2CalibrationSelection(RopeCalibrationTarget.FLOOR, 0)
                            },
                        ) { Text("Нулевой этаж") }
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val floor = p2FloorDraft.toIntOrNull()
                                p2Selection = P2CalibrationSelection(RopeCalibrationTarget.FLOOR, floor)
                            },
                        ) { Text("Номер этажа") }
                        OutlinedTextField(
                            value = p2FloorDraft,
                            onValueChange = {
                                p2FloorDraft = it.filter { c -> c.isDigit() || c == '-' }
                                if (p2Selection.target == RopeCalibrationTarget.FLOOR) {
                                    p2Selection = p2Selection.copy(floorNumber = p2FloorDraft.toIntOrNull())
                                }
                            },
                            label = { Text("Этаж") },
                            singleLine = true,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { showP2CalibrationDialog = false }) { Text("Отмена") }
                TextButton(
                    onClick = { applyP2Selection(p2Selection, true) },
                ) { Text("Применить") }
            }
        }
    }

    if (showP3DurationDialog) {
        AlertDialog(
            onDismissRequest = { showP3DurationDialog = false },
            title = { Text("Rope active") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Выбери длительность активного режима Ra/Rope.")
                    settings.ropeQuickDurationsMinutes.sorted().forEach { minutes ->
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    powerModeController.startRopeActive(
                                        durationMillis = minutes * 60_000L,
                                        sourceScreen = PowerModeSourceScreen.RA,
                                        sourceAction = PowerModeSourceAction.CUSTOM_P3,
                                    )
                                }
                                showP3DurationDialog = false
                            },
                        ) {
                            Text("$minutes мин")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showP3DurationDialog = false }) { Text("Закрыть") }
            },
        )
    }

    if (showP4TargetDialog) {
        val floorsForDialog = floorsAbsDesc.ifEmpty { floors }
        val selectedTargetFloor = targetFloorDraft.toIntOrNull()
        val p4SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val applyFloorTarget: (Int, Boolean) -> Unit = { floorNum, closeSheet ->
            val targetHeightInstrument = floors.firstOrNull { it.number == floorNum }?.meters
            if (targetHeightInstrument == null) {
                buildingHint = "Не удалось определить высоту выбранного этажа."
            } else {
                scope.launch {
                    ropeBuildingRepository.updateProfile {
                        val set = (it.resolvedTargetFloorNumbers() + floorNum).distinct().sorted()
                        it.copy(
                            targetType = RaTargetType.FLOOR_TARGET,
                            targetFloorKey = floorNum.toString(),
                            targetFloorNumbers = set,
                            activeTargetFloorNumber = floorNum,
                            targetPositionM = targetHeightInstrument,
                        )
                    }
                }
                if (closeSheet) showP4TargetDialog = false
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showP4TargetDialog = false },
            sheetState = p4SheetState,
        ) {
            Text(
                text = "Goal / Target",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 380.dp, max = 500.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FloorPickerMiniScheme(
                        floors = floorsForDialog,
                        selectedFloor = selectedTargetFloor,
                        highlightFloor = profile.resolvedActiveTargetFloorNumber(),
                        onSelectFloor = { selected -> targetFloorDraft = selected.toString() },
                        onDoubleSelectFloor = { selected ->
                            targetFloorDraft = selected.toString()
                            applyFloorTarget(selected, true)
                        },
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = targetFloorDraft,
                            onValueChange = { targetFloorDraft = it.filter { c -> c.isDigit() || c == '-' } },
                            label = { Text("Этаж цели") },
                            singleLine = true,
                        )
                        OutlinedButton(
                            onClick = {
                                val floorNum = targetFloorDraft.toIntOrNull()
                                if (floorNum == null) {
                                    buildingHint = "Не удалось определить высоту выбранного этажа."
                                } else {
                                    applyFloorTarget(floorNum, false)
                                }
                            },
                        ) { Text("Добавить/выбрать цель по этажу") }
                        Text("Активная цель", color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            profile.resolvedTargetFloorNumbers().forEach { fn ->
                                val active = profile.resolvedActiveTargetFloorNumber() == fn
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            ropeBuildingRepository.updateProfile {
                                                it.copy(
                                                    activeTargetFloorNumber = fn,
                                                    targetFloorKey = fn.toString(),
                                                    targetType = RaTargetType.FLOOR_TARGET,
                                                )
                                            }
                                        }
                                    },
                                ) {
                                    val short = profile.targetShortNames[fn.toString()]
                                    Text(
                                        text = if (short.isNullOrBlank()) "FL $fn" else short,
                                        color = if (active) RaBrandAccent else palette.textSecondary,
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Автовыбор следующей цели",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Switch(
                                checked = profile.autoSelectNextTarget,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        ropeBuildingRepository.updateProfile { it.copy(autoSelectNextTarget = enabled) }
                                    }
                                },
                            )
                        }
                        OutlinedTextField(
                            value = targetNameFloorDraft,
                            onValueChange = { targetNameFloorDraft = it.filter { c -> c.isDigit() || c == '-' } },
                            label = { Text("Этаж для короткого имени") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = targetNameDraft,
                            onValueChange = { targetNameDraft = it.take(20) },
                            label = { Text("Короткое имя цели") },
                            singleLine = true,
                        )
                        OutlinedButton(
                            onClick = {
                                val floor = targetNameFloorDraft.toIntOrNull() ?: return@OutlinedButton
                                val value = targetNameDraft.trim()
                                scope.launch {
                                    ropeBuildingRepository.updateProfile {
                                        val map = it.targetShortNames.toMutableMap()
                                        if (value.isBlank()) map.remove(floor.toString()) else map[floor.toString()] = value
                                        it.copy(targetShortNames = map)
                                    }
                                }
                            },
                        ) { Text("Сохранить имя цели") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    ropeBuildingRepository.updateProfile {
                                        it.copy(
                                            targetType = RaTargetType.POSITION_TARGET,
                                            targetPositionM = raInstrumentM,
                                        )
                                    }
                                }
                                showP4TargetDialog = false
                            },
                        ) { Text("Сделать текущую позицию целью") }
                        OutlinedButton(
                            onClick = {
                                showP4TargetDialog = false
                                showP4SettingsDialog = true
                            },
                        ) { Text(stringResource(R.string.ra_target_settings_title)) }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    ropeBuildingRepository.updateProfile {
                                        it.copy(
                                            targetType = null,
                                            targetFloorKey = null,
                                            targetFloorNumbers = emptyList(),
                                            activeTargetFloorNumber = null,
                                            targetShortNames = emptyMap(),
                                            targetPositionM = null,
                                        )
                                    }
                                }
                                showP4TargetDialog = false
                            },
                            enabled = targetUiState != null,
                        ) { Text("Очистить цель") }
                        Text(
                            text = "Режим индикации: ${when (settings.targetSoundMode) {
                                TargetSoundMode.VOICE -> stringResource(R.string.ra_target_sound_voice)
                                TargetSoundMode.BEEP -> stringResource(R.string.ra_target_sound_beep)
                                TargetSoundMode.OFF -> stringResource(R.string.ra_target_sound_off)
                            }}",
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { showP4TargetDialog = false }) { Text("Закрыть") }
            }
        }
    }

    if (showP4SettingsDialog) {
        AlertDialog(
            onDismissRequest = { showP4SettingsDialog = false },
            title = { Text(stringResource(R.string.ra_target_settings_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.ra_target_settings_mode))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TargetSoundMode.entries.forEach { mode ->
                            val active = settings.targetSoundMode == mode
                            TextButton(onClick = { scope.launch { settingsRepository.setTargetSoundMode(mode) } }) {
                                Text(
                                    when (mode) {
                                        TargetSoundMode.VOICE -> stringResource(R.string.ra_target_sound_voice)
                                        TargetSoundMode.BEEP -> stringResource(R.string.ra_target_sound_beep)
                                        TargetSoundMode.OFF -> stringResource(R.string.ra_target_sound_off)
                                    },
                                    color = if (active) RaBrandAccent else palette.textSecondary,
                                )
                            }
                        }
                    }
                    Text(stringResource(R.string.ra_target_settings_voice_units))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TargetVoiceUnit.entries.forEach { unit ->
                            val active = settings.targetVoiceUnit == unit
                            TextButton(onClick = { scope.launch { settingsRepository.setTargetVoiceUnit(unit) } }) {
                                Text(
                                    when (unit) {
                                        TargetVoiceUnit.DISTANCE -> stringResource(R.string.ra_target_voice_units_distance)
                                        TargetVoiceUnit.FLOORS -> stringResource(R.string.ra_target_voice_units_floors)
                                    },
                                    color = if (active) RaBrandAccent else palette.textSecondary,
                                )
                            }
                        }
                    }
                    if (settings.targetVoiceUnit == TargetVoiceUnit.FLOORS) {
                        Text(stringResource(R.string.ra_target_settings_voice_floor_step))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 3).forEach { step ->
                                val active = settings.targetVoiceFloorStep == step
                                TextButton(onClick = { scope.launch { settingsRepository.setTargetVoiceFloorStep(step) } }) {
                                    Text(
                                        when (step) {
                                            1 -> stringResource(R.string.ra_target_voice_floor_step_each)
                                            2 -> stringResource(R.string.ra_target_voice_floor_step_second)
                                            else -> stringResource(R.string.ra_target_voice_floor_step_third)
                                        },
                                        color = if (active) RaBrandAccent else palette.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                    Text(stringResource(R.string.ra_target_settings_arrival))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f, 1f, 2f, 3f).forEach { value ->
                            val active = abs(settings.targetArrivalThresholdM - value) < 0.01f
                            TextButton(onClick = { scope.launch { settingsRepository.setTargetArrivalThresholdM(value) } }) {
                                Text(
                                    "${value}m",
                                    color = if (active) RaBrandAccent else palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showP4SettingsDialog = false }) { Text(stringResource(R.string.rope_close)) }
            },
        )
    }

    if (showRopeReminderDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Rope active") },
            text = {
                val remainingMin = ((powerModeState.ropeSessionRemainingMillis ?: 0L) / 60_000L).coerceAtLeast(0L)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Активный режим Ra/Rope всё ещё включён и расходует больше энергии.")
                    Text("Подтверди продолжение или вернись в ECO. Остаток текущего таймера: ${remainingMin} мин.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            powerModeController.startRopeActive(
                                durationMillis = settings.ropeShortSessionMinutes * 60_000L,
                                sourceScreen = PowerModeSourceScreen.RA,
                                sourceAction = PowerModeSourceAction.SHORT_P3,
                            )
                        }
                        showRopeReminderDialog = false
                    },
                ) { Text("Продлить") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            scope.launch { powerModeController.confirmContinuation() }
                            showRopeReminderDialog = false
                        },
                    ) { Text("До конца таймера") }
                    TextButton(
                        onClick = {
                            scope.launch {
                                powerModeController.returnToEco(
                                    sourceScreen = PowerModeSourceScreen.RA,
                                    sourceAction = PowerModeSourceAction.MANUAL_ECO,
                                )
                            }
                            showRopeReminderDialog = false
                        },
                    ) { Text("ECO") }
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloorPickerMiniScheme(
    floors: List<UiFloor>,
    selectedFloor: Int?,
    highlightFloor: Int? = null,
    visibleFloorsOnScreen: Int = 7,
    onSelectFloor: (Int) -> Unit,
    onDoubleSelectFloor: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val sortedFloors = remember(floors) { floors.sortedByDescending { it.number } }
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surface.copy(alpha = 0.92f))
            .border(1.dp, cs.outline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(8.dp),
    ) {
        val headerHeight = 26.dp
        val rowHeight = ((maxHeight - headerHeight) / visibleFloorsOnScreen).coerceIn(36.dp, 54.dp)
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Схема", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            val selectedLabel = selectedFloor?.let { "Выбран: этаж $it" } ?: "Выбран: —"
            val selectedMatchesTarget = selectedFloor != null && selectedFloor == highlightFloor
            val selectedAccent = when {
                selectedMatchesTarget -> cs.tertiary
                selectedFloor != null -> cs.primary
                else -> cs.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(selectedAccent.copy(alpha = 0.14f))
                    .border(1.dp, selectedAccent.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = selectedAccent,
                    maxLines = 1,
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(items = sortedFloors, key = { it.number }) { floor ->
                    val selected = floor.number == selectedFloor
                    val activeTarget = floor.number == highlightFloor
                    val bg = when {
                        selected -> cs.primary.copy(alpha = 0.20f)
                        activeTarget -> cs.tertiary.copy(alpha = 0.20f)
                        else -> cs.onSurface.copy(alpha = 0.06f)
                    }
                    val border = when {
                        selected -> cs.primary.copy(alpha = 0.80f)
                        activeTarget -> cs.tertiary.copy(alpha = 0.80f)
                        else -> cs.outline.copy(alpha = 0.35f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { onSelectFloor(floor.number) },
                                onDoubleClick = { onDoubleSelectFloor?.invoke(floor.number) },
                            )
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Этаж ${floor.number}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f м", floor.meters),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCard(buildingName: String, palette: RaPalette) {
    val cardShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.cardBorder, cardShape)
            .background(palette.cardBg, cardShape)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("BarRa · RA", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text(buildingName, color = palette.textPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {}, modifier = Modifier.height(38.dp)) { Text("Save") }
                OutlinedButton(onClick = {}, modifier = Modifier.height(38.dp)) { Text("Load") }
            }
        }
    }
}

@Composable
private fun FloorColumn(
    floors: List<UiFloor>,
    centerIndex: Float,
    targetIndex: Float?,
    targetType: RaTargetType?,
    targetReached: Boolean,
    successColor: Color,
    motionMode: RaMotionMode,
    densityLock: DensityLock,
    palette: RaPalette,
    engineeringTheme: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedCenterIndex by animateFloatAsState(
        targetValue = centerIndex,
        animationSpec = motionMode.tapeAnimationSpec(),
        label = "ra_floor_tape_center",
    )
    val rowHeight = 62.dp
    val interFloorGapHeight = 8.dp
    val laneSpacing = 4.dp
    var viewportHeightPx by remember { mutableIntStateOf(1) }
    val interFloorTickCount = when (densityLock) {
        DensityLock.Dense -> 5
        DensityLock.Normal -> 4
        DensityLock.Compact -> 2
        DensityLock.Auto -> when {
            viewportHeightPx > 1500 -> 5
            viewportHeightPx > 1100 -> 4
            viewportHeightPx > 800 -> 3
            else -> 2
        }
    }

    val ivStrong = if (engineeringTheme) RaTapeIvoryEngStrong else RaTapeIvoryBorderStrong
    val ivStroke = if (engineeringTheme) RaTapeIvoryEngStroke else RaTapeIvoryStroke
    val ivMuted = if (engineeringTheme) RaTapeIvoryEngMuted else RaTapeIvoryMuted
    val floorNumberIvory = if (engineeringTheme) RaTapeIvoryEngStrong else RaIvoryBorder
    val classicDayTape = palette.isLightTheme && !engineeringTheme
    val beamInk = if (classicDayTape) palette.centerReadoutInk else RaBrandAccent

    Column(modifier = modifier) {
        Text("FLOOR", color = palette.textSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
        val tapeShape = RaGlassShape
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(raTapeGlassModifier(tapeShape, palette, engineeringTheme))
                .onSizeChanged { viewportHeightPx = it.height }
                .padding(vertical = 6.dp),
        ) {
            val rowHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) { rowHeight.roundToPx().toFloat() }
            val interFloorGapPx = with(androidx.compose.ui.platform.LocalDensity.current) { interFloorGapHeight.roundToPx().toFloat() }
            val laneSpacingPx = with(androidx.compose.ui.platform.LocalDensity.current) { laneSpacing.roundToPx().toFloat() }
            // Pitch between adjacent floor centers includes floor row + decorative gap row + outer spacings.
            val floorPitchPx = rowHeightPx + interFloorGapPx + laneSpacingPx * 2f
            val yOffset = viewportHeightPx / 2f - (animatedCenterIndex * floorPitchPx + rowHeightPx / 2f)
            val targetBugY = targetIndex?.let { viewportHeightPx / 2f + ((it - animatedCenterIndex) * floorPitchPx) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, yOffset.roundToInt()) },
                verticalArrangement = Arrangement.spacedBy(laneSpacing),
            ) {
                floors.forEachIndexed { index, floor ->
                    val distance = abs(index - animatedCenterIndex)
                    val alpha = (1f - (distance / 5f)).coerceIn(0.52f, 1f)
                    val scale = (1f - (distance / 14f)).coerceIn(0.93f, 1f)
                    val active = abs(index - animatedCenterIndex) < 0.45f
                    val inactiveRowBg = if (palette.isLightTheme) {
                        Color.Black.copy(alpha = 0.06f)
                    } else {
                        Color.White.copy(alpha = 0.10f)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .padding(horizontal = 6.dp)
                            .graphicsLayer {
                                this.alpha = alpha
                                scaleX = scale
                                scaleY = scale
                            }
                            .border(
                                1.dp,
                                if (classicDayTape) {
                                    if (active) RaFrameGray else palette.cardBorder
                                } else {
                                    if (active) ivStrong else ivMuted
                                },
                                RoundedCornerShape(12.dp),
                            )
                            .background(if (active) RaFrameGray.copy(alpha = 0.16f) else inactiveRowBg, RoundedCornerShape(12.dp))
                            .clickable { onSelect(floor.number) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (active) 16.dp else 10.dp)
                                    .height(1.dp)
                                    .background(
                                        if (classicDayTape) {
                                            if (active) palette.centerReadoutInk else Color(0xFF6B7789)
                                        } else {
                                            if (active) RaBrandAccent else ivStroke
                                        },
                                    ),
                            )
                            Text(
                                floor.number.toString(),
                                color = if (classicDayTape) palette.textPrimary else floorNumberIvory,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Box(
                                modifier = Modifier
                                    .width(if (active) 16.dp else 10.dp)
                                    .height(1.dp)
                                    .background(
                                        if (classicDayTape) {
                                            if (active) palette.centerReadoutInk else Color(0xFF6B7789)
                                        } else {
                                            if (active) RaBrandAccent else ivStroke
                                        },
                                    ),
                            )
                        }
                    }
                    if (index < floors.lastIndex) {
                        val isNearCenterGap = abs((index + 0.5f) - animatedCenterIndex) < 0.75f
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(interFloorGapHeight)
                                .padding(horizontal = 14.dp)
                                .graphicsLayer {
                                    this.alpha = if (isNearCenterGap) 0.9f else 0.5f
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            repeat(interFloorTickCount) { tick ->
                                val major = tick == interFloorTickCount / 2
                                Box(
                                    modifier = Modifier
                                        .width(if (major) 10.dp else 6.dp)
                                        .height(1.dp)
                                        .background(
                                            if (classicDayTape) {
                                                if (isNearCenterGap && major) palette.centerReadoutInk else Color(0xFF5A6575)
                                            } else {
                                                if (isNearCenterGap && major) RaBrandAccent else ivMuted
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
            // “You are here” beam — classic day uses deep gray; night keeps brand amber.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(20.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                beamInk.copy(alpha = 0f),
                                beamInk.copy(alpha = if (classicDayTape) 0.14f else 0.18f),
                                beamInk.copy(alpha = 0f),
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(beamInk),
            )
            if (targetBugY != null && targetBugY in -24f..(viewportHeightPx + 24f)) {
                val targetColor = if (targetReached) successColor else RaBrandAccent
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(0, (targetBugY - 11.dp.roundToPx()).roundToInt()) }
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SideTriangle(
                        color = targetColor,
                        direction = TriangleDirection.Right,
                        modifier = Modifier.size(width = 12.dp, height = 20.dp),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(targetColor.copy(alpha = 0.55f)),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(targetColor.copy(alpha = 0.14f))
                            .border(1.dp, targetColor.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = when (targetType) {
                                RaTargetType.FLOOR_TARGET -> "FL"
                                RaTargetType.POSITION_TARGET -> "POS"
                                null -> ""
                            },
                            color = targetColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            EdgeFadeOverlay(backgroundColor = palette.tapeBgMid)
        }
    }
}

@Composable
private fun AltitudeColumn(
    currentValue: Double,
    floors: List<UiFloor>,
    targetAltitudeM: Double?,
    targetType: RaTargetType?,
    targetReached: Boolean,
    successColor: Color,
    motionMode: RaMotionMode,
    densityLock: DensityLock,
    palette: RaPalette,
    engineeringTheme: Boolean,
    roofM: Double? = null,
    modifier: Modifier = Modifier,
) {
    val buildingTopM = (roofM ?: floors.firstOrNull()?.meters)?.toFloat()
    val buildingBottomM = floors.lastOrNull()?.meters?.toFloat()
    Column(modifier = modifier) {
        Text("ALTITUDE", color = palette.textSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
        VerticalAltitudeLimb(
            visualAltitudeMeters = currentValue.toFloat(),
            metersPerFloorHint = estimateMetersPerFloor(floors),
            targetAltitudeMeters = targetAltitudeM?.toFloat(),
            targetType = targetType,
            targetReached = targetReached,
            successColor = successColor,
            motionMode = motionMode,
            densityLock = densityLock,
            palette = palette,
            engineeringTheme = engineeringTheme,
            buildingBottomM = buildingBottomM,
            buildingTopM = buildingTopM,
            modifier = Modifier.fillMaxHeight(),
        )
    }
}

@Composable
private fun VerticalAltitudeLimb(
    visualAltitudeMeters: Float,
    metersPerFloorHint: Float,
    targetAltitudeMeters: Float?,
    targetType: RaTargetType?,
    targetReached: Boolean,
    successColor: Color,
    motionMode: RaMotionMode,
    densityLock: DensityLock,
    palette: RaPalette,
    engineeringTheme: Boolean,
    buildingBottomM: Float? = null,
    buildingTopM: Float? = null,
    modifier: Modifier = Modifier,
) {
    val animatedAltitude by animateFloatAsState(
        targetValue = visualAltitudeMeters,
        animationSpec = motionMode.tapeAnimationSpec(),
        label = "ra_altitude_limb_visual",
    )
    var viewportHeightPx by remember { mutableIntStateOf(1) }
    val floorRowHeightPx = with(LocalDensity.current) { 62.dp.toPx() }
    val pixelsPerMeter = remember(densityLock, viewportHeightPx) {
        altitudePixelsPerMeter(densityLock, viewportHeightPx)
    }
    val floorAlignedPixelsPerMeter = remember(metersPerFloorHint, floorRowHeightPx) {
        (floorRowHeightPx / metersPerFloorHint.coerceAtLeast(1f)).coerceIn(10f, 44f)
    }
    val effectivePixelsPerMeter = max(pixelsPerMeter, floorAlignedPixelsPerMeter)
    val visibleMeters = (viewportHeightPx / effectivePixelsPerMeter).coerceAtLeast(1f)
    val majorStepMeters = remember(visibleMeters, metersPerFloorHint) {
        selectMajorStepMeters(
            visibleMeters = visibleMeters,
            metersPerFloorHint = metersPerFloorHint,
        )
    }
    val minorStepMeters = remember(majorStepMeters) { selectMinorStepMeters(majorStepMeters) }
    val stableBaseTickMeters = floor(animatedAltitude / majorStepMeters) * majorStepMeters
    val offsetPx = (animatedAltitude - stableBaseTickMeters) * effectivePixelsPerMeter

    val classicDayTape = palette.isLightTheme && !engineeringTheme
    val beamInk = if (classicDayTape) palette.centerReadoutInk else RaBrandAccent
    val cs = MaterialTheme.colorScheme
    val tickMajorInk = when {
        engineeringTheme -> RaTapeIvoryEngStrong
        classicDayTape -> palette.textPrimary
        else -> RaIvoryBorder
    }
    val tickMinorInk = when {
        engineeringTheme -> RaTapeIvoryEngStroke
        classicDayTape -> palette.tickColor
        else -> RaTapeIvoryStroke
    }

    Box(
        modifier = modifier
            .then(raTapeGlassModifier(RaGlassShape, palette, engineeringTheme))
            .onSizeChanged { viewportHeightPx = it.height }
            .padding(vertical = 10.dp, horizontal = 8.dp),
    ) {
        val centerYPx = viewportHeightPx / 2f
        val targetBugY = targetAltitudeMeters?.let { target ->
            val rawDeltaPx = (target - animatedAltitude) * effectivePixelsPerMeter
            centerYPx - rawDeltaPx
        }
        val tickCount = (((viewportHeightPx / effectivePixelsPerMeter) / minorStepMeters).toInt() + 16).coerceAtLeast(32)
        val centerTickIndex = tickCount / 2
        val ticks = remember(stableBaseTickMeters, tickCount, minorStepMeters) {
            (-centerTickIndex..centerTickIndex).map { idx ->
                stableBaseTickMeters + idx * minorStepMeters
            }
        }

        // Pad the building extent by a couple of meters so edge floors still show
        // a tick when the user hovers just above / below them, but don't bother
        // drawing "infinity" of ticks beyond the building.
        val rangeMargin = 2f
        val minAllowedTick = buildingBottomM?.let { it - rangeMargin }
        val maxAllowedTick = buildingTopM?.let { it + rangeMargin }
        ticks.forEach { tickMeters ->
            val yPx = centerYPx - ((tickMeters - stableBaseTickMeters) * effectivePixelsPerMeter - offsetPx)
            if (yPx < -20f || yPx > viewportHeightPx + 20f) return@forEach
            if (minAllowedTick != null && tickMeters < minAllowedTick) return@forEach
            if (maxAllowedTick != null && tickMeters > maxAllowedTick) return@forEach

            val distanceMeters = abs(tickMeters - animatedAltitude)
            val focusAlpha = (1f - (distanceMeters / (majorStepMeters * 2.6f))).coerceIn(0.55f, 1f)
            val isMajor = isAlmostMultiple(tickMeters, majorStepMeters)
            val isMinorVisible = !isMajor && isAlmostMultiple(tickMeters, minorStepMeters)
            if (!isMajor && !isMinorVisible) return@forEach

            Row(
                modifier = Modifier
                    .offset { IntOffset(0, yPx.roundToInt()) }
                    .height(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val majorTickColor = when {
                    !classicDayTape -> tickMajorInk.copy(alpha = focusAlpha)
                    distanceMeters < minorStepMeters * 0.6f ->
                        palette.centerReadoutInk.copy(alpha = focusAlpha)
                    else -> palette.textPrimary.copy(alpha = focusAlpha)
                }
                val minorTickColor = when {
                    !classicDayTape -> tickMinorInk.copy(alpha = focusAlpha * 0.85f)
                    else -> palette.tickColor.copy(alpha = focusAlpha * 0.85f)
                }
                Box(
                    modifier = Modifier
                        .width(if (isMajor) 17.dp else 9.dp)
                        .height(1.dp)
                        .background(
                            if (isMajor) majorTickColor else minorTickColor,
                        ),
                )
                if (isMajor) {
                    // Only even metre ticks get a numeric label; odd metres
                    // are just a bare tick so the tape reads cleaner at a
                    // glance. We still honour the major-step granularity
                    // for "major-ness" (so the 20-px tick bar is drawn),
                    // we just suppress the number for odd values.
                    val tickInt = tickMeters.roundToInt()
                    if (tickInt % 2 == 0) {
                        Text(
                            text = tickInt.toString(),
                            color = majorTickColor,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
        }

        // Centre crosshair beam — classic day: deep gray; otherwise brand amber.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(24.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            beamInk.copy(alpha = 0f),
                            beamInk.copy(alpha = if (classicDayTape) 0.14f else 0.18f),
                            beamInk.copy(alpha = 0f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(2.dp)
                .background(beamInk),
        )
        if (targetBugY != null && targetBugY in -24f..(viewportHeightPx + 24f)) {
            val targetColor = if (targetReached) successColor else RaBrandAccent
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(0, (targetBugY - 10.dp.roundToPx()).roundToInt()) }
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(targetColor.copy(alpha = 0.14f))
                        .border(1.dp, targetColor.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = when (targetType) {
                            RaTargetType.FLOOR_TARGET -> "FL"
                            RaTargetType.POSITION_TARGET -> "POS"
                            null -> ""
                        },
                        color = targetColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(targetColor.copy(alpha = 0.55f)),
                )
                SideTriangle(
                    color = targetColor,
                    direction = TriangleDirection.Left,
                    modifier = Modifier.size(width = 12.dp, height = 20.dp),
                )
            }
        }
        EdgeFadeOverlay(backgroundColor = palette.tapeBgMid)
    }
}

// ---------------------------------------------------------------------------
// Engineering tape variants (switchable via AppSettings.raTapeStyle):
// schematic building-facade look with strict clipping and no alpha fade.
// ---------------------------------------------------------------------------

@Composable
private fun EngineeringFloorColumn(
    floors: List<UiFloor>,
    centerIndex: Float,
    targetIndex: Float?,
    targetType: RaTargetType?,
    targetReached: Boolean,
    successColor: Color,
    motionMode: RaMotionMode,
    palette: RaPalette,
    engineeringTheme: Boolean,
    hasRoof: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedCenterIndex by animateFloatAsState(
        targetValue = centerIndex,
        animationSpec = motionMode.tapeAnimationSpec(),
        label = "ra_eng_floor_tape_center",
    )
    val rowHeight = 56.dp
    val interFloorGapHeight = 2.dp
    var viewportHeightPx by remember { mutableIntStateOf(1) }
    val cs = MaterialTheme.colorScheme
    val accent = motionMode.accentColor(cs.primary, cs.outline)
    val inkStrong = if (engineeringTheme) RaTapeIvoryEngStrong else RaTapeIvoryBorderStrong
    val inkMuted = if (engineeringTheme) RaTapeIvoryEngMuted else RaTapeIvoryMuted
    /** Engineering blueprint theme: window mullions half as bright (2× darker) vs shaft ink. */
    val facadeWindowInk = if (engineeringTheme) {
        Color(
            red = inkStrong.red * 0.5f,
            green = inkStrong.green * 0.5f,
            blue = inkStrong.blue * 0.5f,
            alpha = inkStrong.alpha,
        )
    } else {
        inkStrong
    }
    val paper = if (palette.isLightTheme) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.08f)

    Column(modifier = modifier) {
        Text(
            "FLOOR",
            color = palette.textSecondary,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
        )
        val tapeShape = RaGlassShape
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(
                    if (engineeringTheme) {
                        Modifier.shadow(
                            elevation = 12.dp,
                            shape = tapeShape,
                            ambientColor = Color.Black.copy(alpha = 0.22f),
                            spotColor = Color.Black.copy(alpha = 0.18f),
                        )
                    } else {
                        Modifier
                    },
                )
                .then(raTapeGlassModifier(tapeShape, palette, engineeringTheme))
                .onSizeChanged { viewportHeightPx = it.height }
                .padding(4.dp),
        ) {
            val rowHeightPx = with(LocalDensity.current) { rowHeight.roundToPx().toFloat() }
            val interFloorGapPx = with(LocalDensity.current) { interFloorGapHeight.roundToPx().toFloat() }
            val floorPitchPx = rowHeightPx + interFloorGapPx
            val roofCapHeight = 20.dp
            val roofCapHeightPx = if (hasRoof) {
                with(LocalDensity.current) { roofCapHeight.roundToPx().toFloat() }
            } else 0f
            // yOffset positions the stacking column so that `animatedCenterIndex` (a fractional
            // index over the `floors` list) lands on the viewport's vertical centre. The roof cap
            // sits above floor[0] in the same column and would otherwise push every floor down,
            // making the centre marker land on the ceiling of the top floor instead of its body.
            // We compensate by shifting the whole column up by the roof cap height.
            val yOffset = viewportHeightPx / 2f -
                (roofCapHeightPx + animatedCenterIndex * floorPitchPx + rowHeightPx / 2f)
            val targetBugY = targetIndex?.let { viewportHeightPx / 2f + ((it - animatedCenterIndex) * floorPitchPx) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, yOffset.roundToInt()) },
            ) {
                // Roof cap sits just above the top floor (floors are passed descending,
                // so index 0 == top floor). We anchor it to the same stacking column to
                // make it scroll together with the building.
                if (hasRoof && floors.isNotEmpty()) {
                    FacadeRoofCap(
                        label = "R1",
                        ink = inkStrong,
                        paper = paper,
                        insetEnd = 32.dp,
                        height = roofCapHeight,
                    )
                }
                floors.forEachIndexed { index, floor ->
                    val active = abs(index - animatedCenterIndex) < 0.45f
                    FacadeFloorCell(
                        number = floor.number,
                        active = active,
                        accent = accent,
                        ink = inkStrong,
                        inkMuted = inkMuted,
                        windowInk = facadeWindowInk,
                        paper = paper,
                        height = rowHeight,
                        onClick = { onSelect(floor.number) },
                    )
                    if (index < floors.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(interFloorGapHeight)
                                .padding(horizontal = 2.dp)
                                .background(inkMuted),
                        )
                    }
                }
            }
            // Amber "you-are-here" beam — matches the aviation tapes.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(RaBrandAccent),
            )
            if (targetBugY != null && targetBugY in 0f..viewportHeightPx.toFloat()) {
                val targetColor = if (targetReached) successColor else RaBrandAccent
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(0, (targetBugY - 9.dp.roundToPx()).roundToInt()) }
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .background(targetColor.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                            .border(1.dp, targetColor, RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = when (targetType) {
                                RaTargetType.FLOOR_TARGET -> "FL"
                                RaTargetType.POSITION_TARGET -> "POS"
                                null -> ""
                            },
                            color = targetColor,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FacadeFloorCell(
    number: Int,
    active: Boolean,
    accent: Color,
    ink: Color,
    inkMuted: Color,
    windowInk: Color,
    paper: Color,
    height: Dp,
    onClick: () -> Unit,
) {
    val fill = if (active) accent.copy(alpha = 0.22f) else paper
    val border = if (active) accent else ink
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 2.dp)
            .background(fill, RoundedCornerShape(2.dp))
            .border(1.dp, border, RoundedCornerShape(2.dp))
            .clickable { onClick() },
    ) {
        if (number >= 1) {
            Row(modifier = Modifier.fillMaxSize()) {
                FacadeWindowBay(
                    ink = windowInk,
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                )
                FacadeShaftWithNumber(
                    number = number,
                    ink = ink,
                    inkMuted = inkMuted,
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                        .padding(start = 2.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = number.toString(),
                    color = ink,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}

/**
 * Single window bay: one pair of "panes" with a cross mullion
 * (vertical + horizontal frame bar), imitating a simple window like on a
 * blueprint / facade drawing.
 */
@Composable
private fun FacadeWindowBay(ink: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        repeat(2) {
            FacadeWindowGlyph(
                ink = ink,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun FacadeWindowGlyph(ink: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.border(1.dp, ink, RoundedCornerShape(1.dp))) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(1.dp)
                .background(ink),
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .width(1.dp)
                .background(ink),
        )
    }
}

/**
 * Dashed rectangle (the elevator shaft on the facade) with the floor number
 * drawn inside. Kept per-cell so the tape scrolls with strict clipping.
 */
@Composable
private fun FacadeShaftWithNumber(
    number: Int,
    ink: Color,
    inkMuted: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        val cornerRadiusDp = 2.dp
        val density = LocalDensity.current
        val strokePx = with(density) { 1.dp.toPx() }
        val cornerPx = with(density) { cornerRadiusDp.toPx() }
        val dashOnPx = with(density) { 3.dp.toPx() }
        val dashOffPx = with(density) { 2.dp.toPx() }
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = inkMuted,
                size = size,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(
                    width = strokePx,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOnPx, dashOffPx), 0f),
                ),
            )
        }
        Text(
            text = number.toString(),
            color = ink,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

/**
 * Little tiered roof block drawn above the top floor (e.g. R1 / R2 cap).
 * Offset from the right edge to match the stepped skyline on the blueprint.
 */
@Composable
private fun FacadeRoofCap(
    label: String,
    ink: Color,
    paper: Color,
    insetEnd: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(end = insetEnd),
        horizontalArrangement = Arrangement.End,
    ) {
        Box(
            modifier = Modifier
                .height(height)
                .fillMaxWidth(0.42f)
                .background(paper)
                .border(1.dp, ink),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = ink,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun EngineeringAltitudeColumn(
    currentValue: Double,
    floors: List<UiFloor>,
    targetAltitudeM: Double?,
    targetType: RaTargetType?,
    targetReached: Boolean,
    successColor: Color,
    motionMode: RaMotionMode,
    palette: RaPalette,
    engineeringTheme: Boolean,
    roofM: Double? = null,
    modifier: Modifier = Modifier,
) {
    val animatedAltitude by animateFloatAsState(
        targetValue = currentValue.toFloat(),
        animationSpec = motionMode.tapeAnimationSpec(),
        label = "ra_eng_altitude_limb_visual",
    )
    var viewportHeightPx by remember { mutableIntStateOf(1) }
    val metersPerFloor = estimateMetersPerFloor(floors).coerceAtLeast(1f)
    val floorRowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }
    val effectivePixelsPerMeter = (floorRowHeightPx / metersPerFloor).coerceIn(20f, 56f)
    val majorStepMeters = 1f
    val minorStepMeters = 0.25f
    val stableBaseTickMeters = floor(animatedAltitude / majorStepMeters) * majorStepMeters
    val offsetPx = (animatedAltitude - stableBaseTickMeters) * effectivePixelsPerMeter
    val tickMajorIvory = if (engineeringTheme) RaTapeIvoryEngStrong else RaIvoryBorder
    val wallColor = if (engineeringTheme) RaTapeIvoryEngMuted else RaTapeIvoryMuted
    val classicDayTape = palette.isLightTheme && !engineeringTheme

    Column(modifier = modifier) {
        Text(
            "ALTITUDE",
            color = palette.textSecondary,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
        )
        val shape = RaGlassShape
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(
                    if (engineeringTheme) {
                        Modifier.shadow(
                            elevation = 12.dp,
                            shape = shape,
                            ambientColor = Color.Black.copy(alpha = 0.22f),
                            spotColor = Color.Black.copy(alpha = 0.18f),
                        )
                    } else {
                        Modifier
                    },
                )
                .then(raTapeGlassModifier(shape, palette, engineeringTheme))
                .onSizeChanged { viewportHeightPx = it.height }
                .padding(vertical = 8.dp, horizontal = 6.dp),
        ) {
            val beamInk = if (classicDayTape) palette.centerReadoutInk else RaBrandAccent
            val majorTickColor = if (classicDayTape) palette.textPrimary else tickMajorIvory
            val minorTickColor = if (classicDayTape) palette.tickColor else wallColor
            val centerYPx = viewportHeightPx / 2f
            val targetBugY = targetAltitudeM?.let { target ->
                val rawDeltaPx = (target.toFloat() - animatedAltitude) * effectivePixelsPerMeter
                centerYPx - rawDeltaPx
            }
            val tickCount = (((viewportHeightPx / effectivePixelsPerMeter) / minorStepMeters).toInt() + 16).coerceAtLeast(32)
            val centerTickIndex = tickCount / 2
            val ticks = (-centerTickIndex..centerTickIndex).map { idx ->
                stableBaseTickMeters + idx * minorStepMeters
            }
            // Clip the scale to the real building extent (ground floor down, roof or
            // top floor up) with a small margin so edge floors still get a tick
            // when hovered. This prevents drawing "infinite" meters for a short
            // building like 7 floors ~= 20m, giving the scale more breathing room
            // and better readability.
            val rangeMargin = 2f
            val buildingTopM = (roofM ?: floors.firstOrNull()?.meters)?.toFloat()
            val buildingBottomM = floors.lastOrNull()?.meters?.toFloat()
            val minAllowedTick = buildingBottomM?.let { it - rangeMargin }
            val maxAllowedTick = buildingTopM?.let { it + rangeMargin }
            ticks.forEach { tickMeters ->
                val yPx = centerYPx - ((tickMeters - stableBaseTickMeters) * effectivePixelsPerMeter - offsetPx)
                if (yPx < -10f || yPx > viewportHeightPx + 10f) return@forEach
                if (minAllowedTick != null && tickMeters < minAllowedTick) return@forEach
                if (maxAllowedTick != null && tickMeters > maxAllowedTick) return@forEach
                val isMajor = isAlmostMultiple(tickMeters, majorStepMeters)
                val isMinor = !isMajor && isAlmostMultiple(tickMeters, minorStepMeters)
                if (!isMajor && !isMinor) return@forEach
                Row(
                    modifier = Modifier
                        .offset { IntOffset(0, yPx.roundToInt()) }
                        .height(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (isMajor) 19.dp else 11.dp)
                            .height(1.dp)
                            .background(if (isMajor) majorTickColor else minorTickColor),
                    )
                    if (isMajor) {
                        // Even metres get a big number, odd metres stay as
                        // a bare tick — matches the aviation altitude tape
                        // so the two styles agree on what's labelled.
                        val tickInt = tickMeters.roundToInt()
                        if (tickInt % 2 == 0) {
                            Text(
                                text = tickInt.toString(),
                                color = majorTickColor,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(beamInk),
            )
            if (targetBugY != null && targetBugY in 0f..viewportHeightPx.toFloat()) {
                val targetColor = if (targetReached) successColor else RaBrandAccent
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(0, (targetBugY - 8.dp.roundToPx()).roundToInt()) }
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .background(targetColor.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                            .border(1.dp, targetColor, RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = when (targetType) {
                                RaTargetType.FLOOR_TARGET -> "FL"
                                RaTargetType.POSITION_TARGET -> "POS"
                                null -> ""
                            },
                            color = targetColor,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

private fun altitudePixelsPerMeter(
    densityLock: DensityLock,
    viewportHeightPx: Int,
): Float = when (densityLock) {
    DensityLock.Dense -> 18f
    DensityLock.Normal -> 14f
    DensityLock.Compact -> 10f
    DensityLock.Auto -> when {
        viewportHeightPx > 1500 -> 20f
        viewportHeightPx > 1100 -> 16f
        viewportHeightPx > 800 -> 13f
        else -> 10f
    }
}

private fun estimateMetersPerFloor(floors: List<UiFloor>): Float {
    if (floors.size < 2) return 3f
    val diffs = floors
        .zipWithNext()
        .mapNotNull { (a, b) ->
            val floorDiff = abs(a.number - b.number)
            if (floorDiff == 0) return@mapNotNull null
            abs(a.meters - b.meters).toFloat() / floorDiff.toFloat()
        }
        .filter { it in 1.5f..8f }
    if (diffs.isEmpty()) return 3f
    return diffs.average().toFloat().coerceIn(2f, 6f)
}

private fun selectMajorStepMeters(
    visibleMeters: Float,
    metersPerFloorHint: Float,
): Float {
    val pretty = listOf(1f, 2f, 5f, 10f, 20f, 50f, 100f)
    val preferredByFloor = when {
        metersPerFloorHint <= 2.6f -> 1f
        metersPerFloorHint <= 5.2f -> 2f
        metersPerFloorHint <= 9.5f -> 5f
        else -> 10f
    }
    var best = 10f
    var bestScore = Float.MAX_VALUE
    pretty.forEach { step ->
        val count = visibleMeters / step
        val penalty = when {
            count < 5f -> 50f + (5f - count) * 8f
            count > 9f -> 50f + (count - 9f) * 8f
            else -> 0f
        }
        val floorPenalty = abs(step - preferredByFloor) * 1.4f
        val score = penalty + abs(count - 7f) + floorPenalty
        if (score < bestScore) {
            bestScore = score
            best = step
        }
    }
    return best
}

private fun selectMinorStepMeters(majorStepMeters: Float): Float = when {
    majorStepMeters >= 100f -> 20f
    majorStepMeters >= 50f -> 10f
    majorStepMeters >= 20f -> 5f
    majorStepMeters >= 10f -> 2f
    majorStepMeters >= 5f -> 1f
    else -> 1f
}

private fun isAlmostMultiple(value: Float, step: Float): Boolean {
    if (step <= 0f) return false
    val q = value / step
    return abs(q - q.roundToInt()) < 0.0001f
}

private fun altitudeToFloorTapeIndex(
    floorsDesc: List<UiFloor>,
    altitudeMeters: Double,
): Float {
    if (floorsDesc.isEmpty()) return 0f
    if (floorsDesc.size == 1) return 0f
    if (altitudeMeters >= floorsDesc.first().meters) return 0f
    if (altitudeMeters <= floorsDesc.last().meters) return (floorsDesc.lastIndex).toFloat()
    for (i in 0 until floorsDesc.lastIndex) {
        val upper = floorsDesc[i].meters
        val lower = floorsDesc[i + 1].meters
        if (altitudeMeters <= upper && altitudeMeters >= lower) {
            val span = (upper - lower).coerceAtLeast(0.001)
            val frac = ((upper - altitudeMeters) / span).toFloat().coerceIn(0f, 1f)
            return i + frac
        }
    }
    return 0f
}

@Composable
private fun CenterMarker(
    floorValue: Int,
    altitudeValue: Double,
    coordinateSystem: RaCoordinateSystem,
    motionMode: RaMotionMode,
    palette: RaPalette,
    engineeringTheme: Boolean,
    buildingState: BuildingCompletenessState,
    onP1Click: () -> Unit,
    buildingModeEnabled: Boolean,
    p2StatusLabel: String,
    onP2Click: () -> Unit,
    onP2DoubleClick: () -> Unit,
    onP2LongClick: () -> Unit,
    powerMode: PowerMode,
    ropeRemainingMillis: Long?,
    ropeAwaitingConfirmation: Boolean,
    successColor: Color,
    onP3Click: () -> Unit,
    onP3DoubleClick: () -> Unit,
    onP3LongClick: () -> Unit,
    targetState: TargetUiState?,
    onP4Click: () -> Unit,
    onP4LongClick: (() -> Unit)? = null,
    devFilterHudEnabled: Boolean = false,
    raAltitudeState: RaAltitudeState? = null,
    raPipelineActive: Boolean = false,
    diagAltitudeHistoryM: List<Double> = emptyList(),
    appSettings: AppSettings? = null,
    settingsRepository: SettingsRepository? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val accent = motionMode.accentColor(cs.primary, cs.outline)
    var selectedP by remember { mutableIntStateOf(1) }
    val animatedFloor by animateIntAsState(
        targetValue = floorValue,
        animationSpec = motionMode.centerIntAnimationSpec(),
        label = "ra_floor_anim",
    )
    val animatedAltitude by animateFloatAsState(
        targetValue = altitudeValue.toFloat(),
        animationSpec = motionMode.tapeAnimationSpec(),
        label = "ra_alt_anim",
    )
    var devFilterLegendOpen by remember { mutableStateOf(false) }
    var devFilterMenuExpanded by remember { mutableStateOf(false) }
    val p3Color = when (powerMode) {
        PowerMode.ECO -> palette.textSecondary
        PowerMode.ALT_MEDIUM -> cs.secondary
        PowerMode.ROPE_ACTIVE -> cs.error
    }
    val p3SubLabel = when {
        ropeAwaitingConfirmation -> "ACK"
        powerMode == PowerMode.ROPE_ACTIVE -> "ROPE"
        powerMode == PowerMode.ALT_MEDIUM -> "MED"
        else -> null
    }
    val targetDeltaM = targetState?.let { it.targetHeightM - altitudeValue }
    val targetDirectorLabel = when {
        targetState == null -> null
        targetState.reached || abs(targetDeltaM ?: 0.0) <= 0.75 -> "ON"
        (targetDeltaM ?: 0.0) > 0.0 -> "UP"
        else -> "DN"
    }
    val targetDirectorValue = when {
        targetState == null -> null
        targetDirectorLabel == "ON" -> "0m"
        else -> "${abs(targetDeltaM ?: 0.0).formatTenths()}m"
    }
    val targetDirectorColor = when {
        targetState?.reached == true -> successColor
        targetState != null -> cs.primary
        else -> palette.textSecondary
    }

    // Wrap the P1..P4 stack + central readout in the same "glass pill" frame
    // used by the FLOOR and ALTITUDE tapes, so the three columns visually
    // read as three matching capsules side by side.
    //
    // The centre capsule is `fillMaxHeight(0.8f)` — i.e. 80% of the tape
    // row's height, vertically centred. The 10%+10% void that opens up at
    // the top and bottom exposes the engineering-theme blueprint grid (or
    // plain background on other themes) through the gap, so the column
    // reads as a detached "glass bubble" floating between the two tapes.
    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight(0.8f)
                .then(
                    if (engineeringTheme) {
                        Modifier.shadow(
                            elevation = 14.dp,
                            shape = RaGlassShape,
                            ambientColor = Color.Black.copy(alpha = 0.24f),
                            spotColor = Color.Black.copy(alpha = 0.20f),
                        )
                    } else {
                        Modifier.shadow(
                            elevation = 6.dp,
                            shape = RaGlassShape,
                            ambientColor = Color.Black.copy(alpha = 0.14f),
                            spotColor = Color.Black.copy(alpha = 0.12f),
                        )
                    },
                )
                .then(raTapeGlassModifier(RaGlassShape, palette, engineeringTheme))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
        if (devFilterHudEnabled && appSettings != null && settingsRepository != null) {
            RaDevFilterHudTopStrip(
                ra = raAltitudeState,
                ropeActive = raPipelineActive,
                settings = appSettings,
                settingsRepository = settingsRepository,
                filterMenuExpanded = devFilterMenuExpanded,
                onFilterMenuExpandedChange = { devFilterMenuExpanded = it },
                onLegendClick = { devFilterLegendOpen = true },
                modifier = Modifier.fillMaxWidth(),
            )
            if (devFilterLegendOpen) {
                RaDevFilterLegendDialog(onDismiss = { devFilterLegendOpen = false })
            }
        }
        val actionButtonWidth = 118.dp
        val actionButtonHeight = 48.dp
        val buttonIconSize = 20.dp
        // Every P1..P4 pill shares one outline + caption colour (ivory on dark;
        // deep gray on classic day). Only the ICON
        // (badge) colour changes between active and inactive, and each
        // pill has its own active hue so you can tell them apart at a
        // glance even with the numbers/labels hidden:
        //   P1 → muted sage green   (building complete / master set)
        //   P2 → muted sage green   (calibrated / levelled)
        //   P3 → pale red            (engaged mode — draining battery)
        //   P4 → warm orange         (target pinned / navigating)
        // Inactive = the same hue dropped to ~40 % alpha, so the icon
        // silhouette still reads without shouting.
        val pPill = palette.pPillInk
        val p1ActiveIcon = cs.tertiary.copy(alpha = 0.88f)
        val p2ActiveIcon = cs.tertiary.copy(alpha = 0.88f)
        val p3ActiveIcon = cs.error.copy(alpha = 0.85f)
        val p4ActiveIcon = cs.primary
        PButton(
            label = stringResource(R.string.ra_button_building_master),
            selected = selectedP == 1 || buildingState != BuildingCompletenessState.NONE,
            selectionColor = pPill,
            palette = palette,
            engineeringTheme = engineeringTheme,
            onClick = {
                selectedP = 1
                onP1Click()
            },
            width = actionButtonWidth,
            height = actionButtonHeight,
            icon = {
                val p1Active = selectedP == 1 || buildingState != BuildingCompletenessState.NONE
                BuildingFromFolderIcon(
                    tint = if (p1Active) p1ActiveIcon else pPill.copy(alpha = 0.5f),
                    modifier = Modifier.size(buttonIconSize),
                )
            },
        )
        PButton(
            label = stringResource(R.string.ra_button_calibration),
            subLabel = if (buildingModeEnabled) p2StatusLabel else "I'M",
            selected = selectedP == 2 || buildingModeEnabled,
            selectionColor = pPill,
            palette = palette,
            engineeringTheme = engineeringTheme,
            onClick = {
                selectedP = 2
                onP2Click()
            },
            onDoubleClick = onP2DoubleClick,
            onLongClick = onP2LongClick,
            width = actionButtonWidth,
            height = actionButtonHeight,
            icon = {
                val p2Active = selectedP == 2 || buildingModeEnabled
                Icon(
                    imageVector = Icons.Outlined.Place,
                    contentDescription = null,
                    tint = if (p2Active) p2ActiveIcon else pPill.copy(alpha = 0.5f),
                    modifier = Modifier.size(buttonIconSize),
                )
            },
        )

        // Classic day/night: aviation triangles on the sides of the readout.
        // Engineering theme: same numbers/labels in a glass capsule (no side triangles).
        val centerInk = palette.centerReadoutInk
        val centerNumberColor = centerInk
        val centerLabelColor = centerInk.copy(alpha = 0.72f)
        val labelStyle = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
        )
        val numberStyle = MaterialTheme.typography.headlineMedium.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
        )
        if (!engineeringTheme) {
            val avRowH = 58.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SideTriangle(
                    color = centerInk,
                    direction = TriangleDirection.Right,
                    modifier = Modifier.size(width = 14.dp, height = avRowH),
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(avRowH),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            animatedFloor.toString(),
                            modifier = Modifier.align(Alignment.Center),
                            color = centerNumberColor,
                            textAlign = TextAlign.Center,
                            style = numberStyle,
                        )
                        Text(
                            "floor",
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp),
                            color = centerLabelColor,
                            textAlign = TextAlign.Center,
                            style = labelStyle,
                        )
                    }
                    DashedVerticalDivider(
                        color = centerLabelColor.copy(alpha = 0.85f),
                        modifier = Modifier
                            .width(1.dp)
                            .height(avRowH),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            animatedAltitude.toInt().toString(),
                            modifier = Modifier.align(Alignment.Center),
                            color = centerNumberColor,
                            textAlign = TextAlign.Center,
                            style = numberStyle,
                        )
                        Text(
                            "meter",
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp),
                            color = centerLabelColor,
                            textAlign = TextAlign.Center,
                            style = labelStyle,
                        )
                    }
                }
                SideTriangle(
                    color = centerInk,
                    direction = TriangleDirection.Left,
                    modifier = Modifier.size(width = 14.dp, height = avRowH),
                )
            }
        } else {
            val numRowH = 44.dp
            val labelRowH = 22.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.Transparent, RoundedCornerShape(18.dp))
                    .background(panelGlassBrush(palette, true), RoundedCornerShape(18.dp))
                    .background(technoPanelDraftBrush(palette), RoundedCornerShape(18.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val stroke = 1.dp.toPx()
                    val dashOn = 4.dp.toPx()
                    val dashOff = 4.dp.toPx()
                    drawLine(
                        color = palette.textPrimary.copy(alpha = 0.08f),
                        start = Offset(0f, size.height * 0.35f),
                        end = Offset(size.width, size.height * 0.35f),
                        strokeWidth = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
                    )
                    drawLine(
                        color = palette.textPrimary.copy(alpha = 0.08f),
                        start = Offset(0f, size.height * 0.72f),
                        end = Offset(size.width, size.height * 0.72f),
                        strokeWidth = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(numRowH),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = animatedFloor.toString(),
                                color = centerNumberColor,
                                textAlign = TextAlign.Center,
                                style = numberStyle,
                            )
                        }
                        DashedVerticalDivider(
                            color = centerLabelColor.copy(alpha = 0.85f),
                            modifier = Modifier
                                .width(1.dp)
                                .height(numRowH),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(numRowH),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = animatedAltitude.toInt().toString(),
                                color = centerNumberColor,
                                textAlign = TextAlign.Center,
                                style = numberStyle,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(labelRowH),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "floor",
                            modifier = Modifier.weight(1f),
                            color = centerLabelColor,
                            textAlign = TextAlign.Center,
                            style = labelStyle,
                        )
                        Spacer(modifier = Modifier.width(1.dp))
                        Text(
                            "meter",
                            modifier = Modifier.weight(1f),
                            color = centerLabelColor,
                            textAlign = TextAlign.Center,
                            style = labelStyle,
                        )
                    }
                }
            }
        }

        PButton(
            label = stringResource(R.string.ra_button_mode),
            subLabel = p3SubLabel,
            selected = selectedP == 3 || powerMode != PowerMode.ECO,
            selectionColor = pPill,
            palette = palette,
            engineeringTheme = engineeringTheme,
            onClick = {
                selectedP = 3
                onP3Click()
            },
            onDoubleClick = onP3DoubleClick,
            onLongClick = onP3LongClick,
            width = actionButtonWidth,
            height = actionButtonHeight,
            icon = {
                val p3Active = selectedP == 3 || powerMode != PowerMode.ECO
                PowerModeIcon(
                    powerMode = powerMode,
                    waiting = ropeAwaitingConfirmation,
                    tint = if (p3Active) p3ActiveIcon else pPill.copy(alpha = 0.5f),
                    modifier = Modifier.size(buttonIconSize),
                )
            },
        )
        PButton(
            label = stringResource(R.string.ra_button_poi),
            subLabel = when {
                targetState?.reached == true -> "OK"
                targetState != null && targetState.distanceM < 10 -> "${targetState.distanceM.formatTenths()}m"
                targetState != null -> "${targetState.distanceM.roundToInt()}m"
                else -> null
            },
            selected = selectedP == 4 || targetState != null,
            selectionColor = pPill,
            palette = palette,
            engineeringTheme = engineeringTheme,
            onClick = {
                selectedP = 4
                onP4Click()
            },
            onLongClick = onP4LongClick,
            width = actionButtonWidth,
            height = actionButtonHeight,
            icon = {
                val p4Active = selectedP == 4 || targetState != null
                GoalIcon(
                    tint = if (p4Active) p4ActiveIcon else pPill.copy(alpha = 0.5f),
                    isReached = targetState?.reached == true,
                    isActive = targetState != null,
                    progress = targetState?.distanceM?.let { distance ->
                        (1f - (distance / 50.0).toFloat()).coerceIn(0f, 1f)
                    } ?: 0f,
                    modifier = Modifier.size(buttonIconSize),
                )
            },
        )
        if (devFilterHudEnabled) {
            RaDevAltitudeSparkline(
                valuesMeters = diagAltitudeHistoryM,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
        }
    }
}

@Composable
private fun AlertBanner(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(title, color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PowerModeIcon(
    powerMode: PowerMode,
    waiting: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.22f),
            size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.56f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawRect(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.82f, h * 0.38f),
            size = androidx.compose.ui.geometry.Size(w * 0.08f, h * 0.24f),
        )
        when (powerMode) {
            PowerMode.ECO -> {
                val path = Path().apply {
                    moveTo(w * 0.34f, h * 0.34f)
                    lineTo(w * 0.34f, h * 0.66f)
                    lineTo(w * 0.58f, h * 0.50f)
                    close()
                }
                drawPath(path, color = tint)
            }
            PowerMode.ALT_MEDIUM,
            PowerMode.ROPE_ACTIVE,
            -> {
                drawRect(
                    color = tint,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.33f, h * 0.36f),
                    size = androidx.compose.ui.geometry.Size(w * 0.22f, h * 0.28f),
                )
                if (waiting) {
                    drawCircle(
                        color = tint,
                        radius = 2.4.dp.toPx(),
                        center = androidx.compose.ui.geometry.Offset(w * 0.70f, h * 0.30f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalIcon(
    tint: Color,
    isReached: Boolean,
    isActive: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
        val center = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.50f)
        if (isActive) {
            drawCircle(
                color = tint.copy(alpha = if (isReached) 0.24f else 0.14f),
                radius = size.minDimension * 0.46f,
                center = center,
            )
        }
        if (isActive) {
            drawArc(
                color = tint.copy(alpha = 0.95f),
                startAngle = -90f,
                sweepAngle = if (isReached) 360f else 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.10f, size.height * 0.10f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.80f, size.height * 0.80f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()),
            )
        }
        drawCircle(color = tint, radius = size.minDimension * 0.34f, center = center, style = stroke)
        drawCircle(color = tint, radius = size.minDimension * 0.10f, center = center)
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.50f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.24f, size.height * 0.50f),
            strokeWidth = 2.dp.toPx(),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.76f, size.height * 0.50f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.50f),
            strokeWidth = 2.dp.toPx(),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.08f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.24f),
            strokeWidth = 2.dp.toPx(),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.76f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.92f),
            strokeWidth = 2.dp.toPx(),
        )
        if (isReached) {
            val check = Path().apply {
                moveTo(size.width * 0.34f, size.height * 0.54f)
                lineTo(size.width * 0.46f, size.height * 0.66f)
                lineTo(size.width * 0.70f, size.height * 0.36f)
            }
            drawPath(check, color = tint, style = stroke)
        }
    }
}

@Composable
private fun ClimberBadgeIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = androidx.compose.ui.geometry.Offset(w * 0.50f, h * 0.50f)
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.7.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.44f,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.38f, h * 0.87f),
            end = androidx.compose.ui.geometry.Offset(w * 0.69f, h * 0.18f),
            strokeWidth = 1.5.dp.toPx(),
        )
        drawCircle(
            color = tint,
            radius = 2.25.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(w * 0.43f, h * 0.34f),
        )
        val body = Path().apply {
            moveTo(w * 0.43f, h * 0.39f)
            lineTo(w * 0.46f, h * 0.54f)
            lineTo(w * 0.41f, h * 0.71f)
        }
        drawPath(body, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.45f, h * 0.46f),
            end = androidx.compose.ui.geometry.Offset(w * 0.60f, h * 0.30f),
            strokeWidth = 1.7.dp.toPx(),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.46f, h * 0.55f),
            end = androidx.compose.ui.geometry.Offset(w * 0.59f, h * 0.60f),
            strokeWidth = 1.7.dp.toPx(),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.45f, h * 0.55f),
            end = androidx.compose.ui.geometry.Offset(w * 0.31f, h * 0.67f),
            strokeWidth = 1.7.dp.toPx(),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.60f, h * 0.30f),
            end = androidx.compose.ui.geometry.Offset(w * 0.69f, h * 0.18f),
            strokeWidth = 1.5.dp.toPx(),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.31f, h * 0.67f),
            end = androidx.compose.ui.geometry.Offset(w * 0.41f, h * 0.71f),
            strokeWidth = 1.7.dp.toPx(),
        )
    }
}

private fun rearmTriggeredThresholds(
    triggered: Set<Int>,
    thresholds: List<Int>,
    distance: Double,
): Set<Int> {
    if (triggered.isEmpty()) return emptySet()
    val sorted = thresholds.sortedDescending()
    return triggered.filterTo(mutableSetOf()) { threshold ->
        val index = sorted.indexOf(threshold)
        if (index <= 0) {
            distance <= threshold * 1.35
        } else {
            distance <= sorted[index - 1] * 1.10
        }
    }
}

private fun Double.formatTenths(): String = if (this >= 9.95) {
    roundToInt().toString()
} else {
    String.format(Locale.US, "%.1f", this)
}

@Composable
private fun EdgeFadeOverlay(backgroundColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        backgroundColor,
                        Color.Transparent,
                        Color.Transparent,
                        backgroundColor,
                    ),
                ),
            ),
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun PButton(
    label: String?,
    subLabel: String? = null,
    selected: Boolean,
    selectionColor: Color = RaIvoryBorder, // caller passes [RaPalette.pPillInk] on day
    palette: RaPalette,
    engineeringTheme: Boolean,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    width: Dp = 48.dp,
    height: Dp = 48.dp,
    icon: (@Composable (() -> Unit))? = null,
) {
    val shape = if (width > height) RoundedCornerShape(percent = 50) else RoundedCornerShape(18.dp)
    val isWide = width > height
    // Per v2 wireframe reference: every P1..P4 pill — regardless of
    // "selected" / "active" state — shows an *ivory* outline and ivory
    // label text. The only thing that changes between active and
    // inactive is the icon (badge) colour, which is decided by each
    // call-site and painted by the `icon` lambda.
    //
    // So the only reason to bump border/text alpha on `selected` is a
    // very subtle "this pill is engaged" hint — the border and caption
    // go from 0.72 → 0.95 alpha ivory. No hue change, ever.
    val ivory = selectionColor
    val borderColor = if (selected) ivory.copy(alpha = 0.95f) else ivory.copy(alpha = 0.72f)
    val labelAlpha = if (selected) 0.95f else 0.72f
    val subLabelAlpha = if (selected) 0.85f else 0.6f
    val labelLineStyle = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        lineHeight = 16.sp,
    )
    val subLabelLineStyle = MaterialTheme.typography.labelSmall.copy(
        lineHeight = 16.sp,
    )
    /** Fixed slot so every P1–P4 badge lines up vertically regardless of drawable intrinsic size. */
    val badgeSlot = 24.dp
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .then(raPButtonGlassModifier(shape, palette, engineeringTheme))
            .border(
                width = 1.dp,
                color = borderColor,
                shape = shape,
            )
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier.size(badgeSlot),
                        contentAlignment = Alignment.Center,
                    ) {
                        icon()
                    }
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(start = 6.dp),
                    ) {
                        label?.let {
                            Text(
                                text = it,
                                color = ivory.copy(alpha = labelAlpha),
                                style = labelLineStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        subLabel?.let {
                            Text(
                                text = it,
                                color = ivory.copy(alpha = subLabelAlpha),
                                style = subLabelLineStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier.size(badgeSlot),
                        contentAlignment = Alignment.Center,
                    ) {
                        icon()
                    }
                    label?.let {
                        Text(
                            text = it,
                            color = ivory.copy(alpha = labelAlpha),
                            style = labelLineStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    subLabel?.let {
                        Text(
                            text = it,
                            color = ivory.copy(alpha = subLabelAlpha),
                            style = subLabelLineStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else if (label != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = label,
                    color = ivory.copy(alpha = labelAlpha),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                subLabel?.let {
                    Text(
                        text = it,
                        color = ivory.copy(alpha = subLabelAlpha),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

private enum class TriangleDirection { Left, Right }

@Composable
private fun SideTriangle(
    color: Color,
    direction: TriangleDirection,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val path = Path()
        if (direction == TriangleDirection.Left) {
            path.moveTo(size.width, 0f)
            path.lineTo(0f, size.height / 2f)
            path.lineTo(size.width, size.height)
        } else {
            path.moveTo(0f, 0f)
            path.lineTo(size.width, size.height / 2f)
            path.lineTo(0f, size.height)
        }
        path.close()
        drawPath(path, color)
    }
}

/**
 * Vertical dashed line used inside the central info capsule to separate
 * the FLOOR and ALTITUDE readouts. Keep dash/gap in dp so it stays visually
 * consistent across densities.
 */
@Composable
private fun DashedVerticalDivider(
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidthDp: Dp = 0.9.dp,
    dashOnDp: Dp = 2.6.dp,
    dashOffDp: Dp = 2.8.dp,
) {
    Canvas(modifier = modifier) {
        val strokePx = strokeWidthDp.toPx()
        val dashOn = dashOnDp.toPx()
        val dashOff = dashOffDp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width / 2f, 0f),
            end = Offset(size.width / 2f, size.height),
            strokeWidth = strokePx,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
        )
    }
}

@Composable
private fun BuildingFromFolderIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        val w = size.width
        val h = size.height
        val folderTop = h * 0.42f
        val folderBottom = h * 0.88f
        val folderLeft = w * 0.10f
        val folderRight = w * 0.92f

        val path = Path().apply {
            moveTo(folderLeft, folderTop)
            lineTo(w * 0.40f, folderTop)
            lineTo(w * 0.50f, h * 0.30f)
            lineTo(folderRight, h * 0.30f)
            lineTo(folderRight, folderBottom)
            lineTo(folderLeft, folderBottom)
            close()
        }
        drawPath(
            path = path,
            color = tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )

        drawRoundRect(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.48f, h * 0.06f),
            size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.38f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.56f, h * 0.00f),
            end = androidx.compose.ui.geometry.Offset(w * 0.56f, h * 0.10f),
            strokeWidth = stroke,
        )
    }
}

private fun RopeBuildingProfile.toUiFloorsDesc(): List<UiFloor> {
    val explicit = floorHeights
        .mapNotNull { (k, v) -> k.toIntOrNull()?.let { n -> n to v } }
        .sortedBy { it.first }
    if (explicit.isNotEmpty()) {
        val poiSet = resolvedTargetFloorNumbers().toSet()
        val dense = linkedMapOf<Int, Double>()
        explicit.forEach { (n, h) -> dense[n] = h }
        for (i in 0 until explicit.lastIndex) {
            val (n1, h1) = explicit[i]
            val (n2, h2) = explicit[i + 1]
            val span = n2 - n1
            if (span <= 1) continue
            for (n in (n1 + 1) until n2) {
                val t = (n - n1).toDouble() / span.toDouble()
                val h = h1 + ((h2 - h1) * t)
                dense[n] = h
            }
        }
        val monotonic = linkedMapOf<Int, Double>()
        var prevHeight: Double? = null
        dense.entries.sortedBy { it.key }.forEach { (n, h) ->
            val adjusted = if (prevHeight == null) h else max(h, prevHeight!! + 0.8)
            monotonic[n] = adjusted
            prevHeight = adjusted
        }
        return monotonic.entries
            .map { (n, h) -> UiFloor(number = n, meters = h, hasPoi = poiSet.contains(n)) }
            .sortedByDescending { it.number }
    }
    val ground = (groundM ?: 0.0)
    val roof = (roofM ?: ground + 30.0)
    val step = 3.0
    val count = (((roof - ground) / step).roundToInt()).coerceAtLeast(1)
    val poiSet = resolvedTargetFloorNumbers().toSet()
    return (0..count)
        .map { i -> UiFloor(number = i, meters = ground + i * step, hasPoi = poiSet.contains(i)) }
        .sortedByDescending { it.number }
}

private fun parseManualFloorOverridesRa(raw: String): Map<Int, Double> =
    raw
        .split(';', '\n')
        .mapNotNull { entry ->
            val clean = entry.trim()
            if (clean.isEmpty()) return@mapNotNull null
            val parts = clean.split('=', ':').map { it.trim() }
            if (parts.size != 2) return@mapNotNull null
            val floor = parts[0].toIntOrNull() ?: return@mapNotNull null
            val height = parts[1].replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
            if (height <= 0.5) return@mapNotNull null
            floor to height
        }
        .toMap()
