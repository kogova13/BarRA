package com.barra.feature.rope

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.barra.core.math.estimateBuildingFloorCount
import com.barra.core.model.AltitudeSample
import com.barra.core.model.RopeBuildingProfile
import java.util.Locale
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

internal data class RopeGpsSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float?,
    val timeMillis: Long,
)

@SuppressLint("MissingPermission")
internal fun Context.tryReadLastKnownGps(): RopeGpsSnapshot? {
    val ok = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    if (!ok) return null
    val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    var best: android.location.Location? = null
    for (p in providers) {
        val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
        if (best == null || loc.time > best.time) {
            best = loc
        }
    }
    val l = best ?: return null
    return RopeGpsSnapshot(
        latitude = l.latitude,
        longitude = l.longitude,
        accuracyM = if (l.hasAccuracy()) l.accuracy else null,
        timeMillis = l.time,
    )
}

private const val WIZARD_STEPS = 3

private fun String.toDefaultBuildingName(): String {
    val raw = substringBefore(',').trim()
    if (raw.isEmpty()) return this.trim()
    return raw
}

private suspend fun Context.reverseGeocodeAddress(snapshot: RopeGpsSnapshot): String? {
    val geocoder = Geocoder(this, Locale.getDefault())
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(snapshot.latitude, snapshot.longitude, 1) { list ->
                    val line = list.firstOrNull()?.getAddressLine(0)
                    continuation.resume(line)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(snapshot.latitude, snapshot.longitude, 1)
                ?.firstOrNull()
                ?.getAddressLine(0)
        }
    }.getOrNull()
}

