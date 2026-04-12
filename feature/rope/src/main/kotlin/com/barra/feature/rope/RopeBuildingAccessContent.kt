package com.barra.feature.rope

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.outlined.NavigateBefore
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.SmartButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.AltitudeSample
import com.barra.core.model.RopeBuildingProfile
import com.barra.core.model.RopeBuildingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val ChipBlue = Color(0xFF3B82F6)
private val ChipGreen = Color(0xFF22C55E)
private val ChipYellow = Color(0xFFEAB308)
private val ChipOrange = Color(0xFFF97316)

@Composable
internal fun RopeBuildingAccessContent(
    altitudeSample: AltitudeSample?,
    ropeBuildingRepository: RopeBuildingRepository,
    scope: CoroutineScope,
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
    var nameDraft by remember { mutableStateOf("") }

    val floorLabels = remember {
        buildList {
            add("R")
            for (i in 20 downTo 0) add("$i")
            add("T")
            add("L")
        }
    }

    val climberM = altitudeSample?.altitudeMeters
    val climberVs = altitudeSample?.verticalSpeedMps ?: 0.0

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
    val altState = rememberUpdatedState(climberM)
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
        while (true) {
            delay(50)
            val p = profileState.value
            if (!p.alarmEnabled || lockedState.value) {
                variableTone.targetVolume = 0f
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
            if (d >= startM) {
                variableTone.targetVolume = 0f
                continue
            }
            val t = (1f - (d / startM).toFloat()).coerceIn(0f, 1f)
            variableTone.targetHz = 420.0 + t * 1680.0
            variableTone.targetVolume = 0.08f + t * 0.28f
        }
    }

    fun currentAlt(): Double? = climberM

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
        estimateFloorCount(groundM, roofM, floorHeights)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.rope_accuracy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (uiLocked) {
            Text(
                stringResource(R.string.rope_locked),
                color = MaterialTheme.colorScheme.tertiary,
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
                scope.launch { ropeBuildingRepository.saveCurrentToLibrary() }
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
                .height(420.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LazyColumn(
                Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(floorLabels, key = { it }) { label ->
                    val sel = selectedFloorKey == label
                    val fixed = floorHeights.containsKey(label)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                2.dp,
                                if (sel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(8.dp),
                            )
                            .background(
                                if (fixed) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            )
                            .clickable(enabled = !uiLocked) {
                                selectedFloorKey = label
                                val alt = currentAlt() ?: return@clickable
                                scope.launch {
                                    ropeBuildingRepository.updateProfile { p ->
                                        p.copy(floorHeights = p.floorHeights + (label to alt))
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                val hPx = maxHeight
                val g = groundM
                val r = roofM
                fun fracForAlt(m: Double?): Float? {
                    if (g == null || r == null || r <= g + 0.01) return null
                    return ((m ?: return null) - g).toFloat() / (r - g).toFloat()
                }

                roofM?.let { rv ->
                    val f = fracForAlt(rv) ?: 1f
                    HeightChip(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = hPx * (1f - f)),
                        color = ChipBlue,
                        icon = Icons.Outlined.ExpandLess,
                        text = "%.0f м".format(rv),
                        iconAbove = true,
                    )
                }

                climberM?.let { cv ->
                    val f = fracForAlt(cv) ?: 0.5f
                    HeightChip(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = hPx * (1f - f)),
                        color = ChipGreen,
                        icon = Icons.Outlined.Place,
                        text = "P1 · %.0f м".format(cv),
                        iconAbove = false,
                    )
                }

                anchorM?.let { av ->
                    val f = fracForAlt(av) ?: 0.45f
                    HeightChip(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = hPx * (1f - f) + 36.dp),
                        color = ChipYellow,
                        icon = Icons.Outlined.NavigateBefore,
                        text = "%.0f м".format(av),
                        iconAbove = false,
                        iconLeft = true,
                    )
                }

                groundM?.let { gv ->
                    val f = fracForAlt(gv) ?: 0f
                    HeightChip(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = hPx * f),
                        color = ChipOrange,
                        icon = Icons.Outlined.ExpandMore,
                        text = "%.0f м".format(gv),
                        iconAbove = false,
                    )
                }
            }

            Column(
                Modifier.width(104.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActionPill(Icons.Outlined.HomeWork, stringResource(R.string.rope_roof), enabled = !uiLocked) {
                    currentAlt()?.let { a ->
                        scope.launch { ropeBuildingRepository.updateProfile { it.copy(roofM = a) } }
                    }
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
                ActionPill(Icons.Outlined.Notifications, stringResource(R.string.rope_sound), enabled = !uiLocked) {
                    showAlarmDialog = true
                }
                Box(
                    Modifier
                        .fillMaxWidth()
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
                    floorLabels.forEach { k ->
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
}

@Composable
private fun HeightChip(
    modifier: Modifier,
    color: Color,
    icon: ImageVector,
    text: String,
    iconAbove: Boolean,
    iconLeft: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (iconLeft) {
            Icon(icon, null, Modifier.size(14.dp), tint = Color.Black)
        }
        if (iconAbove) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, Modifier.size(12.dp), tint = Color.White)
                Text(text, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            if (!iconLeft) {
                Icon(icon, null, Modifier.size(12.dp), tint = if (color == ChipYellow) Color.Black else Color.White)
            }
            Text(
                text,
                color = if (color == ChipYellow) Color.Black else Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SmallIconButton(
    icon: ImageVector,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(20.dp))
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
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(14.dp))
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Этажей (оц.): ${estimatedFloors ?: "—"}",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Заф. этажей: ${floorHeights.size}",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        techFloorKey?.let {
            Text("Тех: $it", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        anchorM?.let {
            Text("Anchor: %.1fм".format(it), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "P: ${points.mapIndexed { i, v -> v?.let { "${i + 1}=%.0f".format(it) } ?: "${i + 1}=—" }.joinToString(" ")}",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun estimateFloorCount(
    groundM: Double?,
    roofM: Double?,
    floorHeights: Map<String, Double>,
): Int? {
    val g = groundM ?: return null
    val r = roofM ?: return null
    if (r <= g + 1.0) return null
    val numericHeights = floorHeights.entries
        .filter { it.key.all { ch -> ch.isDigit() } }
        .map { it.value }
        .filter { it in g..r }
        .sorted()
    if (numericHeights.size < 2) return null
    val steps = numericHeights.zipWithNext { a, b -> b - a }.filter { it > 0.8 }
    if (steps.isEmpty()) return null
    val step = steps.average().coerceAtLeast(1.0)
    return ((r - g) / step).roundToInt().coerceIn(1, 200)
}
