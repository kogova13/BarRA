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
import androidx.compose.foundation.layout.width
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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

private data class MetarAirport(
    val icao: String,
    val name: String,
    val lat: Double,
    val lon: Double,
)

private const val METAR_RECENTS_PREFS = "metar_recent_icao"
private const val METAR_RECENTS_KEY = "recent_icao_csv"
private const val METAR_RECENTS_MAX = 3

private val knownMetarAirports = listOf(
    MetarAirport("UUEE", "Sheremetyevo", 55.9726, 37.4146),
    MetarAirport("UUDD", "Domodedovo", 55.4088, 37.9063),
    MetarAirport("UUWW", "Vnukovo", 55.5915, 37.2615),
    MetarAirport("ULLI", "Pulkovo", 59.8003, 30.2625),
    MetarAirport("USSS", "Koltsovo", 56.7431, 60.8027),
    MetarAirport("UNNT", "Tolmachevo", 55.0126, 82.6507),
    MetarAirport("URSS", "Sochi", 43.4499, 39.9566),
    MetarAirport("USTR", "Roshchino", 57.1684, 65.3161),
    MetarAirport("UMMS", "Minsk", 53.8825, 28.0307),
    MetarAirport("EPWA", "Warsaw Chopin", 52.1657, 20.9671),
    MetarAirport("EDDB", "Berlin Brandenburg", 52.3667, 13.5033),
    MetarAirport("EFHK", "Helsinki", 60.3172, 24.9633),
    MetarAirport("ESSA", "Stockholm Arlanda", 59.6519, 17.9186),
    MetarAirport("EKCH", "Copenhagen", 55.6181, 12.6560),
    MetarAirport("EGLL", "London Heathrow", 51.4700, -0.4543),
    MetarAirport("LFPG", "Paris Charles de Gaulle", 49.0097, 2.5479),
    MetarAirport("EHAM", "Amsterdam Schiphol", 52.3105, 4.7683),
    MetarAirport("LEMD", "Madrid Barajas", 40.4983, -3.5676),
    MetarAirport("LIRF", "Rome Fiumicino", 41.8003, 12.2389),
    MetarAirport("KJFK", "New York JFK", 40.6413, -73.7781),
    MetarAirport("KLAX", "Los Angeles", 33.9416, -118.4085),
    MetarAirport("KORD", "Chicago O'Hare", 41.9742, -87.9073),
    MetarAirport("CYYZ", "Toronto Pearson", 43.6777, -79.6248),
    MetarAirport("RJTT", "Tokyo Haneda", 35.5494, 139.7798),
    MetarAirport("RJAA", "Tokyo Narita", 35.7719, 140.3929),
    MetarAirport("VHHH", "Hong Kong", 22.3080, 113.9185),
    MetarAirport("ZBAA", "Beijing Capital", 40.0799, 116.6031),
    MetarAirport("OMDB", "Dubai", 25.2532, 55.3657),
)

private fun Context.readRecentMetarIcaos(): List<String> {
    val raw = getSharedPreferences(METAR_RECENTS_PREFS, Context.MODE_PRIVATE)
        .getString(METAR_RECENTS_KEY, "")
        .orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(',')
        .map { it.trim().uppercase(Locale.US) }
        .filter { it.length in 3..4 }
        .distinct()
        .take(METAR_RECENTS_MAX)
}

private fun Context.pushRecentMetarIcao(icao: String): List<String> {
    val normalized = icao.trim().uppercase(Locale.US)
    if (normalized.length !in 3..4) return readRecentMetarIcaos()
    val updated = listOf(normalized) + readRecentMetarIcaos().filterNot { it == normalized }
    val top = updated.take(METAR_RECENTS_MAX)
    getSharedPreferences(METAR_RECENTS_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(METAR_RECENTS_KEY, top.joinToString(","))
        .apply()
    return top
}

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return r * c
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
    var recentMetarIcaos by remember { mutableStateOf(context.readRecentMetarIcaos()) }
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
    val nearestMetarAirports = remember(latText, lonText) {
        val lat = latText.replace(',', '.').toDoubleOrNull()
        val lon = lonText.replace(',', '.').toDoubleOrNull()
        if (lat == null || lon == null) {
            emptyList()
        } else {
            knownMetarAirports
                .sortedBy { haversineKm(lat, lon, it.lat, it.lon) }
                .take(3)
        }
    }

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
                        if (nearestMetarAirports.isNotEmpty()) {
                            Text(
                                stringResource(R.string.calib_metar_nearest_title),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            nearestMetarAirports.forEach { airport ->
                                OutlinedButton(
                                    onClick = { icaoText = airport.icao },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("${airport.icao} • ${airport.name}")
                                }
                            }
                        }
                        if (recentMetarIcaos.isNotEmpty()) {
                            Text(
                                stringResource(R.string.calib_metar_recent_title),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                recentMetarIcaos.forEach { recent ->
                                    OutlinedButton(
                                        onClick = { icaoText = recent },
                                        modifier = Modifier.width(96.dp),
                                    ) {
                                        Text(recent)
                                    }
                                }
                            }
                        }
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
                                        recentMetarIcaos = context.pushRecentMetarIcao(id)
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
