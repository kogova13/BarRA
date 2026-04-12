package com.barra.feature.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.barra.core.model.AglMethodKind
import com.barra.core.model.BarometerRepository
import com.barra.core.model.CalibrationState
import com.barra.core.model.MslSourceKind
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Context.tryLastKnownLatLon(): Pair<Double, Double>? {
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

private fun formatRef(hpa: Double?): String =
    if (hpa != null) "%.2f гПа".format(Locale.US, hpa) else "—"

private fun formatDelta(delta: Double?): String =
    when {
        delta == null -> "—"
        delta > 1e-6 -> "+%.2f гПа".format(Locale.US, delta)
        delta < -1e-6 -> "%.2f гПа".format(Locale.US, delta)
        else -> "0"
    }

private fun mslSourceLabelStatic(kind: MslSourceKind): String = when (kind) {
    MslSourceKind.MANUAL -> "Вручную"
    MslSourceKind.OPEN_METEO -> "Open-Meteo"
    MslSourceKind.METAR -> "METAR"
}

@Composable
private fun aglMethodLabel(kind: AglMethodKind): String = when (kind) {
    AglMethodKind.MANUAL_HERE -> stringResource(R.string.calib_agl_method_here)
    AglMethodKind.DEM_MET_NO -> stringResource(R.string.calib_agl_method_dem)
}

@Composable
fun MslCalibrationDialog(
    calibration: CalibrationState,
    barometerRepository: BarometerRepository,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var manualText by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("59.9139") }
    var lonText by remember { mutableStateOf("10.7522") }
    var icaoText by remember { mutableStateOf("") }
    var suggested by remember { mutableStateOf<Double?>(null) }
    var suggestedKind by remember { mutableStateOf<MslSourceKind?>(null) }
    var suggestedDetail by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val seaInit = calibration as? CalibrationState.SeaLevel
    LaunchedEffect(seaInit?.referencePressureHpa) {
        if (manualText.isEmpty() && seaInit != null) {
            manualText = "%.2f".format(Locale.US, seaInit.referencePressureHpa)
        }
    }

    val coarseGranted = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }
    var hasCoarse by remember { mutableStateOf(coarseGranted) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCoarse = granted
    }

    val sea = calibration as? CalibrationState.SeaLevel
    val currentRef = sea?.referencePressureHpa
    val stationHpa = barometerRepository.peekLastFilteredPressureHpa()

    val manualParsed = manualText.replace(',', '.').trim().toDoubleOrNull()
    val proposed: Double? = when (tab) {
        0 -> manualParsed?.takeIf { it > 300.0 && it < 1100.0 }
        else -> suggested
    }
    val applyKind: MslSourceKind? = when (tab) {
        0 -> if (proposed != null) MslSourceKind.MANUAL else null
        1 -> suggestedKind?.takeIf { it == MslSourceKind.OPEN_METEO }
        2 -> suggestedKind?.takeIf { it == MslSourceKind.METAR }
        else -> null
    }
    val applyDetail: String? = when (tab) {
        0 -> null
        else -> suggestedDetail
    }

    val delta = if (currentRef != null && proposed != null) proposed - currentRef else null

    val currentMslSourceText = remember(sea) {
        sea?.let { s ->
            mslSourceLabelStatic(s.sourceKind) + (s.sourceDetail?.let { d -> " ($d)" } ?: "")
        } ?: "—"
    }
    val proposedSourceText = remember(applyKind, applyDetail) {
        applyKind?.let { k ->
            mslSourceLabelStatic(k) + (applyDetail?.let { d -> " ($d)" } ?: "")
        } ?: "—"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calib_msl_title)) },
        text = {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TabRow(selectedTabIndex = tab) {
                    Tab(
                        selected = tab == 0,
                        onClick = {
                            tab = 0
                            loadError = null
                        },
                        text = { Text(stringResource(R.string.calib_msl_tab_manual)) },
                    )
                    Tab(
                        selected = tab == 1,
                        onClick = {
                            tab = 1
                            loadError = null
                        },
                        text = { Text(stringResource(R.string.calib_msl_tab_open_meteo)) },
                    )
                    Tab(
                        selected = tab == 2,
                        onClick = {
                            tab = 2
                            loadError = null
                        },
                        text = { Text(stringResource(R.string.calib_msl_tab_metar)) },
                    )
                }

                Text(
                    stringResource(R.string.calib_msl_current_row, formatRef(currentRef)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.calib_msl_station_row, formatRef(stationHpa)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.calib_msl_proposed_row, formatRef(proposed)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.calib_msl_delta_row, formatDelta(delta)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.calib_msl_source_current, currentMslSourceText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.calib_msl_source_proposed, proposedSourceText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sea?.let {
                    Text(
                        stringResource(R.string.calib_msl_filter_version, it.filterVersion),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                when (tab) {
                    0 -> {
                        OutlinedTextField(
                            value = manualText,
                            onValueChange = { manualText = it },
                            label = { Text(stringResource(R.string.calib_msl_manual_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    1 -> {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = latText,
                                onValueChange = { latText = it },
                                label = { Text(stringResource(R.string.calib_lat)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = lonText,
                                onValueChange = { lonText = it },
                                label = { Text(stringResource(R.string.calib_lon)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (!hasCoarse) {
                                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    return@OutlinedButton
                                }
                                context.tryLastKnownLatLon()?.let { (la, lo) ->
                                    latText = "%.5f".format(Locale.US, la)
                                    lonText = "%.5f".format(Locale.US, lo)
                                }
                            },
                        ) {
                            Text(stringResource(R.string.calib_use_location))
                        }
                        Button(
                            onClick = {
                                val lat = latText.replace(',', '.').toDoubleOrNull()
                                val lon = lonText.replace(',', '.').toDoubleOrNull()
                                if (lat == null || lon == null) {
                                    loadError = context.getString(R.string.calib_bad_coords)
                                    return@Button
                                }
                                scope.launch {
                                    loading = true
                                    loadError = null
                                    val result = barometerRepository.fetchSuggestedMslOpenMeteo(lat, lon)
                                    loading = false
                                    result.onSuccess { p ->
                                        suggested = p
                                        suggestedKind = MslSourceKind.OPEN_METEO
                                        suggestedDetail = "%.5f,%.5f".format(Locale.US, lat, lon)
                                    }.onFailure { e ->
                                        loadError = e.message ?: "Open-Meteo"
                                    }
                                }
                            },
                            enabled = !loading,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(
                                        Modifier.height(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                                Text(stringResource(R.string.calib_fetch_open_meteo))
                            }
                        }
                    }
                    2 -> {
                        OutlinedTextField(
                            value = icaoText,
                            onValueChange = { icaoText = it.uppercase(Locale.US) },
                            label = { Text(stringResource(R.string.calib_icao_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                val id = icaoText.trim()
                                if (id.length !in 3..4) {
                                    loadError = context.getString(R.string.calib_bad_icao)
                                    return@Button
                                }
                                scope.launch {
                                    loading = true
                                    loadError = null
                                    val result = barometerRepository.fetchSuggestedMslMetar(id)
                                    loading = false
                                    result.onSuccess { p ->
                                        suggested = p
                                        suggestedKind = MslSourceKind.METAR
                                        suggestedDetail = id
                                    }.onFailure { e ->
                                        loadError = e.message ?: "METAR"
                                    }
                                }
                            },
                            enabled = !loading,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(
                                        Modifier.height(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                                Text(stringResource(R.string.calib_fetch_metar))
                            }
                        }
                    }
                }

                loadError?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val p = proposed ?: return@TextButton
                    val k = applyKind ?: return@TextButton
                    scope.launch {
                        barometerRepository.applyMslCalibration(p, k, applyDetail)
                        onDismiss()
                    }
                },
                enabled = proposed != null && applyKind != null && !loading,
            ) {
                Text(stringResource(R.string.calib_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.calib_cancel))
            }
        },
    )
}

@Composable
fun AglCalibrationDialog(
    calibration: CalibrationState,
    barometerRepository: BarometerRepository,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var latText by remember { mutableStateOf("59.9139") }
    var lonText by remember { mutableStateOf("10.7522") }
    var demLoading by remember { mutableStateOf(false) }
    var demError by remember { mutableStateOf<String?>(null) }

    val coarseGranted = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }
    var hasCoarse by remember { mutableStateOf(coarseGranted) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCoarse = granted
    }

    LaunchedEffect(hasCoarse) {
        if (hasCoarse) {
            context.tryLastKnownLatLon()?.let { (la, lo) ->
                latText = "%.5f".format(Locale.US, la)
                lonText = "%.5f".format(Locale.US, lo)
            }
        }
    }

    val obj = calibration as? CalibrationState.ObjectBase
    val timeFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calib_agl_title)) },
        text = {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                obj?.let { o ->
                    Text(
                        stringResource(
                            R.string.calib_agl_time,
                            timeFmt.format(Date(o.calibratedAtMillis)),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(R.string.calib_agl_method_row, aglMethodLabel(o.methodKind)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(
                            R.string.calib_agl_gps_row,
                            o.gpsQualitySummary ?: "—",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(
                            R.string.calib_agl_dem_row,
                            o.demQualitySummary ?: "—",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } ?: Text(
                    stringResource(R.string.calib_agl_no_meta),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    stringResource(R.string.calib_agl_dem_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text(stringResource(R.string.calib_lat)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = { lonText = it },
                        label = { Text(stringResource(R.string.calib_lon)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (!hasCoarse) {
                            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            return@OutlinedButton
                        }
                        context.tryLastKnownLatLon()?.let { (la, lo) ->
                            latText = "%.5f".format(Locale.US, la)
                            lonText = "%.5f".format(Locale.US, lo)
                        }
                    },
                ) {
                    Text(stringResource(R.string.calib_use_location))
                }

                demError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = {
                        val lat = latText.replace(',', '.').toDoubleOrNull()
                        val lon = lonText.replace(',', '.').toDoubleOrNull()
                        if (lat == null || lon == null) {
                            demError = context.getString(R.string.calib_bad_coords)
                            return@Button
                        }
                        scope.launch {
                            demLoading = true
                            demError = null
                            var gpsQ: String? = null
                            if (hasCoarse) {
                                @Suppress("MissingPermission")
                                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                                val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                                    ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                                loc?.accuracy?.takeIf { it.isFinite() }?.let { acc ->
                                    gpsQ = "±%.0f м".format(Locale.US, acc)
                                }
                            }
                            val r = barometerRepository.startAglDemMetNoAlignment(
                                latitude = lat,
                                longitude = lon,
                                maxHpaPerHour = 0.3,
                                gpsQualitySummary = gpsQ,
                            )
                            demLoading = false
                            r.onFailure { e ->
                                demError = e.message ?: context.getString(R.string.calib_agl_dem_failed)
                            }
                        }
                    },
                    enabled = !demLoading,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (demLoading) {
                            CircularProgressIndicator(
                                Modifier.height(20.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        Text(stringResource(R.string.calib_agl_dem_metno))
                    }
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            barometerRepository.setObjectBaseCalibration()
                        }
                    },
                ) {
                    Text(stringResource(R.string.calib_agl_zero_here))
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            barometerRepository.resetAglCalibration()
                            onDismiss()
                        }
                    },
                ) {
                    Text(stringResource(R.string.calib_agl_reset))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.calib_close))
            }
        },
    )
}
