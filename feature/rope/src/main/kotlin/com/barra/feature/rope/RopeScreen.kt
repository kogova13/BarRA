package com.barra.feature.rope

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.AltitudeSample
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.AltitudeUnit
import com.barra.core.model.AppSettings
import com.barra.core.model.BarometerRepository
import com.barra.core.model.MslSourceKind
import com.barra.core.model.PollingMode
import com.barra.core.model.PressureUnit
import com.barra.core.model.RopeBuildingProfile
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.RopeHistoryRepository
import com.barra.core.model.RopeSessionController
import com.barra.core.model.RopeSessionSummary
import com.barra.core.model.SettingsRepository
import com.barra.core.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun RopeScreen(
    barometerRepository: BarometerRepository,
    ropeSessionController: RopeSessionController,
    ropeHistoryRepository: RopeHistoryRepository,
    ropeBuildingRepository: RopeBuildingRepository,
    settingsRepository: SettingsRepository,
    foregroundRecordingActiveFlow: StateFlow<Boolean>,
    onStartBackgroundRecording: () -> Unit,
    onStopBackgroundRecording: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activity = LocalContext.current as? ComponentActivity

    var altitude by remember { mutableStateOf<AltitudeSample?>(null) }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeAltitudeForRopeDisplay().collect { altitude = it }
    }

    val activeSessionId by ropeSessionController.activeSessionId
        .collectAsStateWithLifecycle(initialValue = null)
    val sessions by ropeHistoryRepository.observePastSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)
    val backgroundRecordingActive by foregroundRecordingActiveFlow.collectAsStateWithLifecycle()

    var permissionDeniedHint by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDeniedHint = false
            onStartBackgroundRecording()
        } else {
            permissionDeniedHint = true
        }
    }

    val scope = rememberCoroutineScope()
    val timeFmt = rememberTimeFormatter()

    fun startBackgroundRecordingAfterPermission() {
        val act = activity ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ok = ContextCompat.checkSelfPermission(
                act,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (ok) {
                permissionDeniedHint = false
                onStartBackgroundRecording()
            } else {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onStartBackgroundRecording()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.rope_tracking_mode),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.rope_tracking_mode_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.ropeTrackingEnabled,
                onCheckedChange = { v -> scope.launch { settingsRepository.setRopeTrackingEnabled(v) } },
            )
        }

        if (settings.pollingMode != PollingMode.HIGH) {
            Text(
                stringResource(R.string.rope_high_polling_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        RopeBuildingAccessContent(
            altitudeSample = altitude,
            ropeBuildingRepository = ropeBuildingRepository,
            scope = scope,
        )

        Text(stringResource(R.string.rope_recording_section), style = MaterialTheme.typography.titleMedium)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.rope_session_card_title), style = MaterialTheme.typography.titleMedium)
                if (activeSessionId == null) {
                    Text(stringResource(R.string.rope_no_active_session), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        stringResource(R.string.rope_session_active, activeSessionId!!.take(13)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { scope.launch { ropeSessionController.startSession() } },
                    ) {
                        Text(stringResource(R.string.rope_start))
                    }
                    Button(
                        onClick = { scope.launch { ropeSessionController.endSession() } },
                        enabled = activeSessionId != null,
                    ) {
                        Text(stringResource(R.string.rope_stop))
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.rope_background_card_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.rope_background_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (permissionDeniedHint) {
                    Text(
                        stringResource(R.string.rope_notif_required),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { startBackgroundRecordingAfterPermission() },
                        enabled = !backgroundRecordingActive,
                    ) {
                        Text(stringResource(R.string.rope_bg_start))
                    }
                    Button(
                        onClick = onStopBackgroundRecording,
                        enabled = backgroundRecordingActive,
                    ) {
                        Text(stringResource(R.string.rope_bg_stop))
                    }
                }
            }
        }

        Text(stringResource(R.string.rope_past_sessions), style = MaterialTheme.typography.titleMedium)

        if (sessions.isEmpty()) {
            Text(
                stringResource(R.string.rope_no_sessions),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sessions.forEach { s ->
                    SessionCard(s, timeFmt)
                }
            }
        }
    }
}

@Composable
private fun rememberTimeFormatter(): DateTimeFormatter {
    return androidx.compose.runtime.remember {
        DateTimeFormatter.ofPattern("MMM d, HH:mm:ss")
            .withZone(ZoneId.systemDefault())
    }
}

