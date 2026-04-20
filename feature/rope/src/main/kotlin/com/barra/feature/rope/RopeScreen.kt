package com.barra.feature.rope

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.AltitudeSample
import com.barra.core.model.AppSettings
import com.barra.core.model.BarometerRepository
import com.barra.core.model.CalibrationState
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.MslSourceKind
import com.barra.core.model.PowerMode
import com.barra.core.model.PressureUnit
import com.barra.core.model.isLowLatencyMode
import com.barra.core.model.RopeBuildingCatalogRepository
import com.barra.core.model.RopeBuildingProfile
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.RopeBuildingSummary
import com.barra.core.model.RopeHistoryRepository
import com.barra.core.model.RopeSessionController
import com.barra.core.model.RopeSessionSummary
import com.barra.core.model.RopeWorkSessionListItem
import com.barra.core.model.RopeWorkSessionRepository
import com.barra.core.model.ProcessingProfile
import com.barra.core.model.SettingsRepository
import com.barra.core.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.collections.ArrayDeque
import kotlin.math.abs

private enum class RopeHubSection {
    Hub,
    NewBuildingWizard,
    BuildingEditor,
    OpenBuilding,
    Descent,
    Journal,
    Diagnostics,
}

@Composable
fun RopeScreen(
    barometerRepository: BarometerRepository,
    ropeSessionController: RopeSessionController,
    ropeHistoryRepository: RopeHistoryRepository,
    ropeBuildingRepository: RopeBuildingRepository,
    ropeBuildingCatalogRepository: RopeBuildingCatalogRepository,
    ropeWorkSessionRepository: RopeWorkSessionRepository,
    settingsRepository: SettingsRepository,
    foregroundRecordingActiveFlow: StateFlow<Boolean>,
    onStartBackgroundRecording: () -> Unit,
    onStopBackgroundRecording: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity

    var altitude by remember { mutableStateOf<AltitudeSample?>(null) }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeAltitudeForRopeDisplay().collect { altitude = it }
    }
    var liveAltitude by remember { mutableStateOf<AltitudeSample?>(null) }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeLiveAltitude().collect { liveAltitude = it }
    }
    var pressure by remember { mutableStateOf<FilteredPressureSample?>(null) }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeLivePressure().collect { pressure = it }
    }
    var processingProfile by remember { mutableStateOf<ProcessingProfile?>(null) }
    LaunchedEffect(barometerRepository) {
        barometerRepository.observeProcessingProfile().collect { processingProfile = it }
    }

    val activeSessionId by ropeSessionController.activeSessionId
        .collectAsStateWithLifecycle(initialValue = null)
    val sessions by ropeHistoryRepository.observePastSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val workSessions by ropeWorkSessionRepository.observeRecentSessions(80)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val profile by ropeBuildingRepository.profile.collectAsStateWithLifecycle(initialValue = RopeBuildingProfile.Empty)
    val buildingSummaries by ropeBuildingCatalogRepository.observeSummaries()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)
    val backgroundRecordingActive by foregroundRecordingActiveFlow.collectAsStateWithLifecycle()

    var sectionName by rememberSaveable { mutableStateOf(RopeHubSection.Hub.name) }
    var section by remember(sectionName) {
        mutableStateOf(runCatching { RopeHubSection.valueOf(sectionName) }.getOrDefault(RopeHubSection.Hub))
    }
    var fieldDiagnosticsExpanded by rememberSaveable { mutableStateOf(false) }
    var showExitBuildingConfirm by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = section != RopeHubSection.Hub || showExitBuildingConfirm) {
        if (showExitBuildingConfirm) {
            showExitBuildingConfirm = false
            return@BackHandler
        }
        val ropePowerActive = settings.powerMode == PowerMode.ROPE_ACTIVE
        val riskyExit = section == RopeHubSection.BuildingEditor &&
            (activeSessionId != null || backgroundRecordingActive || ropePowerActive)
        if (riskyExit) {
            showExitBuildingConfirm = true
        } else {
            section = RopeHubSection.Hub
            sectionName = RopeHubSection.Hub.name
        }
    }
    var newBuildingWizardNonce by rememberSaveable { mutableIntStateOf(0) }
    var selectedCatalogBuildingId by rememberSaveable { mutableStateOf<String?>(null) }
    var sortBuildingsAlpha by rememberSaveable { mutableStateOf(true) }
    var buildingSearchQuery by rememberSaveable { mutableStateOf("") }
    var loadHint by remember { mutableStateOf<String?>(null) }
    var journalTabDomain by rememberSaveable { mutableStateOf(true) }
    var journalPeriodHours by rememberSaveable { mutableIntStateOf(168) }
    var journalBuildingFilterLinked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(profile.catalogBuildingId) {
        if (selectedCatalogBuildingId == null && profile.catalogBuildingId != null) {
            selectedCatalogBuildingId = profile.catalogBuildingId
        }
    }

    LaunchedEffect(loadHint) {
        if (loadHint != null) {
            kotlinx.coroutines.delay(2500)
            loadHint = null
        }
    }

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
    val clipboard = LocalClipboardManager.current
    val timeFmt = rememberTimeFormatter()
    LaunchedEffect(section) {
        if (sectionName != section.name) sectionName = section.name
    }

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

    @Composable
    fun HubNavButton(text: String, onClick: () -> Unit) {
        Button(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(text)
        }
    }

    @Composable
    fun SectionTopBar(title: String, onBack: () -> Unit) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.rope_back))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.width(64.dp))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (section) {
            RopeHubSection.Hub -> {
                Text(stringResource(R.string.rope_hub_subtitle), style = MaterialTheme.typography.bodyMedium)
                val linkedName = selectedCatalogBuildingId
                    ?.let { id -> buildingSummaries.find { it.id == id }?.name }
                    ?: profile.name.takeIf { it.isNotBlank() }
                if (activeSessionId != null || linkedName != null) {
                    val resumeLabel = when {
                        activeSessionId != null && linkedName != null ->
                            stringResource(R.string.rope_hub_resume_with_building, linkedName)
                        activeSessionId != null ->
                            stringResource(R.string.rope_hub_resume)
                        else ->
                            stringResource(R.string.rope_hub_resume_building_with_name, linkedName ?: "—")
                    }
                    HubNavButton(resumeLabel) {
                        if (selectedCatalogBuildingId == null) {
                            selectedCatalogBuildingId = profile.catalogBuildingId
                        }
                        section = RopeHubSection.BuildingEditor
                    }
                }
                HubNavButton(stringResource(R.string.rope_hub_new_building)) {
                    selectedCatalogBuildingId = null
                    newBuildingWizardNonce++
                    section = RopeHubSection.NewBuildingWizard
                }
                HubNavButton(stringResource(R.string.rope_hub_open_building)) {
                    section = RopeHubSection.OpenBuilding
                }
                HubNavButton(stringResource(R.string.rope_hub_start_descent)) {
                    section = RopeHubSection.Descent
                }
                HubNavButton(stringResource(R.string.rope_hub_journal)) {
                    section = RopeHubSection.Journal
                }
                HubNavButton(stringResource(R.string.rope_hub_diagnostics)) {
                    section = RopeHubSection.Diagnostics
                }
            }

            RopeHubSection.NewBuildingWizard -> {
                SectionTopBar(stringResource(R.string.rope_wizard_title)) { section = RopeHubSection.Hub }
                RopeNewBuildingWizard(
                    resetNonce = newBuildingWizardNonce,
                    altitudeSample = altitude,
                    onCancel = { section = RopeHubSection.Hub },
                    onFinished = { profile ->
                        scope.launch {
                            val appCtx = context.applicationContext
                            val gps = appCtx.tryReadLastKnownGps()
                            val id = ropeBuildingCatalogRepository.upsertBuildingFromProfile(
                                profile,
                                gpsLat = gps?.latitude,
                                gpsLon = gps?.longitude,
                                gpsAccuracyM = gps?.accuracyM,
                                gpsTimestampMillis = gps?.timeMillis,
                            )
                            ropeBuildingRepository.updateProfile { profile.copy(catalogBuildingId = id) }
                            ropeBuildingRepository.saveCurrentToLibrary()
                            selectedCatalogBuildingId = id
                            loadHint = context.getString(R.string.rope_building_loaded)
                            section = RopeHubSection.BuildingEditor
                        }
                    },
                )
            }

            RopeHubSection.BuildingEditor -> {
                SectionTopBar(stringResource(R.string.rope_section_building)) { section = RopeHubSection.Hub }
                loadHint?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.rope_tracking_mode),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (!settings.ropeOperatorUiEnabled) {
                            Text(
                                stringResource(R.string.rope_tracking_mode_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.powerMode == PowerMode.ROPE_ACTIVE,
                        onCheckedChange = { },
                        enabled = false,
                    )
                }
                if (!settings.ropeOperatorUiEnabled && settings.powerMode != PowerMode.ROPE_ACTIVE) {
                    Text(
                        stringResource(R.string.rope_high_polling_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                RopeBuildingAccessContent(
                    altitudeSample = altitude,
                    ropeBuildingRepository = ropeBuildingRepository,
                    ropeBuildingCatalogRepository = ropeBuildingCatalogRepository,
                    trackingEnabled = settings.powerMode == PowerMode.ROPE_ACTIVE,
                    serviceActive = backgroundRecordingActive,
                    onSetTrackingEnabled = { _ -> },
                    onStartPocketMonitoring = { startBackgroundRecordingAfterPermission() },
                    onStopPocketMonitoring = onStopBackgroundRecording,
                    ropeStationaryVsThresholdMps = settings.ropeStationaryVsThresholdMps,
                    ropeStationaryClampM = settings.ropeStationaryClampM,
                    ropeFloorDebounceMs = settings.ropeFloorDebounceMs,
                    ropeAlarmDebounceMs = settings.ropeAlarmDebounceMs,
                    ropePostCalibrateLockMs = settings.ropePostCalibrateLockMs,
                    scope = scope,
                    operatorMode = settings.ropeOperatorUiEnabled,
                )
                if (!settings.ropeOperatorUiEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { fieldDiagnosticsExpanded = !fieldDiagnosticsExpanded }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.rope_field_diagnostics_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Icon(
                            imageVector = if (fieldDiagnosticsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                        )
                    }
                }
                if (fieldDiagnosticsExpanded && !settings.ropeOperatorUiEnabled) {
                    FieldDiagnosticsCard(
                        settings = settings,
                        pressure = pressure,
                        liveAltitude = liveAltitude,
                        ropeAltitude = altitude,
                        processingProfile = processingProfile,
                        activeSessionId = activeSessionId,
                        backgroundRecordingActive = backgroundRecordingActive,
                        onCopy = { text -> clipboard.setText(AnnotatedString(text)) },
                    )
                }
                if (!settings.ropeOperatorUiEnabled) {
                    Text(stringResource(R.string.rope_recording_section), style = MaterialTheme.typography.titleMedium)
                }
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
                        if (!settings.ropeOperatorUiEnabled) {
                            Text(
                                stringResource(R.string.rope_quick_session_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        if (!settings.ropeOperatorUiEnabled) {
                            Text(
                                stringResource(R.string.rope_background_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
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
            }

            RopeHubSection.OpenBuilding -> {
                SectionTopBar(stringResource(R.string.rope_buildings_room_title)) { section = RopeHubSection.Hub }
                OutlinedTextField(
                    value = buildingSearchQuery,
                    onValueChange = { buildingSearchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.rope_buildings_search_hint)) },
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = sortBuildingsAlpha,
                        onClick = { sortBuildingsAlpha = true },
                        label = { Text(stringResource(R.string.rope_sort_alpha)) },
                    )
                    FilterChip(
                        selected = !sortBuildingsAlpha,
                        onClick = { sortBuildingsAlpha = false },
                        label = { Text(stringResource(R.string.rope_sort_recent)) },
                    )
                }
                val sorted = remember(buildingSummaries, sortBuildingsAlpha) {
                    if (sortBuildingsAlpha) {
                        buildingSummaries.sortedBy { it.name.lowercase() }
                    } else {
                        buildingSummaries.sortedByDescending { it.updatedAtMillis }
                    }
                }
                val filtered = remember(sorted, buildingSearchQuery) {
                    val q = buildingSearchQuery.trim()
                    if (q.isEmpty()) sorted else sorted.filter { it.name.contains(q, ignoreCase = true) }
                }
                if (sorted.isEmpty()) {
                    Text(
                        stringResource(R.string.rope_no_room_buildings),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (filtered.isEmpty()) {
                    Text(
                        stringResource(R.string.rope_buildings_search_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filtered.forEach { b ->
                            BuildingSummaryPickCard(
                                summary = b,
                                onClick = {
                                    scope.launch {
                                        val profile = ropeBuildingCatalogRepository.profileFromBuildingId(b.id)
                                        if (profile != null) {
                                            ropeBuildingRepository.updateProfile { profile }
                                            selectedCatalogBuildingId = b.id
                                            loadHint = context.getString(R.string.rope_building_loaded)
                                            section = RopeHubSection.BuildingEditor
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            RopeHubSection.Descent -> {
                SectionTopBar(stringResource(R.string.rope_descent_section_title)) { section = RopeHubSection.Hub }
                if (settings.powerMode != PowerMode.ROPE_ACTIVE) {
                    Text(
                        stringResource(R.string.rope_high_polling_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                selectedCatalogBuildingId?.let { bid ->
                    val name = buildingSummaries.find { it.id == bid }?.name
                    if (name != null) {
                        Text(
                            stringResource(R.string.rope_descent_building_linked, name),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                RopeDescentControls(
                    altitudeSample = altitude,
                    activeSessionId = activeSessionId,
                    ropeSessionController = ropeSessionController,
                    selectedBuildingId = selectedCatalogBuildingId,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            RopeHubSection.Journal -> {
                SectionTopBar(stringResource(R.string.rope_hub_journal)) { section = RopeHubSection.Hub }
                val periodStartMs = remember(journalPeriodHours) {
                    System.currentTimeMillis() - journalPeriodHours * 3_600_000L
                }
                val filteredWorkSessions = remember(
                    workSessions,
                    periodStartMs,
                    journalBuildingFilterLinked,
                    selectedCatalogBuildingId,
                ) {
                    workSessions.filter { ws ->
                        ws.startAtMillis >= periodStartMs &&
                            (!journalBuildingFilterLinked || (selectedCatalogBuildingId != null && ws.buildingId == selectedCatalogBuildingId))
                    }
                }
                val filteredRawSessions = remember(sessions, periodStartMs) {
                    sessions.filter { it.startMillis >= periodStartMs }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = journalTabDomain,
                        onClick = { journalTabDomain = true },
                        label = { Text(stringResource(R.string.rope_journal_domain_tab)) },
                    )
                    FilterChip(
                        selected = !journalTabDomain,
                        onClick = { journalTabDomain = false },
                        label = { Text(stringResource(R.string.rope_journal_raw_tab)) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 24 * 7, 24 * 30).forEach { h ->
                        FilterChip(
                            selected = journalPeriodHours == h,
                            onClick = { journalPeriodHours = h },
                            label = {
                                Text(
                                    when (h) {
                                        24 -> stringResource(R.string.rope_journal_period_24h)
                                        24 * 7 -> stringResource(R.string.rope_journal_period_7d)
                                        else -> stringResource(R.string.rope_journal_period_30d)
                                    },
                                )
                            },
                        )
                    }
                }
                if (selectedCatalogBuildingId != null) {
                    FilterChip(
                        selected = journalBuildingFilterLinked,
                        onClick = { journalBuildingFilterLinked = !journalBuildingFilterLinked },
                        label = { Text(stringResource(R.string.rope_journal_filter_linked_building)) },
                    )
                }
                if (journalTabDomain) {
                    Text(stringResource(R.string.rope_journal_domain_title), style = MaterialTheme.typography.titleSmall)
                    if (filteredWorkSessions.isEmpty()) {
                        Text(
                            stringResource(R.string.rope_journal_domain_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredWorkSessions.forEach { ws ->
                                WorkSessionCard(ws, timeFmt)
                            }
                        }
                    }
                } else {
                    Text(stringResource(R.string.rope_journal_raw_title), style = MaterialTheme.typography.titleSmall)
                    if (filteredRawSessions.isEmpty()) {
                        Text(
                            stringResource(R.string.rope_no_sessions),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredRawSessions.forEach { s ->
                                SessionCard(s, timeFmt)
                            }
                        }
                    }
                }
            }
            RopeHubSection.Diagnostics -> {
                SectionTopBar(stringResource(R.string.rope_hub_diagnostics)) { section = RopeHubSection.Hub }
                Text(
                    stringResource(R.string.rope_diag_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FieldDiagnosticsCard(
                    settings = settings,
                    pressure = pressure,
                    liveAltitude = liveAltitude,
                    ropeAltitude = altitude,
                    processingProfile = processingProfile,
                    activeSessionId = activeSessionId,
                    backgroundRecordingActive = backgroundRecordingActive,
                    onCopy = { text -> clipboard.setText(AnnotatedString(text)) },
                    onShareTxt = { txt ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.rope_diag_export_subject))
                            putExtra(Intent.EXTRA_TEXT, txt)
                        }
                        context.startActivity(
                            Intent.createChooser(send, context.getString(R.string.rope_diag_export_txt)),
                        )
                    },
                    onShareJson = { json ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.rope_diag_export_subject))
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        context.startActivity(
                            Intent.createChooser(send, context.getString(R.string.rope_diag_export_json)),
                        )
                    },
                )
            }
        }
    }
    if (showExitBuildingConfirm) {
        AlertDialog(
            onDismissRequest = { showExitBuildingConfirm = false },
            title = { Text(stringResource(R.string.rope_exit_confirm_title)) },
            text = { Text(stringResource(R.string.rope_exit_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitBuildingConfirm = false
                        section = RopeHubSection.Hub
                        sectionName = RopeHubSection.Hub.name
                    },
                ) {
                    Text(stringResource(R.string.rope_exit_confirm_continue))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            showExitBuildingConfirm = false
                            scope.launch {
                                if (activeSessionId != null) ropeSessionController.endSession()
                                if (backgroundRecordingActive) onStopBackgroundRecording()
                                section = RopeHubSection.Hub
                                sectionName = RopeHubSection.Hub.name
                            }
                        },
                    ) {
                        Text(stringResource(R.string.rope_exit_confirm_stop))
                    }
                    TextButton(onClick = { showExitBuildingConfirm = false }) {
                        Text(stringResource(R.string.rope_exit_confirm_cancel))
                    }
                }
            },
        )
    }
}

@Composable
private fun FieldDiagnosticsCard(
    settings: AppSettings,
    pressure: FilteredPressureSample?,
    liveAltitude: AltitudeSample?,
    ropeAltitude: AltitudeSample?,
    processingProfile: ProcessingProfile?,
    activeSessionId: String?,
    backgroundRecordingActive: Boolean,
    onCopy: (String) -> Unit,
    onShareTxt: ((String) -> Unit)? = null,
    onShareJson: ((String) -> Unit)? = null,
) {
    val ropePowerActive = settings.powerMode == PowerMode.ROPE_ACTIVE
    fun fmt(v: Double?, d: Int = 2): String = if (v == null) "—" else "%.${d}f".format(v)
    val cs = MaterialTheme.colorScheme
    fun levelColor(level: String) = when (level) {
        "OK" -> cs.primary
        "WARN" -> cs.tertiary
        else -> cs.error
    }
    data class Point(val t: Long, val live: Double?, val rope: Double?)
    val history = remember { ArrayDeque<Point>() }
    val historyWindowMs = 60_000L
    val now = System.currentTimeMillis()
    val pressureAge = pressure?.let { ((now - it.timestampMillis).coerceAtLeast(0L) / 1000L).toString() } ?: "—"
    val liveAge = liveAltitude?.let { ((now - it.timestampMillis).coerceAtLeast(0L) / 1000L).toString() } ?: "—"
    val ropeAge = ropeAltitude?.let { ((now - it.timestampMillis).coerceAtLeast(0L) / 1000L).toString() } ?: "—"
    val deltaLiveRope = if (liveAltitude != null && ropeAltitude != null) {
        kotlin.math.abs(liveAltitude.altitudeMeters - ropeAltitude.altitudeMeters)
    } else {
        null
    }
    fun rms(values: List<Double>): Double? {
        if (values.size < 2) return null
        val mean = values.average()
        val sq = values.map { (it - mean) * (it - mean) }.average()
        return kotlin.math.sqrt(sq)
    }
    val liveValues = history.mapNotNull { it.live }
    val ropeValues = history.mapNotNull { it.rope }
    val liveJitterRms = rms(liveValues)
    val ropeJitterRms = rms(ropeValues)
    val liveDrift = if (liveValues.size >= 2) liveValues.last() - liveValues.first() else null
    val ropeDrift = if (ropeValues.size >= 2) ropeValues.last() - ropeValues.first() else null
    val qualityLevel = when {
        pressure == null || liveAltitude == null || ropeAltitude == null -> "WARN"
        pressure.shockContaminated -> "ALERT"
        deltaLiveRope != null && deltaLiveRope > 3.5 -> "ALERT"
        deltaLiveRope != null && deltaLiveRope > 1.2 -> "WARN"
        else -> "OK"
    }
    val sensorLevel = when {
        pressure == null -> "WARN"
        pressure.shockContaminated -> "ALERT"
        else -> "OK"
    }
    val dataFreshLevel = when {
        pressure == null || liveAltitude == null || ropeAltitude == null -> "WARN"
        now - pressure.timestampMillis > 5_000L || now - liveAltitude.timestampMillis > 5_000L -> "ALERT"
        now - pressure.timestampMillis > 2_000L || now - liveAltitude.timestampMillis > 2_000L -> "WARN"
        else -> "OK"
    }
    LaunchedEffect(liveAltitude?.timestampMillis, ropeAltitude?.timestampMillis) {
        val ts = maxOf(
            liveAltitude?.timestampMillis ?: 0L,
            ropeAltitude?.timestampMillis ?: 0L,
        )
        if (ts <= 0L) return@LaunchedEffect
        history.addLast(Point(ts, liveAltitude?.altitudeMeters, ropeAltitude?.altitudeMeters))
        val minTs = ts - historyWindowMs
        while (history.isNotEmpty() && history.first().t < minTs) history.removeFirst()
        while (history.size > 800) history.removeFirst()
    }
    val copyPayload = buildString {
        appendLine("FIELD_DIAGNOSTICS")
        appendLine("profile=${processingProfile?.name ?: "—"}")
        appendLine("runtimePolling=${if (settings.powerMode == PowerMode.ROPE_ACTIVE) "ROPE" else "NON_ROPE"}")
        appendLine("bgService=${if (backgroundRecordingActive) "ON" else "OFF"}")
        appendLine("session=${activeSessionId ?: "none"}")
        appendLine("powerMode=${settings.powerMode.name}")
        appendLine("ropeTracking=${ropePowerActive}")
        appendLine("pressure.filtered=${fmt(pressure?.pressureHpa, 3)}")
        appendLine("pressure.baro=${fmt(pressure?.baroWeatherPressureHpa, 3)}")
        appendLine("motion.jerk=${fmt(pressure?.jerkMps3, 2)}")
        appendLine("pressure.shock=${pressure?.shockContaminated ?: false}")
        appendLine("alt.live=${fmt(liveAltitude?.altitudeMeters, 2)}")
        appendLine("alt.live.vs=${fmt(liveAltitude?.verticalSpeedMps, 3)}")
        appendLine("alt.rope=${fmt(ropeAltitude?.altitudeMeters, 2)}")
        appendLine("alt.rope.vs=${fmt(ropeAltitude?.verticalSpeedMps, 3)}")
        appendLine("delta.live.rope=${fmt(deltaLiveRope, 2)}")
        appendLine("jitter.live.rms=${fmt(liveJitterRms, 3)}")
        appendLine("jitter.rope.rms=${fmt(ropeJitterRms, 3)}")
        appendLine("drift.live.60s=${fmt(liveDrift, 3)}")
        appendLine("drift.rope.60s=${fmt(ropeDrift, 3)}")
        appendLine("quality=$qualityLevel sensor=$sensorLevel fresh=$dataFreshLevel")
        appendLine("median=${settings.medianWindowSize} iir=${fmt(settings.iirAlpha, 3)} shockThr=${fmt(settings.shockThresholdMps2, 1)}")
        appendLine("rope.vsThr=${fmt(settings.ropeStationaryVsThresholdMps, 2)} rope.clamp=${fmt(settings.ropeStationaryClampM, 2)}")
        appendLine("rope.floorDb=${settings.ropeFloorDebounceMs} rope.alarmDb=${settings.ropeAlarmDebounceMs} rope.lock=${settings.ropePostCalibrateLockMs}")
        appendLine("ts=${System.currentTimeMillis()}")
    }
    val jsonPayload = buildString {
        appendLine("{")
        appendLine("  \"ts\": ${System.currentTimeMillis()},")
        appendLine("  \"profile\": \"${processingProfile?.name ?: "NONE"}\",")
        appendLine("  \"runtimePolling\": \"${if (settings.powerMode == PowerMode.ROPE_ACTIVE) "ROPE" else "NON_ROPE"}\",")
        appendLine("  \"backgroundRecording\": ${backgroundRecordingActive},")
        appendLine("  \"sessionId\": \"${activeSessionId ?: ""}\",")
        appendLine("  \"powerMode\": \"${settings.powerMode.name}\",")
        appendLine("  \"ropeTracking\": ${ropePowerActive},")
        appendLine("  \"pressure\": {")
        appendLine("    \"filteredHpa\": ${pressure?.pressureHpa ?: "null"},")
        appendLine("    \"baroHpa\": ${pressure?.baroWeatherPressureHpa ?: "null"},")
        appendLine("    \"jerkMps3\": ${pressure?.jerkMps3 ?: "null"},")
        appendLine("    \"shock\": ${pressure?.shockContaminated ?: false}")
        appendLine("  },")
        appendLine("  \"altitude\": {")
        appendLine("    \"liveM\": ${liveAltitude?.altitudeMeters ?: "null"},")
        appendLine("    \"liveVsMps\": ${liveAltitude?.verticalSpeedMps ?: "null"},")
        appendLine("    \"ropeM\": ${ropeAltitude?.altitudeMeters ?: "null"},")
        appendLine("    \"ropeVsMps\": ${ropeAltitude?.verticalSpeedMps ?: "null"},")
        appendLine("    \"deltaLiveRopeM\": ${deltaLiveRope ?: "null"}")
        appendLine("  },")
        appendLine("  \"metrics\": {")
        appendLine("    \"liveJitterRmsM\": ${liveJitterRms ?: "null"},")
        appendLine("    \"ropeJitterRmsM\": ${ropeJitterRms ?: "null"},")
        appendLine("    \"liveDrift60sM\": ${liveDrift ?: "null"},")
        appendLine("    \"ropeDrift60sM\": ${ropeDrift ?: "null"}")
        appendLine("  },")
        appendLine("  \"levels\": {")
        appendLine("    \"quality\": \"$qualityLevel\",")
        appendLine("    \"sensor\": \"$sensorLevel\",")
        appendLine("    \"freshness\": \"$dataFreshLevel\"")
        appendLine("  },")
        appendLine("  \"settings\": {")
        appendLine("    \"medianWindowSize\": ${settings.medianWindowSize},")
        appendLine("    \"iirAlpha\": ${settings.iirAlpha},")
        appendLine("    \"shockThresholdMps2\": ${settings.shockThresholdMps2},")
        appendLine("    \"ropeVsThresholdMps\": ${settings.ropeStationaryVsThresholdMps},")
        appendLine("    \"ropeClampM\": ${settings.ropeStationaryClampM},")
        appendLine("    \"ropeFloorDebounceMs\": ${settings.ropeFloorDebounceMs},")
        appendLine("    \"ropeAlarmDebounceMs\": ${settings.ropeAlarmDebounceMs},")
        appendLine("    \"ropePostCalibrateLockMs\": ${settings.ropePostCalibrateLockMs}")
        appendLine("  }")
        appendLine("}")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.rope_diag_title),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(R.string.rope_diag_quality_chip, qualityLevel), fontFamily = FontFamily.Monospace) },
                    enabled = false,
                )
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(R.string.rope_diag_sensor_chip, sensorLevel), fontFamily = FontFamily.Monospace) },
                    enabled = false,
                )
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(R.string.rope_diag_data_chip, dataFreshLevel), fontFamily = FontFamily.Monospace) },
                    enabled = false,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("●", color = levelColor(qualityLevel), fontFamily = FontFamily.Monospace)
                Text("●", color = levelColor(sensorLevel), fontFamily = FontFamily.Monospace)
                Text("●", color = levelColor(dataFreshLevel), fontFamily = FontFamily.Monospace)
                Text(
                    stringResource(R.string.rope_diag_delta_live_rope, fmt(deltaLiveRope, 2)),
                    fontFamily = FontFamily.Monospace,
                )
            }
            Text(
                "profile=${processingProfile?.name ?: "—"} | runtimePolling=${if (settings.powerMode == PowerMode.ROPE_ACTIVE) "ROPE" else "NON_ROPE"} | bgService=${if (backgroundRecordingActive) "ON" else "OFF"}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "session=${activeSessionId?.take(10) ?: "none"} | power=${settings.powerMode.name} | ropeTracking=$ropePowerActive",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "pressure.filtered=${fmt(pressure?.pressureHpa, 3)} hPa | pressure.baro=${fmt(pressure?.baroWeatherPressureHpa, 3)} hPa | shock=${pressure?.shockContaminated ?: false} | age=${pressureAge}s",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "motion.jerk=${fmt(pressure?.jerkMps3, 2)} m/s^3",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "alt.live=${fmt(liveAltitude?.altitudeMeters)} m (vs=${fmt(liveAltitude?.verticalSpeedMps, 3)} m/s, age=${liveAge}s)",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "alt.rope=${fmt(ropeAltitude?.altitudeMeters)} m (vs=${fmt(ropeAltitude?.verticalSpeedMps, 3)} m/s, age=${ropeAge}s)",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "metrics jitter.live=${fmt(liveJitterRms, 3)} m | jitter.rope=${fmt(ropeJitterRms, 3)} m | drift.live60s=${fmt(liveDrift, 3)} m | drift.rope60s=${fmt(ropeDrift, 3)} m",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "filters median=${settings.medianWindowSize} iir=${fmt(settings.iirAlpha, 3)} shockThr=${fmt(settings.shockThresholdMps2, 1)}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "ropeTune vsThr=${fmt(settings.ropeStationaryVsThresholdMps, 2)} clamp=${fmt(settings.ropeStationaryClampM, 2)} floorDb=${settings.ropeFloorDebounceMs} alarmDb=${settings.ropeAlarmDebounceMs} lock=${settings.ropePostCalibrateLockMs}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                stringResource(R.string.rope_diag_chart_title),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
            ) {
                if (history.size < 2) return@Canvas
                val pts = history.toList()
                val minT = pts.first().t.toFloat()
                val maxT = pts.last().t.toFloat().coerceAtLeast(minT + 1f)
                val allY = pts.flatMap { listOfNotNull(it.live, it.rope) }
                if (allY.isEmpty()) return@Canvas
                val yMin = allY.minOrNull() ?: return@Canvas
                val yMax = allY.maxOrNull() ?: return@Canvas
                val pad = maxOf(0.6, (yMax - yMin) * 0.15)
                val lo = yMin - pad
                val hi = yMax + pad
                fun x(ts: Long): Float = ((ts - minT) / (maxT - minT) * size.width)
                fun y(v: Double): Float = ((hi - v) / (hi - lo)).toFloat() * size.height
                for (i in 1..5) {
                    val gy = size.height * (i / 6f)
                    drawLine(
                        color = cs.outline.copy(alpha = 0.3f),
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1f,
                    )
                }
                val livePath = Path()
                var startedLive = false
                pts.forEach { p ->
                    val v = p.live ?: return@forEach
                    val px = x(p.t)
                    val py = y(v)
                    if (!startedLive) {
                        livePath.moveTo(px, py)
                        startedLive = true
                    } else {
                        livePath.lineTo(px, py)
                    }
                }
                val ropePath = Path()
                var startedRope = false
                pts.forEach { p ->
                    val v = p.rope ?: return@forEach
                    val px = x(p.t)
                    val py = y(v)
                    if (!startedRope) {
                        ropePath.moveTo(px, py)
                        startedRope = true
                    } else {
                        ropePath.lineTo(px, py)
                    }
                }
                drawPath(
                    path = livePath,
                    color = cs.primary,
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round),
                )
                drawPath(
                    path = ropePath,
                    color = cs.tertiary,
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.rope_diag_live_label), color = cs.primary, fontFamily = FontFamily.Monospace)
                Text(stringResource(R.string.rope_diag_rope_label), color = cs.tertiary, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                Button(onClick = { onCopy(copyPayload) }) {
                    Text(stringResource(R.string.rope_diag_copy))
                }
            }
            if (onShareTxt != null || onShareJson != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    onShareTxt?.let {
                        Button(onClick = { it(copyPayload) }) {
                            Text(stringResource(R.string.rope_diag_export_txt))
                        }
                    }
                    onShareJson?.let {
                        Button(onClick = { it(jsonPayload) }) {
                            Text(stringResource(R.string.rope_diag_export_json))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuildingSummaryPickCard(summary: RopeBuildingSummary, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(summary.name, style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(
                    R.string.rope_building_card_meta,
                    summary.estFloorsCount ?: "—",
                    summary.markerCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WorkSessionCard(session: RopeWorkSessionListItem, timeFmt: DateTimeFormatter) {
    val start = remember(session.startAtMillis, timeFmt) {
        timeFmt.format(Instant.ofEpochMilli(session.startAtMillis))
    }
    val end = session.endAtMillis?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: "…"
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(session.id.take(10) + "…", style = MaterialTheme.typography.labelMedium)
            session.buildingName?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            Text("$start → $end", style = MaterialTheme.typography.bodySmall)
            val rope = session.ropeLengthM
            if (rope != null) {
                Text(
                    stringResource(R.string.rope_journal_rope_m, rope),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            session.durationSec?.let { d ->
                Text(
                    stringResource(R.string.rope_journal_duration_s, d),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun rememberTimeFormatter(): DateTimeFormatter {
    return remember {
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
    override fun observeProcessingProfile() = flowOf(com.barra.core.model.ProcessingProfile.ECO)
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
        CalibrationState.SeaLevel(1013.25, 0L),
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
    override fun notifyRaCalibrationApplied(newHcalibMeters: Double) {}
}

private object PreviewRopeSessionController : RopeSessionController {
    override val activeSessionId = flowOf<String?>(null)
    override suspend fun startSession(): String = "preview-session"
    override suspend fun startDescentSession(params: com.barra.core.model.RopeDescentSessionParams): String = "preview-descent"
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

private object PreviewRopeWorkSessionRepository : RopeWorkSessionRepository {
    override fun observeRecentSessions(limit: Int) = flowOf(
        listOf(
            RopeWorkSessionListItem(
                id = "ws-1",
                buildingId = null,
                buildingName = "Demo",
                startAtMillis = System.currentTimeMillis() - 600_000L,
                endAtMillis = System.currentTimeMillis(),
                durationSec = 600,
                ropeLengthM = 100.0,
                ropeReserveM = 2.0,
                startMarkerType = "GROUND",
                startFloorNumber = null,
                notes = null,
                descentIndexInDay = 1,
            ),
        ),
    )
}

private object PreviewRopeBuildingCatalogRepository : RopeBuildingCatalogRepository {
    override fun observeSummaries() = flowOf(
        listOf(
            RopeBuildingSummary(
                id = "b1",
                name = "Test tower",
                address = "Herzl 25",
                createdAtMillis = 0L,
                updatedAtMillis = System.currentTimeMillis(),
                lastUsedAtMillis = System.currentTimeMillis(),
                useCount = 3,
                hasZeroFloor = true,
                gpsLat = 50.4501,
                gpsLon = 30.5234,
                estHeightM = 50.0,
                estFloorsCount = 12,
                markerCount = 4,
                targetFloorCount = 1,
            ),
        ),
    )
    override suspend fun countBuildings(): Int = 1
    override suspend fun importLegacyProfilesIfEmpty(profiles: List<RopeBuildingProfile>) {}
    override suspend fun profileFromBuildingId(buildingId: String): RopeBuildingProfile? = null
    override suspend fun upsertBuildingFromProfile(
        profile: RopeBuildingProfile,
        gpsLat: Double?,
        gpsLon: Double?,
        gpsAccuracyM: Float?,
        gpsTimestampMillis: Long?,
    ): String = "preview-building"
    override suspend fun deleteBuilding(buildingId: String) {}
    override suspend fun markBuildingUsed(buildingId: String) {}
}

private object PreviewSettingsRepository : SettingsRepository {
    override val settings = flowOf(
        AppSettings.Default,
    )
    override suspend fun setThemeMode(mode: ThemeMode) {}
    override suspend fun setDynamicColorsEnabled(enabled: Boolean) {}
    override suspend fun setGlassEffectEnabled(enabled: Boolean) {}
    override suspend fun setAppLocale(locale: com.barra.core.model.AppLocaleOption) {}
    override suspend fun setPressureUnit(unit: PressureUnit) {}
    override suspend fun setAltitudeUnit(unit: com.barra.core.model.AltitudeUnit) {}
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
    override suspend fun loadAllLibraryProfiles(): List<RopeBuildingProfile> = emptyList()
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
            ropeBuildingCatalogRepository = PreviewRopeBuildingCatalogRepository,
            ropeWorkSessionRepository = PreviewRopeWorkSessionRepository,
            settingsRepository = PreviewSettingsRepository,
            foregroundRecordingActiveFlow = fg,
            onStartBackgroundRecording = {},
            onStopBackgroundRecording = {},
        )
    }
}
