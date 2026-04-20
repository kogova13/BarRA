package com.barra.feature.rope

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Domain
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.math.estimateBuildingFloorCount
import com.barra.core.model.AltitudeSample
import com.barra.core.model.RopeCalibrationTarget
import com.barra.core.model.RopeBuildingCatalogRepository
import com.barra.core.model.RopeBuildingProfile
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.RopePoi
import com.barra.core.model.RopePoiKind
import com.barra.core.model.calibrateProfile
import com.barra.core.model.deletePoi
import com.barra.core.model.toPoiList
import com.barra.core.model.upsertPoi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TrackingQuality { STABLE, DRIFTING, NOISY }

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun RopeBuildingAccessContent(
    altitudeSample: AltitudeSample?,
    ropeBuildingRepository: RopeBuildingRepository,
    ropeBuildingCatalogRepository: RopeBuildingCatalogRepository? = null,
    trackingEnabled: Boolean,
    serviceActive: Boolean,
    onSetTrackingEnabled: (Boolean) -> Unit,
    onStartPocketMonitoring: () -> Unit,
    onStopPocketMonitoring: () -> Unit,
    ropeStationaryVsThresholdMps: Double,
    ropeStationaryClampM: Double,
    ropeFloorDebounceMs: Int,
    ropeAlarmDebounceMs: Int,
    ropePostCalibrateLockMs: Int,
    scope: CoroutineScope,
    /** Меньше подписей и блоков справки (настройка «Операторский Rope»). */
    operatorMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile by ropeBuildingRepository.profile.collectAsStateWithLifecycle(initialValue = RopeBuildingProfile.Empty)
    val savedNames by ropeBuildingRepository.libraryNames.collectAsStateWithLifecycle(initialValue = emptyList())

    val buildingName = profile.name
    val roofM = profile.roofM
    val groundM = profile.groundM
    val floorHeights = profile.floorHeights
    val targetFloorKey = profile.targetFloorKey
    val techFloorKey = profile.techFloorKey
    val points = profile.points
    val anchorM = profile.anchorM
    val alarmEnabled = profile.alarmEnabled
    val alarmStartM = profile.alarmStartM

    var selectedFloorKey by remember { mutableStateOf<String?>(null) }
    var nextPointIndex by remember { mutableIntStateOf(1) }
    var uiLocked by remember { mutableStateOf(false) }
    var lockStamps by remember { mutableStateOf<List<Long>>(emptyList()) }

    var showNameDialog by remember { mutableStateOf(false) }
    var showLoadDialog by remember { mutableStateOf(false) }
    var showAlarmDialog by remember { mutableStateOf(false) }
    var showTargetFloorDialog by remember { mutableStateOf(false) }
    var showAddRoofDialog by remember { mutableStateOf(false) }
    var showBasementDialog by remember { mutableStateOf(false) }
    var showManualModelDialog by remember { mutableStateOf(false) }
    var showCalibrateDialog by remember { mutableStateOf(false) }
    var showPoiDialog by remember { mutableStateOf(false) }
    var showAdvancedBuildingMenu by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var lastSavedProfile by remember { mutableStateOf<RopeBuildingProfile?>(null) }

    val climberM = altitudeSample?.altitudeMeters
    val climberVs = altitudeSample?.verticalSpeedMps ?: 0.0
    val climberTs = altitudeSample?.timestampMillis

    var effectiveAltM by remember { mutableStateOf<Double?>(null) }
    var stationaryBaselineM by remember { mutableStateOf<Double?>(null) }
    var stableFloorKey by remember { mutableStateOf<String?>(null) }
    var floorCandidateKey by remember { mutableStateOf<String?>(null) }
    var floorCandidateSinceMs by remember { mutableStateOf<Long?>(null) }
    var trackingQuality by remember { mutableStateOf(TrackingQuality.STABLE) }
    var alarmGateState by remember { mutableStateOf(ProximityGateState()) }
    var strictFloorLockUntilMs by remember { mutableStateOf<Long?>(null) }
    var strictFloorLockKey by remember { mutableStateOf<String?>(null) }
    var clearPoiArmUntilMs by remember { mutableStateOf<Long?>(null) }
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val cs = MaterialTheme.colorScheme
    val chipGreenTone = cs.tertiary
    val chipOrangeTone = cs.primary
    val chipRedTone = cs.error
    val chipBlueTone = cs.secondary
    val chipYellowTone = cs.primary
    val secondaryTextTone = if (isLightTheme) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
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

    val lockedState = rememberUpdatedState(uiLocked)
    val vsState = rememberUpdatedState(climberVs)
    val altState = rememberUpdatedState(effectiveAltM)
    val profileState = rememberUpdatedState(profile)

    LaunchedEffect(Unit) {
        while (true) {
            delay(450)
            if (lockedState.value) continue
            if (abs(vsState.value) > 1.0) {
                toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 100)
                delay(1600)
            }
        }
    }

    LaunchedEffect(Unit) {
        val alarmDebounceMs = ropeAlarmDebounceMs.toLong()
        while (true) {
            delay(50)
            val p = profileState.value
            if (!p.alarmEnabled || lockedState.value) {
                variableTone.targetVolume = 0f
                alarmGateState = ProximityGateState()
                continue
            }
            val key = p.targetFloorKey
            val targetH = key?.let { p.floorHeights[it] }
            val alt = altState.value
            if (key == null || targetH == null || alt == null) {
                variableTone.targetVolume = 0f
                continue
            }
            val startM = p.alarmStartM
            val d = abs(alt - targetH)
            val now = SystemClock.elapsedRealtime()
            val inZone = d < startM
            alarmGateState = TargetGuidanceEngine.updateProximityGate(
                prev = alarmGateState,
                inZone = inZone,
                nowMs = now,
                debounceMs = alarmDebounceMs,
            )
            if (!alarmGateState.gateOn) {
                variableTone.targetVolume = 0f
                continue
            }
            val tone = TargetGuidanceEngine.proximityTone(
                distanceM = d,
                startM = startM.toDouble(),
                baseHz = 420.0,
                hzSpan = 1680.0,
                baseVolume = 0.08f,
                volumeSpan = 0.28f,
            )
            variableTone.targetHz = tone.hz
            variableTone.targetVolume = tone.volume
        }
    }

    fun currentAlt(): Double? = effectiveAltM ?: climberM

    fun onLockSmartTap() {
        val now = SystemClock.elapsedRealtime()
        val window = now - 700L
        val stamps = (lockStamps + now).filter { it >= window }
        lockStamps = stamps
        when {
            !uiLocked && stamps.size >= 2 -> {
                uiLocked = true
                lockStamps = emptyList()
            }
            uiLocked && stamps.size >= 3 -> {
                uiLocked = false
                lockStamps = emptyList()
            }
        }
    }

    val estimatedFloors = remember(roofM, groundM, floorHeights) {
        estimateBuildingFloorCount(groundM, roofM, floorHeights)
    }
    val zeroM = floorHeights["0"]
    val autoBasementCount = remember(groundM, zeroM) {
        if (groundM != null && zeroM != null) {
            val diff = zeroM - groundM
            if (diff > 5.0) (diff / 5.0).toInt().coerceAtLeast(1) else 0
        } else {
            0
        }
    }
    val basementCount = (profile.basementFloorsCount ?: autoBasementCount).coerceAtLeast(0)
    LaunchedEffect(profile.catalogBuildingId) {
        if (lastSavedProfile == null) lastSavedProfile = profile
    }
    val isDirty = lastSavedProfile?.let { it != profile } ?: false
    val alarmStatus = if (alarmEnabled) {
        "ON · ${targetFloorKey ?: "?"} · ${"%.1f".format(alarmStartM)}m"
    } else {
        "OFF"
    }
    val trackingStatus = if (trackingEnabled) "tracking ON" else "tracking OFF"
    val serviceStatus = if (serviceActive) "service ON" else "service OFF"
    val vsThr = ropeStationaryVsThresholdMps
    val clampM = ropeStationaryClampM
    val floorDebounceMs = ropeFloorDebounceMs.toLong()
    val alarmDebounceMs = ropeAlarmDebounceMs.toLong()
    val fixedFloorNumbers = remember(floorHeights) {
        floorHeights.keys.mapNotNull { it.toIntOrNull() }
    }
    val topVisualFloor = remember(estimatedFloors, fixedFloorNumbers) {
        maxOf(estimatedFloors ?: 0, fixedFloorNumbers.maxOrNull() ?: 0).coerceAtLeast(0)
    }
    val bottomVisualFloor = remember(fixedFloorNumbers, basementCount) {
        minOf(-basementCount, fixedFloorNumbers.minOrNull() ?: 0)
    }
    val floorNumberLabels = remember(topVisualFloor, bottomVisualFloor) {
        (topVisualFloor downTo bottomVisualFloor).map { it.toString() }
    }
    val floorLabels = remember(floorNumberLabels) {
        buildList {
            add("R")
            addAll(floorNumberLabels)
            add("G")
        }
    }
    val targetFloorNumbers = remember(profile) { profile.resolvedTargetFloorNumbers().toSet() }
    // Fast floor mode is default for rope/elevator use-cases.
    val fastFloorModeUi = true
    val movingModeUi = fastFloorModeUi || kotlin.math.abs(climberVs) > maxOf(vsThr * 0.6, 0.18)
    val liveNearestFloorKey = remember(
        floorHeights,
        effectiveAltM,
        climberM,
        topVisualFloor,
        bottomVisualFloor,
        roofM,
        groundM,
    ) {
        val h = effectiveAltM ?: climberM
        if (h == null) return@remember null

        val numericPairs = floorHeights.mapNotNull { (k, v) ->
            k.toIntOrNull()?.let { n -> n to v }
        }.sortedBy { it.second }

        fun estimatedMetersPerFloor(): Double {
            val fromCalibrated = buildList {
                for (i in 1 until numericPairs.size) {
                    val (n1, h1) = numericPairs[i - 1]
                    val (n2, h2) = numericPairs[i]
                    val dn = kotlin.math.abs(n2 - n1).coerceAtLeast(1)
                    val dh = kotlin.math.abs(h2 - h1)
                    if (dh > 0.35) add(dh / dn.toDouble())
                }
            }.average().takeIf { !it.isNaN() && it > 0.2 }

            val fromRoofGround = if (roofM != null && groundM != null) {
                val floorsSpan = maxOf(1, topVisualFloor - bottomVisualFloor)
                kotlin.math.abs(roofM - groundM) / floorsSpan.toDouble()
            } else {
                null
            }

            return fromCalibrated ?: fromRoofGround ?: 3.2
        }

        val metersPerFloor = estimatedMetersPerFloor().coerceIn(2.2, 5.5)
        val projectedFloor: Double = when {
            numericPairs.size >= 2 -> {
                val upperIdx = numericPairs.indexOfFirst { (_, hh) -> hh >= h }
                when {
                    upperIdx <= 0 -> {
                        val (n0, h0) = numericPairs.first()
                        n0 + (h - h0) / metersPerFloor
                    }
                    upperIdx == -1 -> {
                        val (nLast, hLast) = numericPairs.last()
                        nLast + (h - hLast) / metersPerFloor
                    }
                    else -> {
                        val (nLo, hLo) = numericPairs[upperIdx - 1]
                        val (nHi, hHi) = numericPairs[upperIdx]
                        val spanH = (hHi - hLo).takeIf { kotlin.math.abs(it) > 0.001 } ?: metersPerFloor
                        val t = ((h - hLo) / spanH).coerceIn(0.0, 1.0)
                        nLo + (nHi - nLo) * t
                    }
                }
            }
            numericPairs.size == 1 -> {
                val (n0, h0) = numericPairs.first()
                n0 + (h - h0) / metersPerFloor
            }
            else -> {
                val baseAlt = groundM ?: roofM ?: h
                (h - baseAlt) / metersPerFloor
            }
        }

        projectedFloor
            .roundToInt()
            .coerceIn(bottomVisualFloor, topVisualFloor)
            .toString()
    }
    val currentFloorKey = liveNearestFloorKey ?: stableFloorKey
    val currentFloorListIndex = remember(floorLabels, currentFloorKey) {
        floorLabels.indexOf(currentFloorKey).takeIf { it >= 0 } ?: (floorLabels.size / 2)
    }
    val floorListState = rememberLazyListState()
    val latestFloorListIndex = rememberUpdatedState(currentFloorListIndex)
    val latestFloorLabels = rememberUpdatedState(floorLabels)
    var isExploreMode by remember { mutableStateOf(false) }
    var exploreLastUserScrollAtMs by remember { mutableStateOf<Long?>(null) }
    var drumProgrammaticScroll by remember { mutableStateOf(false) }
    val exploreAutoReturnDelayMs = 1_500L

    suspend fun animateDrumToIndex(index: Int) {
        val labels = latestFloorLabels.value
        if (labels.isEmpty()) return
        val idx = index.coerceIn(0, labels.lastIndex)
        if (floorListState.firstVisibleItemIndex == idx && floorListState.firstVisibleItemScrollOffset == 0) {
            return
        }
        drumProgrammaticScroll = true
        try {
            floorListState.animateScrollToItem(index = idx, scrollOffset = 0)
        } finally {
            drumProgrammaticScroll = false
        }
    }
    suspend fun jumpDrumToIndex(index: Int) {
        val labels = latestFloorLabels.value
        if (labels.isEmpty()) return
        val idx = index.coerceIn(0, labels.lastIndex)
        if (floorListState.firstVisibleItemIndex == idx && floorListState.firstVisibleItemScrollOffset == 0) {
            return
        }
        drumProgrammaticScroll = true
        try {
            floorListState.scrollToItem(index = idx, scrollOffset = 0)
        } finally {
            drumProgrammaticScroll = false
        }
    }

    LaunchedEffect(floorListState) {
        var wasScrolling = false
        snapshotFlow { floorListState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling && !drumProgrammaticScroll) {
                    isExploreMode = true
                    exploreLastUserScrollAtMs = SystemClock.elapsedRealtime()
                }
                if (wasScrolling && !scrolling && isExploreMode) {
                    val endedAt = exploreLastUserScrollAtMs ?: SystemClock.elapsedRealtime()
                    delay(350L)
                    val notResumed = !floorListState.isScrollInProgress &&
                        (exploreLastUserScrollAtMs == null || exploreLastUserScrollAtMs == endedAt)
                    if (notResumed) {
                        val labels = latestFloorLabels.value
                        if (labels.isNotEmpty()) {
                            val idx = latestFloorListIndex.value.coerceIn(0, labels.lastIndex)
                            animateDrumToIndex(idx)
                        }
                        isExploreMode = false
                    }
                }
                wasScrolling = scrolling
            }
    }
    LaunchedEffect(currentFloorListIndex, floorLabels.size) {
        if (floorLabels.isEmpty()) return@LaunchedEffect
        if (floorListState.isScrollInProgress) return@LaunchedEffect
        val idx = currentFloorListIndex.coerceIn(0, floorLabels.lastIndex)
        if (movingModeUi) {
            jumpDrumToIndex(idx)
            isExploreMode = false
            exploreLastUserScrollAtMs = null
        } else {
            if (isExploreMode) return@LaunchedEffect
            animateDrumToIndex(idx)
        }
    }
    LaunchedEffect(floorListState, floorLabels) {
        snapshotFlow {
            if (floorListState.isScrollInProgress) return@snapshotFlow null
            val info = floorListState.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { item ->
                kotlin.math.abs((item.offset + item.size / 2) - center)
            }?.index
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { centeredIndex ->
                val centeredLabel = floorLabels.getOrNull(centeredIndex) ?: return@collect
                selectedFloorKey = centeredLabel
            }
    }
    LaunchedEffect(climberTs, climberM, climberVs, floorHeights) {
        val alt = climberM ?: return@LaunchedEffect
        val ts = climberTs ?: System.currentTimeMillis()
        val stationary = kotlin.math.abs(climberVs) <= vsThr
        val fastFloorMode = true
        val movingMode = fastFloorMode || kotlin.math.abs(climberVs) > maxOf(vsThr * 0.6, 0.18)

        val baseline = if (stationary) {
            val prev = stationaryBaselineM ?: alt
            val delta = alt - prev
            val next = when {
                kotlin.math.abs(delta) <= clampM -> prev
                else -> prev + delta * 0.03
            }
            stationaryBaselineM = next
            next
        } else {
            stationaryBaselineM = alt
            alt
        }
        val clamped = if (stationary) {
            baseline + (alt - baseline).coerceIn(-clampM, clampM)
        } else {
            alt
        }
        effectiveAltM = clamped

        val noise = kotlin.math.abs(alt - baseline)
        trackingQuality = when {
            !stationary && kotlin.math.abs(climberVs) > 0.25 -> TrackingQuality.DRIFTING
            stationary && noise < 0.22 -> TrackingQuality.STABLE
            else -> TrackingQuality.NOISY
        }

        val nearestKey = floorHeights.minByOrNull { (_, h) -> kotlin.math.abs(h - clamped) }?.key
        if (nearestKey == null) {
            stableFloorKey = null
            floorCandidateKey = null
            floorCandidateSinceMs = null
            return@LaunchedEffect
        }
        var lockUntil = strictFloorLockUntilMs
        var lockKey = strictFloorLockKey
        if (lockUntil != null && movingMode) {
            // Do not keep post-calibration lock while user is actively moving (elevator/stairs).
            strictFloorLockUntilMs = null
            strictFloorLockKey = null
            lockUntil = null
            lockKey = null
        }
        if (lockUntil != null && lockKey != null && ts < lockUntil) {
            stableFloorKey = lockKey
            floorCandidateKey = null
            floorCandidateSinceMs = null
            return@LaunchedEffect
        }
        if (lockUntil != null && ts >= lockUntil) {
            strictFloorLockUntilMs = null
            strictFloorLockKey = null
        }
        if (stableFloorKey == null) {
            stableFloorKey = nearestKey
            floorCandidateKey = null
            floorCandidateSinceMs = null
            return@LaunchedEffect
        }
        if (nearestKey == stableFloorKey) {
            floorCandidateKey = null
            floorCandidateSinceMs = null
            return@LaunchedEffect
        }
        val stableH = floorHeights[stableFloorKey]
        val candH = floorHeights[nearestKey]
        if (stableH == null || candH == null) {
            stableFloorKey = nearestKey
            floorCandidateKey = null
            floorCandidateSinceMs = null
            return@LaunchedEffect
        }
        val inter = kotlin.math.abs(candH - stableH).coerceAtLeast(1.0)
        val hysteresis = if (fastFloorMode) maxOf(inter * 0.16, 0.55) else maxOf(inter * 0.35, 1.2)
        val minLeaveStable = if (fastFloorMode) maxOf(inter * 0.2, 0.75) else maxOf(inter * 0.5, 1.5)
        val distToStable = kotlin.math.abs(clamped - stableH)
        val distToCand = kotlin.math.abs(clamped - candH)
        val stableFloorNum = stableFloorKey?.toIntOrNull()
        val candidateFloorNum = nearestKey.toIntOrNull()
        val adjacentSwitch = when {
            fastFloorMode -> true
            stableFloorNum == null || candidateFloorNum == null -> true
            else -> kotlin.math.abs(candidateFloorNum - stableFloorNum) <= 1
        }
        val passBand = distToCand <= hysteresis && distToStable >= minLeaveStable && adjacentSwitch
        if (!passBand) return@LaunchedEffect

        if (floorCandidateKey != nearestKey) {
            floorCandidateKey = nearestKey
            floorCandidateSinceMs = ts
            return@LaunchedEffect
        }
        val since = floorCandidateSinceMs ?: ts
        val effectiveFloorDebounceMs = if (fastFloorMode) minOf(160L, floorDebounceMs) else floorDebounceMs
        if (ts - since >= effectiveFloorDebounceMs) {
            stableFloorKey = nearestKey
            floorCandidateKey = null
            floorCandidateSinceMs = null
        }
    }
    LaunchedEffect(currentFloorKey) {
        currentFloorKey?.let { selectedFloorKey = it }
    }
    val trackingQualityLabel = when (trackingQuality) {
        TrackingQuality.STABLE -> stringResource(R.string.rope_quality_stable)
        TrackingQuality.DRIFTING -> stringResource(R.string.rope_quality_drifting)
        TrackingQuality.NOISY -> stringResource(R.string.rope_quality_noisy)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!operatorMode) {
            Text(
                stringResource(R.string.rope_accuracy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (uiLocked) {
            Text(
                stringResource(R.string.rope_locked),
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (floorHeights.isEmpty()) {
            Text(
                stringResource(R.string.rope_state_need_calibration),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        val signalLampColor = when (trackingQuality) {
            TrackingQuality.STABLE -> chipGreenTone
            TrackingQuality.DRIFTING -> chipOrangeTone
            TrackingQuality.NOISY -> chipRedTone
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(signalLampColor),
            )
            Text(
                text = stringResource(R.string.rope_signal_state_static, trackingQualityLabel),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        val lockLeftSec = strictFloorLockUntilMs
            ?.let { ((it - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L) }
            ?.takeIf { it > 0L }
        if (lockLeftSec != null) {
            Text(
                stringResource(R.string.rope_state_post_cal_lock, lockLeftSec),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .clickable(enabled = !uiLocked) {
                        nameDraft = buildingName
                        showNameDialog = true
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Domain, null, Modifier.size(18.dp))
                Text(
                    buildingName.ifBlank { stringResource(R.string.rope_building_name_hint) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            SmallIconButton(
                Icons.Filled.Save,
                stringResource(R.string.rope_save),
                enabled = !uiLocked && buildingName.isNotBlank(),
            ) {
                scope.launch {
                    ropeBuildingRepository.saveCurrentToLibrary()
                    val cat = ropeBuildingCatalogRepository ?: return@launch
                    val p = ropeBuildingRepository.profile.value
                    val groundResolved = p.groundM ?: p.floorHeights["0"]?.let {
                        it - ((p.basementFloorsCount ?: 0) * 5.0)
                    }
                    if (groundResolved == null || p.roofM == null) return@launch
                    val id = cat.upsertBuildingFromProfile(
                        p.copy(groundM = groundResolved),
                        gpsLat = null,
                        gpsLon = null,
                        gpsAccuracyM = null,
                        gpsTimestampMillis = null,
                    )
                    ropeBuildingRepository.updateProfile { cur -> cur.copy(catalogBuildingId = id) }
                    lastSavedProfile = ropeBuildingRepository.profile.value
                }
            }
            SmallIconButton(
                Icons.Outlined.FolderOpen,
                stringResource(R.string.rope_load),
                enabled = !uiLocked,
            ) {
                showLoadDialog = true
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .height(452.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LazyColumn(
                modifier = Modifier
                    .width(40.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(floorLabels, key = { it }) { label ->
                    val floorNum = label.toIntOrNull()
                    val isTarget = floorNum != null && floorNum in targetFloorNumbers
                    val isCurrent = label == currentFloorKey
                    val fixed = when (label) {
                        "R" -> roofM != null
                        "G" -> groundM != null
                        else -> floorHeights.containsKey(label)
                    }
                    val dot = when {
                        isCurrent -> chipGreenTone
                        isTarget -> chipOrangeTone
                        fixed -> chipBlueTone.copy(alpha = 0.8f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .padding(horizontal = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            Modifier
                                .size(if (isCurrent) 6.dp else 4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(dot),
                        )
                        Text(
                            text = label,
                            fontSize = if (isCurrent) 11.sp else 9.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(4.dp),
                    )
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            ) {
                val markerColor = when (trackingQuality) {
                    TrackingQuality.STABLE -> chipGreenTone
                    TrackingQuality.DRIFTING -> chipOrangeTone
                    TrackingQuality.NOISY -> chipRedTone
                }
                fun labelForHeight(h: Double?): String? {
                    if (h == null || floorHeights.isEmpty()) return null
                    return floorHeights.minByOrNull { (_, v) -> kotlin.math.abs(v - h) }?.key
                }
                val liveAlt = effectiveAltM ?: climberM
                val currentFloorAlt = currentFloorKey?.let { floorHeights[it] }
                val liveDeltaM = if (liveAlt != null && currentFloorAlt != null) liveAlt - currentFloorAlt else null

                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                        .border(
                            2.dp,
                            markerColor,
                            RoundedCornerShape(8.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(width = 14.dp, height = 18.dp),
                    ) {
                        val triangle = Path().apply {
                            moveTo(size.width, size.height / 2f)
                            lineTo(0f, 0f)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(
                            path = triangle,
                            color = markerColor.copy(alpha = 0.22f),
                        )
                        drawPath(
                            path = triangle,
                            color = markerColor,
                            style = Stroke(width = 2.2f),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.rope_here_marker),
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryTextTone,
                        )
                        Text(
                            text = stringResource(R.string.rope_here_floor_only, currentFloorKey ?: "—"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.rope_here_height_only, (effectiveAltM ?: climberM) ?: 0.0),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                if (!isExploreMode) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 3.dp)
                            .width(136.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                            .border(1.dp, markerColor.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = stringResource(R.string.rope_here_floor_only, currentFloorKey ?: "—"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = markerColor,
                            )
                            Text(
                                text = stringResource(R.string.rope_legend_now),
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryTextTone,
                            )
                        }
                        Text(
                            text = liveDeltaM?.let { (if (it >= 0) "+" else "") + "%.1fm".format(it) } ?: "—",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = markerColor,
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(88.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 1.dp, vertical = 1.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.22f)),
                ) {
                    val itemH = 48.dp
                    val sidePad = (maxHeight / 2f - itemH / 2f).coerceAtLeast(0.dp)
                    Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (!operatorMode) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.rope_floor_tap_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                            color = secondaryTextTone,
                                    )
                                    if (isExploreMode) {
                                        Text(
                                            text = stringResource(R.string.rope_drum_explore_mode),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            IconButton(
                                onClick = {
                                    if (floorLabels.isEmpty()) return@IconButton
                                    scope.launch {
                                        val idx = currentFloorListIndex.coerceIn(0, floorLabels.lastIndex)
                                        animateDrumToIndex(idx)
                                        isExploreMode = false
                                        exploreLastUserScrollAtMs = null
                                    }
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Refresh,
                                    stringResource(R.string.rope_drum_snap_to_current),
                                )
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxHeight(),
                            state = floorListState,
                            flingBehavior = rememberSnapFlingBehavior(lazyListState = floorListState),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                top = sidePad,
                                bottom = sidePad,
                            ),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(floorLabels, key = { _, label -> label }) { index, label ->
                                val sel = selectedFloorKey == label
                                val floorNum = label.toIntOrNull()
                                val isTarget = floorNum != null && floorNum in targetFloorNumbers
                                val isZero = label == "0"
                                val isCurrent = label == currentFloorKey
                                val fill = when {
                                    isCurrent -> chipGreenTone.copy(alpha = 0.26f)
                                    isTarget -> chipOrangeTone.copy(alpha = 0.30f)
                                    isZero -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                                val dist = kotlin.math.abs(index - currentFloorListIndex)
                                val hasTargetPoi = floorNum != null && floorNum in targetFloorNumbers
                                val hasRoofMarker = label == "R" && roofM != null
                                val hasGroundMarker = label == "G" && groundM != null
                                val hasZeroMarker = label == "0" && floorHeights["0"] != null
                                val hasFixedMarker = label !in listOf("R", "G", "0") && floorHeights.containsKey(label)
                                val hasAnchorMarker = anchorM != null && labelForHeight(anchorM) == label
                                val drumScale = when {
                                    dist == 0 -> 1.28f
                                    dist == 1 -> 1.1f
                                    dist == 2 -> 0.96f
                                    else -> 0.86f
                                }
                                val drumAlpha = when {
                                    dist == 0 -> 1f
                                    dist == 1 -> 0.92f
                                    dist == 2 -> 0.76f
                                    else -> 0.6f
                                }
                                val floorTextColor = when {
                                    isCurrent || sel -> MaterialTheme.colorScheme.onSurface
                                    isTarget -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(itemH)
                                        .padding(horizontal = 6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            2.dp,
                                            if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(8.dp),
                                        )
                                        .background(fill.copy(alpha = drumAlpha))
                                        .scale(drumScale)
                                        .combinedClickable(
                                            enabled = !uiLocked,
                                            onClick = {
                                                selectedFloorKey = label
                                                val n = label.toIntOrNull() ?: return@combinedClickable
                                                scope.launch {
                                                    ropeBuildingRepository.updateProfile { p ->
                                                        val set = p.resolvedTargetFloorNumbers().toMutableSet()
                                                        if (n in set) set.remove(n) else set.add(n)
                                                        p.copy(
                                                            targetFloorNumbers = set.toList().sorted(),
                                                            targetFloorKey = set.minOrNull()?.toString(),
                                                        )
                                                    }
                                                }
                                            },
                                            onLongClick = {
                                                selectedFloorKey = label
                                                val alt = currentAlt() ?: return@combinedClickable
                                                scope.launch {
                                                    ropeBuildingRepository.updateProfile { p ->
                                                        when (label) {
                                                            "R" -> p.copy(roofM = alt)
                                                            "G" -> p.copy(groundM = alt)
                                                            else -> {
                                                                val n = label.toIntOrNull()
                                                                val set = p.resolvedTargetFloorNumbers().toMutableSet()
                                                                if (n != null) set.remove(n)
                                                                p.copy(
                                                                    floorHeights = p.floorHeights + (label to alt),
                                                                    targetFloorNumbers = set.toList().sorted(),
                                                                    targetFloorKey = set.minOrNull()?.toString(),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(1.dp),
                                    ) {
                                        Text(
                                            label,
                                            fontSize = (12f * drumScale).sp,
                                            fontWeight = if (dist == 0) FontWeight.ExtraBold else FontWeight.Bold,
                                            color = floorTextColor,
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (hasRoofMarker) MarkerDot(chipBlueTone)
                                            if (hasGroundMarker) MarkerDot(chipRedTone)
                                            if (hasTargetPoi) MarkerDot(chipOrangeTone)
                                            if (hasZeroMarker) MarkerDot(MaterialTheme.colorScheme.secondary)
                                            if (hasFixedMarker) MarkerDot(chipBlueTone.copy(alpha = 0.85f))
                                            if (hasAnchorMarker) MarkerDot(chipYellowTone)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 88.dp + 4.dp)
                        .width(42.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(7.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(markerColor.copy(alpha = 0.85f)),
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(markerColor),
                    )
                    Box(
                        Modifier
                            .width(7.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(markerColor.copy(alpha = 0.85f)),
                    )
                }
            }

            Column(
                Modifier.width(116.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!operatorMode) {
                    SectionLabel(stringResource(R.string.rope_section_save))
                    StatusLine(
                        label = stringResource(R.string.rope_state_save),
                        value = if (isDirty) stringResource(R.string.rope_state_dirty) else stringResource(R.string.rope_state_saved),
                    )
                }
                ActionPill(
                    if (showAdvancedBuildingMenu) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    if (showAdvancedBuildingMenu) stringResource(R.string.rope_menu_basic) else stringResource(R.string.rope_menu_advanced),
                    enabled = !uiLocked,
                ) {
                    showAdvancedBuildingMenu = !showAdvancedBuildingMenu
                }
                ActionPill(Icons.Outlined.HomeWork, stringResource(R.string.rope_roof), enabled = !uiLocked) {
                    currentAlt()?.let { a ->
                        scope.launch { ropeBuildingRepository.updateProfile { it.copy(roofM = a) } }
                    }
                }
                ActionPill(
                    Icons.Outlined.Place,
                    stringResource(R.string.rope_calibrate),
                    enabled = !uiLocked,
                ) {
                    showCalibrateDialog = true
                }

                if (!operatorMode) {
                    SectionLabel(stringResource(R.string.rope_section_points))
                }
                ActionPill(
                    Icons.Outlined.Place,
                    stringResource(R.string.rope_poi_manage),
                    enabled = !uiLocked,
                ) { showPoiDialog = true }
                ActionPill(Icons.Outlined.Notifications, stringResource(R.string.rope_sound), enabled = !uiLocked) {
                    showAlarmDialog = true
                }
                ActionPill(
                    Icons.Outlined.SmartButton,
                    if (serviceActive) stringResource(R.string.rope_bg_stop) else stringResource(R.string.rope_bg_start),
                    enabled = !uiLocked,
                ) {
                    if (serviceActive) onStopPocketMonitoring() else onStartPocketMonitoring()
                }

                if (showAdvancedBuildingMenu) {
                ActionPill(
                    Icons.Outlined.Notifications,
                    if ((clearPoiArmUntilMs ?: 0L) > SystemClock.elapsedRealtime()) {
                        stringResource(R.string.rope_poi_clear_confirm)
                    } else {
                        stringResource(R.string.rope_poi_clear_all)
                    },
                    enabled = !uiLocked,
                ) {
                    val now = SystemClock.elapsedRealtime()
                    val armUntil = clearPoiArmUntilMs
                    if (armUntil != null && now < armUntil) {
                        clearPoiArmUntilMs = null
                        scope.launch {
                            ropeBuildingRepository.updateProfile { p ->
                                p.copy(
                                    targetFloorNumbers = emptyList(),
                                    targetFloorKey = null,
                                )
                            }
                        }
                    } else {
                        clearPoiArmUntilMs = now + 1_600L
                    }
                }
                ActionPill(
                    Icons.Outlined.ExpandLess,
                    stringResource(R.string.rope_add_roof_later),
                    enabled = !uiLocked,
                ) {
                    showAddRoofDialog = true
                }
                ActionPill(
                    Icons.Outlined.FormatListNumbered,
                    stringResource(R.string.rope_basement_floors),
                    enabled = !uiLocked && zeroM != null,
                ) {
                    showBasementDialog = true
                }
                ActionPill(
                    Icons.Outlined.Domain,
                    "Модель вручную",
                    enabled = !uiLocked,
                ) {
                    showManualModelDialog = true
                }
                ActionPill(
                    Icons.Outlined.FormatListNumbered,
                    "${stringResource(R.string.rope_point)} #$nextPointIndex",
                    enabled = !uiLocked,
                ) {
                    val a = currentAlt()
                    if (a != null) {
                        val idx = nextPointIndex.coerceIn(1, 3) - 1
                        scope.launch {
                            ropeBuildingRepository.updateProfile { p ->
                                val newPts = p.points.toMutableList()
                                while (newPts.size < 3) newPts.add(null)
                                newPts[idx] = a
                                p.copy(points = newPts.take(3))
                            }
                        }
                        nextPointIndex = if (nextPointIndex >= 3) 1 else nextPointIndex + 1
                    }
                }
                ActionPill(
                    Icons.Outlined.Place,
                    "Anchor",
                    enabled = !uiLocked && (roofM != null || groundM != null),
                ) {
                    currentAlt()?.let { a ->
                        scope.launch { ropeBuildingRepository.updateProfile { it.copy(anchorM = a) } }
                    }
                }
                ActionPill(Icons.Filled.Add, stringResource(R.string.rope_floor_plus), enabled = !uiLocked) {
                    showTargetFloorDialog = true
                }
                ActionPill(Icons.Outlined.Construction, stringResource(R.string.rope_tech_floor), enabled = !uiLocked) {
                    selectedFloorKey?.let { sk ->
                        scope.launch { ropeBuildingRepository.updateProfile { it.copy(techFloorKey = sk) } }
                    }
                }
                }

                if (!operatorMode) {
                    SectionLabel(stringResource(R.string.rope_section_alerts))
                    StatusLine(
                        label = stringResource(R.string.rope_state_alarm),
                        value = alarmStatus,
                    )
                }

                if (!operatorMode) {
                    SectionLabel(stringResource(R.string.rope_section_tracking))
                    StatusLine(
                        label = stringResource(R.string.rope_state_tracking),
                        value = buildString {
                            append("$trackingStatus / $serviceStatus / $trackingQualityLabel")
                            val now = System.currentTimeMillis()
                            val until = strictFloorLockUntilMs
                            if (until != null && now < until) {
                                val leftSec = ((until - now) / 1000L).coerceAtLeast(0L)
                                append(" / lock ")
                                append(leftSec)
                                append("s")
                            }
                        },
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .clickable { onLockSmartTap() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.SmartButton, stringResource(R.string.rope_lock), Modifier.size(22.dp))
                }

                Spacer(Modifier.weight(1f))

                if (!operatorMode) {
                    InfoCard(
                        roofM = roofM,
                        groundM = groundM,
                        estimatedFloors = estimatedFloors,
                        floorHeights = floorHeights,
                        techFloorKey = techFloorKey,
                        anchorM = anchorM,
                        points = points,
                    )
                }
            }
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text(stringResource(R.string.rope_dialog_building_title)) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.rope_building_name_hint)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        ropeBuildingRepository.updateProfile { it.copy(name = nameDraft.trim()) }
                    }
                    showNameDialog = false
                }) { Text(stringResource(R.string.rope_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text(stringResource(R.string.rope_cancel)) }
            },
        )
    }

    if (showLoadDialog) {
        AlertDialog(
            onDismissRequest = { showLoadDialog = false },
            title = { Text(stringResource(R.string.rope_dialog_load_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (savedNames.isEmpty()) {
                        Text(stringResource(R.string.rope_no_saved_buildings))
                    } else {
                        savedNames.forEach { n ->
                            TextButton(onClick = {
                                scope.launch {
                                    if (ropeBuildingRepository.loadFromLibrary(n)) {
                                        showLoadDialog = false
                                    }
                                }
                            }) { Text(n) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLoadDialog = false }) { Text(stringResource(R.string.rope_close)) }
            },
        )
    }

    if (showAlarmDialog) {
        var draftEnabled by remember { mutableStateOf(false) }
        var draftM by remember { mutableFloatStateOf(5f) }
        LaunchedEffect(showAlarmDialog, profile.alarmEnabled, profile.alarmStartM) {
            if (showAlarmDialog) {
                draftEnabled = profile.alarmEnabled
                draftM = profile.alarmStartM
            }
        }
        AlertDialog(
            onDismissRequest = { showAlarmDialog = false },
            title = { Text(stringResource(R.string.rope_dialog_alarm_title)) },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.rope_alarm_enabled))
                        Switch(draftEnabled, onCheckedChange = { draftEnabled = it })
                    }
                    Text(stringResource(R.string.rope_alarm_distance))
                    Slider(
                        value = draftM,
                        onValueChange = { draftM = it },
                        valueRange = 0.5f..25f,
                    )
                    Text(stringResource(R.string.rope_meters_format, draftM.toDouble()))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        ropeBuildingRepository.updateProfile {
                            it.copy(alarmEnabled = draftEnabled, alarmStartM = draftM)
                        }
                    }
                    showAlarmDialog = false
                }) { Text(stringResource(R.string.rope_ok)) }
            },
        )
    }

    if (showTargetFloorDialog) {
        AlertDialog(
            onDismissRequest = { showTargetFloorDialog = false },
            title = { Text(stringResource(R.string.rope_dialog_target_floor)) },
            text = {
                Column {
                    floorNumberLabels.forEach { k ->
                        TextButton(onClick = {
                            scope.launch {
                                ropeBuildingRepository.updateProfile { it.copy(targetFloorKey = k) }
                            }
                            showTargetFloorDialog = false
                        }) { Text(k) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTargetFloorDialog = false }) { Text(stringResource(R.string.rope_close)) }
            },
        )
    }

    if (showAddRoofDialog) {
        var floorDraft by remember { mutableStateOf("") }
        var deltaDraft by remember { mutableStateOf("") }
        var hint by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddRoofDialog = false },
            title = { Text(stringResource(R.string.rope_add_roof_later)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.rope_add_roof_help),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = floorDraft,
                        onValueChange = { floorDraft = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text(stringResource(R.string.rope_add_roof_current_floor)) },
                        singleLine = true,
                    )
                    TextButton(onClick = {
                        val fn = floorDraft.toIntOrNull()
                        val alt = currentAlt()
                        if (fn == null || alt == null) {
                            hint = context.getString(R.string.rope_add_roof_invalid)
                            return@TextButton
                        }
                        scope.launch {
                            ropeBuildingRepository.updateProfile { p ->
                                p.copy(floorHeights = p.floorHeights + (fn.toString() to alt))
                            }
                        }
                        hint = context.getString(R.string.rope_add_roof_floor_saved)
                    }) {
                        Text(stringResource(R.string.rope_add_roof_fix_current_floor))
                    }
                    TextButton(onClick = {
                        val alt = currentAlt()
                        if (alt == null) {
                            hint = context.getString(R.string.rope_add_roof_invalid)
                            return@TextButton
                        }
                        scope.launch { ropeBuildingRepository.updateProfile { it.copy(roofM = alt) } }
                        showAddRoofDialog = false
                    }) {
                        Text(stringResource(R.string.rope_add_roof_fix_now))
                    }
                    OutlinedTextField(
                        value = deltaDraft,
                        onValueChange = { deltaDraft = it },
                        label = { Text(stringResource(R.string.rope_add_roof_delta_m)) },
                        singleLine = true,
                    )
                    TextButton(onClick = {
                        val fn = floorDraft.toIntOrNull()
                        val delta = deltaDraft.replace(',', '.').toDoubleOrNull()
                        val base = fn?.let { floorHeights[it.toString()] }
                        if (fn == null || delta == null || delta <= 0.0 || base == null) {
                            hint = context.getString(R.string.rope_add_roof_invalid)
                            return@TextButton
                        }
                        scope.launch { ropeBuildingRepository.updateProfile { it.copy(roofM = base + delta) } }
                        showAddRoofDialog = false
                    }) {
                        Text(stringResource(R.string.rope_add_roof_apply_delta))
                    }
                    hint?.let {
            Text(it, color = secondaryTextTone, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddRoofDialog = false }) { Text(stringResource(R.string.rope_close)) }
            },
        )
    }

    if (showBasementDialog) {
        var modeManual by remember { mutableStateOf(profile.basementFloorsCount != null) }
        var manualDraft by remember { mutableStateOf((profile.basementFloorsCount ?: autoBasementCount).toString()) }
        AlertDialog(
            onDismissRequest = { showBasementDialog = false },
            title = { Text(stringResource(R.string.rope_basement_floors)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.rope_basement_help, autoBasementCount),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.rope_basement_manual))
                        Switch(checked = modeManual, onCheckedChange = { modeManual = it })
                    }
                    if (modeManual) {
                        OutlinedTextField(
                            value = manualDraft,
                            onValueChange = { manualDraft = it.filter { c -> c.isDigit() } },
                            singleLine = true,
                            label = { Text(stringResource(R.string.rope_basement_manual_count)) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        ropeBuildingRepository.updateProfile {
                            if (!modeManual) {
                                it.copy(basementFloorsCount = null)
                            } else {
                                it.copy(basementFloorsCount = manualDraft.toIntOrNull()?.coerceAtLeast(0) ?: 0)
                            }
                        }
                    }
                    showBasementDialog = false
                }) { Text(stringResource(R.string.rope_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showBasementDialog = false }) { Text(stringResource(R.string.rope_cancel)) }
            },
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
        var floorHeightDraft by remember {
            mutableStateOf(
                (((profile.roofM ?: 21.0) - (profile.groundM ?: 0.0)) /
                    profile.floorHeights.keys.mapNotNull { it.toIntOrNull() }.size.coerceAtLeast(1))
                    .coerceAtLeast(2.5)
                    .toString(),
            )
        }
        var hasZeroDraft by remember { mutableStateOf(profile.hasZeroFloor) }
        var roofDraft by remember { mutableStateOf(profile.roofM?.toString().orEmpty()) }
        var customHeightsDraft by remember { mutableStateOf("") }
        var hint by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showManualModelDialog = false },
            title = { Text("Ручное создание здания") },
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        label = { Text("Индивидуальные высоты (этаж=м), напр. 2=4.2;5=5.1") },
                        supportingText = { Text("Указывается высота перехода к этажу. Разделители: ; или новая строка.") },
                    )
                    hint?.let {
                        Text(it, color = secondaryTextTone, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val floorsCount = floorsDraft.toIntOrNull()?.coerceAtLeast(1)
                    val floorH = floorHeightDraft.replace(',', '.').toDoubleOrNull()
                    val roofInput = roofDraft.trim().takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDoubleOrNull()
                    val customStepHeights = parseManualFloorOverrides(customHeightsDraft)
                    if (floorsCount == null || floorH == null || floorH <= 0.5) {
                        hint = "Проверьте этажность и высоту этажа."
                        return@TextButton
                    }
                    if (customHeightsDraft.isNotBlank() && customStepHeights.isEmpty()) {
                        hint = "Формат индивидуальных высот: 2=4.2;5=5.1"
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
                    }
                    showManualModelDialog = false
                }) { Text(stringResource(R.string.rope_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showManualModelDialog = false }) { Text(stringResource(R.string.rope_cancel)) }
            },
        )
    }

    if (showCalibrateDialog) {
        var type by remember { mutableStateOf(RopeCalibrationTarget.FLOOR) }
        var floorDraft by remember { mutableStateOf("") }
        var hint by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCalibrateDialog = false },
            title = { Text(stringResource(R.string.rope_calibrate)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.rope_calibrate_building_scope),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.rope_calibrate_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { type = RopeCalibrationTarget.GROUND }) {
                            Text(stringResource(R.string.rope_start_ground))
                        }
                        TextButton(onClick = { type = RopeCalibrationTarget.ROOF }) {
                            Text(stringResource(R.string.rope_start_roof))
                        }
                        TextButton(onClick = { type = RopeCalibrationTarget.FLOOR }) {
                            Text(stringResource(R.string.rope_start_floor))
                        }
                    }
                    if (type == RopeCalibrationTarget.FLOOR) {
                        OutlinedTextField(
                            value = floorDraft,
                            onValueChange = { floorDraft = it.filter { c -> c.isDigit() || c == '-' } },
                            singleLine = true,
                            label = { Text(stringResource(R.string.rope_floor_number_hint)) },
                        )
                    }
                    hint?.let {
                        Text(it, color = secondaryTextTone, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val alt = currentAlt()
                    if (alt == null) {
                        hint = context.getString(R.string.rope_wizard_need_altitude)
                        return@TextButton
                    }
                    scope.launch {
                        ropeBuildingRepository.updateProfile { p ->
                            val floorNum = if (type == RopeCalibrationTarget.FLOOR) floorDraft.toIntOrNull() else null
                            val calibrated = calibrateProfile(
                                profile = p,
                                target = type,
                                currentAltitudeM = alt,
                                floorNumber = floorNum,
                            )
                            if (type == RopeCalibrationTarget.FLOOR && floorNum != null) {
                                val set = calibrated.resolvedTargetFloorNumbers().toMutableSet()
                                set.remove(floorNum)
                                calibrated.copy(
                                    targetFloorNumbers = set.toList().sorted(),
                                    targetFloorKey = set.minOrNull()?.toString(),
                                )
                            } else {
                                calibrated
                            }
                        }
                        val refreshed = ropeBuildingRepository.profile.value
                        val altNow = currentAlt()
                        if (altNow != null && refreshed.floorHeights.isNotEmpty()) {
                            val nearestLocked = refreshed.floorHeights
                                .minByOrNull { (_, h) -> kotlin.math.abs(h - altNow) }
                                ?.key
                            strictFloorLockKey = nearestLocked
                            if (nearestLocked != null) {
                                stableFloorKey = nearestLocked
                            }
                            val lockMs = minOf(1_200L, ropePostCalibrateLockMs.toLong())
                            strictFloorLockUntilMs = System.currentTimeMillis() + lockMs
                            floorCandidateKey = null
                            floorCandidateSinceMs = null
                        }
                    }
                    showCalibrateDialog = false
                }) { Text(stringResource(R.string.rope_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showCalibrateDialog = false }) { Text(stringResource(R.string.rope_cancel)) }
            },
        )
    }

    if (showPoiDialog) {
        var floorDraft by remember { mutableStateOf("") }
        var heightDraft by remember { mutableStateOf("") }
        val pois = profile.toPoiList()
        AlertDialog(
            onDismissRequest = { showPoiDialog = false },
            title = { Text(stringResource(R.string.rope_poi_manage)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pois.isEmpty()) {
                        Text(stringResource(R.string.rope_poi_empty))
                    } else {
                        pois.forEach { poi ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${poi.label}: ${"%.1f".format(poi.heightM)} m", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = {
                                        val h = currentAlt() ?: return@TextButton
                                        scope.launch { ropeBuildingRepository.updateProfile { it.upsertPoi(poi.copy(heightM = h)) } }
                                    }) { Text(stringResource(R.string.rope_poi_set_here)) }
                                    TextButton(onClick = {
                                        scope.launch { ropeBuildingRepository.updateProfile { it.deletePoi(poi.id) } }
                                    }) { Text(stringResource(R.string.rope_poi_delete)) }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = floorDraft,
                        onValueChange = { floorDraft = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text(stringResource(R.string.rope_floor_number_hint)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = heightDraft,
                        onValueChange = { heightDraft = it },
                        label = { Text(stringResource(R.string.rope_poi_height_m)) },
                        singleLine = true,
                    )
                    TextButton(onClick = {
                        val key = floorDraft.trim()
                        val h = heightDraft.replace(',', '.').toDoubleOrNull() ?: currentAlt()
                        if (key.isBlank() || h == null) return@TextButton
                        val poi = RopePoi(
                            id = "floor:$key",
                            kind = RopePoiKind.FLOOR,
                            label = "Floor $key",
                            heightM = h,
                            floorKey = key,
                        )
                        scope.launch { ropeBuildingRepository.updateProfile { it.upsertPoi(poi) } }
                        floorDraft = ""
                        heightDraft = ""
                    }) { Text(stringResource(R.string.rope_poi_add_floor)) }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPoiDialog = false }) { Text(stringResource(R.string.rope_close)) }
            },
        )
    }
}

private fun parseManualFloorOverrides(raw: String): Map<Int, Double> =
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

@Composable
private fun SmallIconButton(
    icon: ImageVector,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(22.dp))
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            null,
            Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun StatusLine(label: String, value: String) {
    Text(
        text = "$label: $value",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun MarkerDot(color: Color) {
    Box(
        Modifier
            .size(4.dp)
            .clip(RoundedCornerShape(50))
            .background(color),
    )
}

@Composable
private fun InfoCard(
    roofM: Double?,
    groundM: Double?,
    estimatedFloors: Int?,
    floorHeights: Map<String, Double>,
    techFloorKey: String?,
    anchorM: Double?,
    points: List<Double?>,
) {
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val secondaryTextTone = if (isLightTheme) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Outlined.Info, null, Modifier.size(12.dp))
            Text(stringResource(R.string.rope_info_title), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        val h = if (roofM != null && groundM != null) roofM - groundM else null
        Text(
            "H: ${h?.let { "%.0fм".format(it) } ?: "—"}",
            fontSize = 9.sp,
            color = secondaryTextTone,
        )
        Text(
            "Этажей (оц.): ${estimatedFloors ?: "—"}",
            fontSize = 9.sp,
            color = secondaryTextTone,
        )
        Text(
            "Заф. этажей: ${floorHeights.size}",
            fontSize = 9.sp,
            color = secondaryTextTone,
        )
        techFloorKey?.let {
            Text("Тех: $it", fontSize = 9.sp, color = secondaryTextTone)
        }
        anchorM?.let {
            Text("Anchor: %.1fм".format(it), fontSize = 9.sp, color = secondaryTextTone)
        }
        Text(
            "P: ${points.mapIndexed { i, v -> v?.let { "${i + 1}=%.0f".format(it) } ?: "${i + 1}=—" }.joinToString(" ")}",
            fontSize = 9.sp,
            color = secondaryTextTone,
        )
    }
}