@Composable
private fun SessionCard(
    session: RopeSessionSummary,
    timeFmt: DateTimeFormatter,
) {
    val start = remember(session.startMillis, timeFmt) {
        timeFmt.format(Instant.ofEpochMilli(session.startMillis))
    }
    val end = remember(session.endMillis, timeFmt) {
        timeFmt.format(Instant.ofEpochMilli(session.endMillis))
    }
    val durationSec = (session.endMillis - session.startMillis).coerceAtLeast(0) / 1000.0

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(session.sessionId.take(10) + "…", style = MaterialTheme.typography.labelMedium)
            Text("$start → $end", style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(
                    R.string.rope_session_samples,
                    session.sampleCount.toInt(),
                    durationSec,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private object PreviewBarometerRepository : BarometerRepository {
    override fun observeLivePressure() = flowOf(
        FilteredPressureSample(
            System.currentTimeMillis(),
            1013.0,
            shockContaminated = false,
            baroWeatherPressureHpa = 1012.85,
        ),
    )
    override fun observeLiveAltitude() = flowOf(
        AltitudeSample(System.currentTimeMillis(), 40.0, verticalSpeedMps = 0.3),
    )
    override fun observeAltitudeForRopeDisplay() = observeLiveAltitude()
    override fun observeTrend(windowHours: Int) = flowOf(
        com.barra.core.model.TrendSummary(
            windowHours = windowHours,
            startPressureHpa = 1012.0,
            endPressureHpa = 1013.0,
            deltaHpa = 1.0,
            computedAtMillis = System.currentTimeMillis(),
        ),
    )
    override fun observeCalibration() = flowOf(
        com.barra.core.model.CalibrationState.SeaLevel(1013.25, 0L),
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
    override fun peekLastFilteredPressureHpa(): Double? = 1013.0
    override suspend fun resetAglCalibration() {}
    override suspend fun startAglDemMetNoAlignment(
        latitude: Double,
        longitude: Double,
        maxHpaPerHour: Double,
        gpsQualitySummary: String?,
    ): Result<Unit> = Result.success(Unit)
    override fun cancelAglDemAlignment() {}
}

private object PreviewRopeSessionController : RopeSessionController {
    override val activeSessionId = flowOf<String?>(null)
    override suspend fun startSession(): String = "preview-session"
    override suspend fun endSession() {}
}

private object PreviewRopeHistoryRepository : RopeHistoryRepository {
    override fun observePastSessions() = flowOf(
        listOf(
            RopeSessionSummary(
                sessionId = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
                startMillis = System.currentTimeMillis() - 3600_000L,
                endMillis = System.currentTimeMillis(),
                sampleCount = 1200L,
            ),
        ),
    )
}

private object PreviewSettingsRepository : SettingsRepository {
    override val settings = flowOf(
        AppSettings.Default.copy(pollingMode = PollingMode.HIGH),
    )
    override suspend fun setThemeMode(mode: ThemeMode) {}
    override suspend fun setDynamicColorsEnabled(enabled: Boolean) {}
    override suspend fun setGlassEffectEnabled(enabled: Boolean) {}
    override suspend fun setAppLocale(locale: com.barra.core.model.AppLocaleOption) {}
    override suspend fun setPressureUnit(unit: PressureUnit) {}
    override suspend fun setAltitudeUnit(unit: AltitudeUnit) {}
    override suspend fun setAnalysisWindowHours(hours: Int) {}
    override suspend fun setPollingMode(mode: PollingMode) {}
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

private object PreviewRopeBuildingRepository : RopeBuildingRepository {
    private val _profile = MutableStateFlow(RopeBuildingProfile.Empty)
    private val _names = MutableStateFlow<List<String>>(emptyList())
    override val profile: StateFlow<RopeBuildingProfile> = _profile
    override val libraryNames: StateFlow<List<String>> = _names
    override suspend fun updateProfile(transform: (RopeBuildingProfile) -> RopeBuildingProfile) {
        _profile.value = transform(_profile.value)
    }
    override suspend fun saveCurrentToLibrary() {}
    override suspend fun loadFromLibrary(name: String): Boolean = false
    override suspend fun migrateFromLegacySharedPreferencesIfNeeded() {}
}

@Preview(showBackground = true)
@Composable
private fun RopeScreenPreview() {
    val fg = remember { MutableStateFlow(false) }
    MaterialTheme(colorScheme = lightColorScheme()) {
        RopeScreen(
            barometerRepository = PreviewBarometerRepository,
            ropeSessionController = PreviewRopeSessionController,
            ropeHistoryRepository = PreviewRopeHistoryRepository,
            ropeBuildingRepository = PreviewRopeBuildingRepository,
            settingsRepository = PreviewSettingsRepository,
            foregroundRecordingActiveFlow = fg,
            onStartBackgroundRecording = {},
            onStopBackgroundRecording = {},
        )
    }
}