private fun Context.openInGoogleMaps(snapshot: RopeGpsSnapshot, label: String) {
    val encodedLabel = Uri.encode(label.ifBlank { "Building" })
    val uri = Uri.parse("geo:${snapshot.latitude},${snapshot.longitude}?q=${snapshot.latitude},${snapshot.longitude}($encodedLabel)")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.google.android.apps.maps")
    }
    val fallback = Intent(Intent.ACTION_VIEW, uri)
    runCatching { startActivity(intent) }.getOrElse {
        runCatching { startActivity(fallback) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RopeNewBuildingWizard(
    resetNonce: Int,
    altitudeSample: AltitudeSample?,
    initialProfile: RopeBuildingProfile = RopeBuildingProfile.Empty,
    editorTitle: String = "Новое здание",
    onCancel: () -> Unit,
    onFinished: (RopeBuildingProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var gpsSnapshot by remember(resetNonce) { mutableStateOf(context.tryReadLastKnownGps()) }
    var step by remember(resetNonce) { mutableIntStateOf(0) }
    var name by remember(resetNonce) { mutableStateOf(initialProfile.name) }
    var resolvedAddress by remember(resetNonce) { mutableStateOf(initialProfile.address) }
    var gpsHint by remember(resetNonce) { mutableStateOf<String?>(null) }
    var addressRefreshNonce by remember(resetNonce) { mutableIntStateOf(0) }
    var groundM by remember(resetNonce) { mutableStateOf<Double?>(initialProfile.groundM) }
    var roofM by remember(resetNonce) { mutableStateOf<Double?>(initialProfile.roofM) }
    var hasZeroFloor by remember(resetNonce) { mutableStateOf(initialProfile.hasZeroFloor) }
    var zeroFloorM by remember(resetNonce) { mutableStateOf<Double?>(initialProfile.floorHeights["0"]) }
    var hasGroundB by remember(resetNonce) { mutableStateOf(initialProfile.points.firstOrNull() != null) }
    var groundBM by remember(resetNonce) { mutableStateOf<Double?>(initialProfile.points.firstOrNull()) }
    val initialFloorEntries = remember(resetNonce) {
        initialProfile.floorHeights.entries
            .mapNotNull { (k, v) -> k.toIntOrNull()?.takeIf { it != 0 }?.let { it to v } }
            .sortedBy { it.first }
    }
    var extraNum1 by remember(resetNonce) { mutableStateOf(initialFloorEntries.getOrNull(0)?.first?.toString().orEmpty()) }
    var extraH1 by remember(resetNonce) { mutableStateOf<Double?>(initialFloorEntries.getOrNull(0)?.second) }
    var extraNum2 by remember(resetNonce) { mutableStateOf(initialFloorEntries.getOrNull(1)?.first?.toString().orEmpty()) }
    var extraH2 by remember(resetNonce) { mutableStateOf<Double?>(initialFloorEntries.getOrNull(1)?.second) }
    var selectedTargets by remember(resetNonce) { mutableStateOf(initialProfile.resolvedTargetFloorNumbers().toSet()) }
    var errorHint by remember(resetNonce) { mutableStateOf<String?>(null) }

    LaunchedEffect(resetNonce, addressRefreshNonce) {
        gpsSnapshot = context.tryReadLastKnownGps()
        val snapshot = gpsSnapshot
        if (snapshot != null) {
            resolvedAddress = context.reverseGeocodeAddress(snapshot)
            gpsHint = null
            if (name.isBlank()) {
                name = resolvedAddress?.takeIf { it.isNotBlank() }?.toDefaultBuildingName() ?: "Новый объект"
            }
        } else {
            gpsHint = "GPS недоступен. Проверьте разрешение и геолокацию. Можно сохранить без GPS."
            if (name.isBlank()) name = "GPS объект"
        }
    }

    val currentAlt = { altitudeSample?.altitudeMeters }

    val floorHeights = remember(
        hasZeroFloor,
        zeroFloorM,
        extraNum1,
        extraH1,
        extraNum2,
        extraH2,
    ) {
        buildMap {
            if (hasZeroFloor && zeroFloorM != null) put("0", zeroFloorM!!)
            extraNum1.toIntOrNull()?.let { n ->
                extraH1?.let { put(n.toString(), it) }
            }
            extraNum2.toIntOrNull()?.let { n ->
                extraH2?.let { put(n.toString(), it) }
            }
        }
    }

    val candidateFloors = remember(floorHeights) {
        floorHeights.keys.mapNotNull { it.toIntOrNull() }.distinct().sorted()
    }

    val estFloors = remember(groundM, roofM, floorHeights) {
        estimateBuildingFloorCount(groundM, roofM, floorHeights)
    }
    val heightM = remember(groundM, roofM) {
        if (groundM != null && roofM != null) roofM!! - groundM!! else null
    }

    fun buildProfile(): RopeBuildingProfile {
        val targets = selectedTargets.sorted()
        val targetKey = targets.firstOrNull()?.toString()
        val basementAuto = if (groundM != null && zeroFloorM != null) {
            val d = zeroFloorM!! - groundM!!
            if (d > 5.0) (d / 5.0).toInt().coerceAtLeast(1) else 0
        } else {
            0
        }
        return RopeBuildingProfile(
            name = name.trim(),
            address = resolvedAddress?.trim()?.ifBlank { null },
            roofM = roofM,
            groundM = groundM,
            floorHeights = floorHeights,
            targetFloorKey = targetKey,
            techFloorKey = null,
            points = listOf(groundBM, null, null),
            anchorM = null,
            alarmEnabled = false,
            alarmStartM = 5f,
            catalogBuildingId = null,
            hasZeroFloor = hasZeroFloor,
            basementFloorsCount = if (basementAuto > 0) basementAuto else null,
            targetFloorNumbers = targets,
            activeTargetFloorNumber = targets.firstOrNull(),
        )
    }

    fun canGoNext(): Boolean {
        errorHint = null
        return when (step) {
            0 -> name.isNotBlank()
            1 -> true
            2 -> true
            else -> false
        }
    }

    fun goNext() {
        if (!canGoNext()) {
            errorHint = context.getString(R.string.rope_wizard_validation)
            return
        }
        if (step < WIZARD_STEPS - 1) step++
    }

    fun save() {
        if (name.trim().isEmpty()) {
            name = "Новый объект"
        }
        val hasAnyReference = listOfNotNull(
            roofM,
            groundM,
            groundBM,
            zeroFloorM,
            extraH1,
            extraH2,
        ).isNotEmpty()
        if (!hasAnyReference && name.trim().isBlank()) {
            errorHint = context.getString(R.string.rope_wizard_need_name)
            return
        }
        errorHint = null
        onFinished(buildProfile())
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(editorTitle, style = MaterialTheme.typography.titleMedium)
            gpsSnapshot?.let { gps ->
                Text(
                    "GPS: %.5f, %.5f".format(gps.latitude, gps.longitude),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    resolvedAddress ?: "Адрес определяется...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        context.openInGoogleMaps(gps, name)
                    }) {
                        Text("Открыть в Google Maps")
                    }
                    TextButton(onClick = {
                        addressRefreshNonce += 1
                    }) {
                        Text("Обновить GPS/адрес")
                    }
                }
            }
            gpsHint?.let {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = { resolvedAddress = null }) {
                        Text("Сохранить без GPS/адреса")
                    }
                }
            }
        }
        Text(
            "$editorTitle · ${context.getString(R.string.rope_wizard_progress, step + 1, WIZARD_STEPS)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when (step) {
            0 -> {
                Text(stringResource(R.string.rope_wizard_step_name), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.rope_building_name_hint)) },
                )
                OutlinedTextField(
                    value = resolvedAddress.orEmpty(),
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    readOnly = true,
                    enabled = false,
                    label = { Text("Адрес по GPS") },
                )
            }
            1 -> {
                Text(stringResource(R.string.rope_wizard_step_markers), style = MaterialTheme.typography.titleSmall)
                val currentAltM = currentAlt()
                Text(
                    if (currentAltM != null) stringResource(R.string.rope_meters_format, currentAltM)
                    else stringResource(R.string.rope_wizard_need_altitude),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.rope_wizard_any_order_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                TextButton(
                    onClick = {
                        val v = currentAlt() ?: return@TextButton
                        roofM = v
                    },
                    enabled = currentAltM != null,
                ) { Text(stringResource(R.string.rope_wizard_fix_roof)) }
                roofM?.let { Text(stringResource(R.string.rope_wizard_fixed_format, it)) }

                TextButton(
                    onClick = {
                        val v = currentAlt() ?: return@TextButton
                        groundM = v
                    },
                    enabled = currentAltM != null,
                ) { Text(stringResource(R.string.rope_wizard_fix_ground)) }
                groundM?.let {
                    Text(stringResource(R.string.rope_wizard_fixed_format, it))
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.rope_wizard_has_ground_b))
                    Switch(
                        checked = hasGroundB,
                        onCheckedChange = {
                            hasGroundB = it
                            if (!it) groundBM = null
                        },
                    )
                }
                if (hasGroundB) {
                    Button(
                        onClick = {
                            val v = currentAlt() ?: return@Button
                            groundBM = v
                        },
                        enabled = currentAltM != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.rope_wizard_fix_ground_b))
                    }
                    groundBM?.let { Text(stringResource(R.string.rope_wizard_fixed_format, it)) }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.rope_wizard_has_zero))
                    Switch(checked = hasZeroFloor, onCheckedChange = { hasZeroFloor = it })
                }
                if (hasZeroFloor) {
                    Button(
                        onClick = {
                            val v = currentAlt() ?: return@Button
                            zeroFloorM = v
                        },
                        enabled = currentAltM != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.rope_wizard_fix_zero))
                    }
                    zeroFloorM?.let { Text(stringResource(R.string.rope_wizard_fixed_format, it)) }
                }

                OutlinedTextField(
                    value = extraNum1,
                    onValueChange = { s -> extraNum1 = s.filter { c -> c.isDigit() || c == '-' } },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.rope_floor_number_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Button(
                    onClick = {
                        val v = currentAlt() ?: return@Button
                        if (extraNum1.toIntOrNull() == null) return@Button
                        extraH1 = v
                    },
                    enabled = currentAltM != null && extraNum1.toIntOrNull() != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.rope_wizard_fix_floor))
                }
                extraH1?.let { Text(stringResource(R.string.rope_wizard_fixed_format, it)) }

                OutlinedTextField(
                    value = extraNum2,
                    onValueChange = { s -> extraNum2 = s.filter { c -> c.isDigit() || c == '-' } },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.rope_floor_number_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Button(
                    onClick = {
                        val v = currentAlt() ?: return@Button
                        if (extraNum2.toIntOrNull() == null) return@Button
                        extraH2 = v
                    },
                    enabled = currentAltM != null && extraNum2.toIntOrNull() != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.rope_wizard_fix_floor))
                }
                extraH2?.let { Text(stringResource(R.string.rope_wizard_fixed_format, it)) }
            }
            2 -> {
                Text(stringResource(R.string.rope_wizard_step_review), style = MaterialTheme.typography.titleSmall)
                heightM?.let {
                    Text(stringResource(R.string.rope_wizard_height_est, it))
                }
                estFloors?.let {
                    Text(stringResource(R.string.rope_wizard_floors_est, it))
                }
                groundBM?.let {
                    Text(stringResource(R.string.rope_wizard_ground_b_est, it))
                }
                val refCount = listOfNotNull(roofM, groundM, groundBM, zeroFloorM, extraH1, extraH2).size
                if (refCount < 2) {
                    Text(
                        stringResource(R.string.rope_wizard_need_floor_mark),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(stringResource(R.string.rope_wizard_pick_targets), style = MaterialTheme.typography.titleSmall)
                if (candidateFloors.isEmpty()) {
                    Text(
                        stringResource(R.string.rope_wizard_need_floor_mark),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        candidateFloors.forEach { fn ->
                            FilterChip(
                                selected = fn in selectedTargets,
                                onClick = {
                                    selectedTargets = if (fn in selectedTargets) {
                                        selectedTargets - fn
                                    } else {
                                        selectedTargets + fn
                                    }
                                },
                                label = { Text(fn.toString()) },
                            )
                        }
                    }
                }
            }
        }

        errorHint?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.rope_cancel))
            }
            if (step > 0) {
                TextButton(onClick = { step-- }) {
                    Text(stringResource(R.string.rope_wizard_prev))
                }
            }
            if (step < WIZARD_STEPS - 1) {
                Button(onClick = { goNext() }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.rope_wizard_next))
                }
            } else {
                Button(
                    onClick = { save() },
                    modifier = Modifier.weight(1f),
                    enabled = true,
                ) {
                    Text(stringResource(R.string.rope_wizard_save))
                }
            }
        }
    }
}
