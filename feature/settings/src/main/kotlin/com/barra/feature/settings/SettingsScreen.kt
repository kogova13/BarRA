@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.barra.feature.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.AltitudeUnit
import com.barra.core.model.AppLocaleOption
import com.barra.core.model.AppSettings
import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.PollingMode
import com.barra.core.model.PressureUnit
import com.barra.core.model.SettingsRepository
import com.barra.core.model.ThemeMode
import kotlinx.coroutines.launch

private enum class SettingsPage { Main, Filters, Advanced }

@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    modifier: Modifier = Modifier,
) {
    val s by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings.Default)
    val scope = rememberCoroutineScope()
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var pageName by rememberSaveable { mutableStateOf(SettingsPage.Main.name) }
    val page = runCatching { SettingsPage.valueOf(pageName) }.getOrDefault(SettingsPage.Main)

    BackHandler(enabled = page != SettingsPage.Main) {
        pageName = when (page) {
            SettingsPage.Main -> SettingsPage.Main.name
            SettingsPage.Filters -> SettingsPage.Main.name
            SettingsPage.Advanced -> SettingsPage.Filters.name
        }
    }

    when (page) {
        SettingsPage.Main -> Scaffold(modifier = modifier) { padding ->
            MainSettingsContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                s = s,
                scope = scope,
                settingsRepository = settingsRepository,
                dynamicSupported = dynamicSupported,
                onOpenFilters = { pageName = SettingsPage.Filters.name },
            )
        }
        SettingsPage.Filters -> FiltersScaffold(
            modifier = modifier,
            title = stringResource(R.string.filters_title),
            onBack = { pageName = SettingsPage.Main.name },
        ) { padding ->
            FiltersBody(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                s = s,
                scope = scope,
                settingsRepository = settingsRepository,
                onOpenAdvanced = { pageName = SettingsPage.Advanced.name },
            )
        }
        SettingsPage.Advanced -> FiltersScaffold(
            modifier = modifier,
            title = stringResource(R.string.advanced_title),
            onBack = { pageName = SettingsPage.Filters.name },
        ) { padding ->
            AdvancedBody(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                s = s,
                scope = scope,
                settingsRepository = settingsRepository,
            )
        }
    }
}

@Composable
private fun FiltersScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.content_desc_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        content(padding)
    }
}

@Composable
private fun MainSettingsContent(
    s: AppSettings,
    scope: kotlinx.coroutines.CoroutineScope,
    settingsRepository: SettingsRepository,
    dynamicSupported: Boolean,
    onOpenFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = s.themeMode == mode,
                    onClick = { scope.launch { settingsRepository.setThemeMode(mode) } },
                    label = { Text(themeModeLabel(mode)) },
                )
            }
        }

        RowSwitch(
            title = stringResource(R.string.settings_dynamic_colors),
            subtitle = if (dynamicSupported) {
                stringResource(R.string.settings_dynamic_colors_sub)
            } else {
                stringResource(R.string.settings_dynamic_colors_unsupported)
            },
            checked = s.dynamicColorsEnabled && dynamicSupported,
            onCheckedChange = { scope.launch { settingsRepository.setDynamicColorsEnabled(it) } },
            enabled = dynamicSupported,
        )

        RowSwitch(
            title = stringResource(R.string.settings_glass),
            subtitle = stringResource(R.string.settings_glass_sub),
            checked = s.glassEffectEnabled,
            onCheckedChange = { scope.launch { settingsRepository.setGlassEffectEnabled(it) } },
        )

        HorizontalDivider()

        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.settings_language_sub),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppLocaleOption.entries.forEach { loc ->
                FilterChip(
                    selected = s.appLocale == loc,
                    onClick = { scope.launch { settingsRepository.setAppLocale(loc) } },
                    label = { Text(localeLabel(loc)) },
                )
            }
        }

        HorizontalDivider()

        Text(stringResource(R.string.settings_units), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.settings_pressure), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PressureUnit.entries.forEach { u ->
                FilterChip(
                    selected = s.pressureUnit == u,
                    onClick = { scope.launch { settingsRepository.setPressureUnit(u) } },
                    label = { Text(pressureUnitShort(u)) },
                )
            }
        }
        Text(stringResource(R.string.settings_altitude), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AltitudeUnit.entries.forEach { u ->
                FilterChip(
                    selected = s.altitudeUnit == u,
                    onClick = { scope.launch { settingsRepository.setAltitudeUnit(u) } },
                    label = { Text(altitudeUnitShort(u)) },
                )
            }
        }

        HorizontalDivider()

        Text(stringResource(R.string.settings_sensors), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.settings_polling), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PollingMode.entries.forEach { mode ->
                FilterChip(
                    selected = s.pollingMode == mode,
                    onClick = { scope.launch { settingsRepository.setPollingMode(mode) } },
                    label = { Text(pollingLabel(mode)) },
                )
            }
        }

        HorizontalDivider()

        Text(stringResource(R.string.settings_trends_chart), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.settings_trends_chart_sub), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnalysisWindowHours.allowed.forEach { h ->
                FilterChip(
                    selected = s.analysisWindowHours == h,
                    onClick = { scope.launch { settingsRepository.setAnalysisWindowHours(h) } },
                    label = { Text("${h}h") },
                )
            }
        }

        HorizontalDivider()

        SettingsNavRow(
            title = stringResource(R.string.settings_filters_row_title),
            subtitle = stringResource(R.string.settings_filters_row_sub),
            onClick = onOpenFilters,
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FiltersBody(
    s: AppSettings,
    scope: kotlinx.coroutines.CoroutineScope,
    settingsRepository: SettingsRepository,
    onOpenAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            stringResource(R.string.filters_alt_branch_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(stringResource(R.string.filters_median), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(3, 5, 7).forEach { n ->
                FilterChip(
                    selected = s.medianWindowSize == n,
                    onClick = { scope.launch { settingsRepository.setMedianWindowSize(n) } },
                    label = { Text(n.toString()) },
                )
            }
        }

        var iirSlider by remember(s.iirAlpha) { mutableFloatStateOf(s.iirAlpha.toFloat()) }
        Text(
            stringResource(R.string.filters_iir_alt, iirSlider.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = iirSlider,
            onValueChange = { iirSlider = it },
            onValueChangeFinished = {
                scope.launch { settingsRepository.setIirAlpha(iirSlider.toDouble()) }
            },
            valueRange = 0.05f..0.95f,
            modifier = Modifier.fillMaxWidth(),
        )

        var shockSlider by remember(s.shockThresholdMps2) { mutableFloatStateOf(s.shockThresholdMps2.toFloat()) }
        Text(
            stringResource(R.string.filters_shock, shockSlider.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = shockSlider,
            onValueChange = { shockSlider = it },
            onValueChangeFinished = {
                scope.launch { settingsRepository.setShockThresholdMps2(shockSlider.toDouble()) }
            },
            valueRange = 2f..40f,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            stringResource(R.string.filters_baro_branch_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        var baroIirSlider by remember(s.baroSlowIirAlpha) {
            mutableFloatStateOf(s.baroSlowIirAlpha.toFloat())
        }
        Text(
            stringResource(R.string.filters_iir_baro, baroIirSlider.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = baroIirSlider,
            onValueChange = { baroIirSlider = it },
            onValueChangeFinished = {
                scope.launch { settingsRepository.setBaroSlowIirAlpha(baroIirSlider.toDouble()) }
            },
            valueRange = 0.008f..0.25f,
            modifier = Modifier.fillMaxWidth(),
        )

        var baroSlopeSlider by remember(s.baroInputMaxSlopeHpaPerSec) {
            mutableFloatStateOf(s.baroInputMaxSlopeHpaPerSec.toFloat())
        }
        Text(
            stringResource(R.string.filters_baro_max_slope, baroSlopeSlider.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = baroSlopeSlider,
            onValueChange = { baroSlopeSlider = it },
            onValueChangeFinished = {
                scope.launch {
                    settingsRepository.setBaroInputMaxSlopeHpaPerSec(baroSlopeSlider.toDouble())
                }
            },
            valueRange = 0.15f..6f,
            modifier = Modifier.fillMaxWidth(),
        )

        var baroTolSlider by remember(s.baroStationaryAccelToleranceMps2) {
            mutableFloatStateOf(s.baroStationaryAccelToleranceMps2.toFloat())
        }
        Text(
            stringResource(R.string.filters_baro_stationary_tol, baroTolSlider.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = baroTolSlider,
            onValueChange = { baroTolSlider = it },
            onValueChangeFinished = {
                scope.launch {
                    settingsRepository.setBaroStationaryAccelToleranceMps2(baroTolSlider.toDouble())
                }
            },
            valueRange = 0.5f..3.5f,
            modifier = Modifier.fillMaxWidth(),
        )

        RowSwitch(
            title = stringResource(R.string.filters_baro_freeze_moving),
            subtitle = stringResource(R.string.filters_baro_freeze_moving_sub),
            checked = s.baroFreezeWhenMoving,
            onCheckedChange = { scope.launch { settingsRepository.setBaroFreezeWhenMoving(it) } },
        )

        var baroMovFacSlider by remember(s.baroMovingSlopeFactor) {
            mutableFloatStateOf(s.baroMovingSlopeFactor.toFloat())
        }
        Text(
            stringResource(R.string.filters_baro_moving_slope_factor, baroMovFacSlider.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = baroMovFacSlider,
            onValueChange = { baroMovFacSlider = it },
            onValueChangeFinished = {
                scope.launch {
                    settingsRepository.setBaroMovingSlopeFactor(baroMovFacSlider.toDouble())
                }
            },
            valueRange = 0.05f..1f,
            modifier = Modifier.fillMaxWidth(),
        )

        HorizontalDivider()

        SettingsNavRow(
            title = stringResource(R.string.settings_advanced_row_title),
            subtitle = stringResource(R.string.settings_advanced_row_sub),
            onClick = onOpenAdvanced,
        )
    }
}

@Composable
private fun AdvancedBody(
    s: AppSettings,
    scope: kotlinx.coroutines.CoroutineScope,
    settingsRepository: SettingsRepository,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            stringResource(R.string.advanced_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        var baroDisp by remember(s.baroAltitudeDisplaySmoothingAlpha) {
            mutableFloatStateOf(s.baroAltitudeDisplaySmoothingAlpha.toFloat())
        }
        Text(
            stringResource(R.string.advanced_baro_ema, baroDisp.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = baroDisp,
            onValueChange = { baroDisp = it },
            onValueChangeFinished = {
                scope.launch {
                    settingsRepository.setBaroAltitudeDisplaySmoothingAlpha(baroDisp.toDouble())
                }
            },
            valueRange = 0.02f..1f,
            modifier = Modifier.fillMaxWidth(),
        )

        var altDisp by remember(s.altAltitudeDisplaySmoothingAlpha) {
            mutableFloatStateOf(s.altAltitudeDisplaySmoothingAlpha.toFloat())
        }
        Text(
            stringResource(R.string.advanced_alt_ema, altDisp.toDouble()),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = altDisp,
            onValueChange = { altDisp = it },
            onValueChangeFinished = {
                scope.launch {
                    settingsRepository.setAltAltitudeDisplaySmoothingAlpha(altDisp.toDouble())
                }
            },
            valueRange = 0.02f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
    ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
    ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
}

@Composable
private fun localeLabel(loc: AppLocaleOption): String = when (loc) {
    AppLocaleOption.SYSTEM -> stringResource(R.string.locale_system)
    AppLocaleOption.ENGLISH -> stringResource(R.string.locale_en)
    AppLocaleOption.RUSSIAN -> stringResource(R.string.locale_ru)
    AppLocaleOption.FRENCH -> stringResource(R.string.locale_fr)
    AppLocaleOption.SPANISH -> stringResource(R.string.locale_es)
}

@Composable
private fun pollingLabel(mode: PollingMode): String = when (mode) {
    PollingMode.LOW -> stringResource(R.string.polling_low)
    PollingMode.HIGH -> stringResource(R.string.polling_high)
}

@Composable
private fun pressureUnitShort(unit: PressureUnit): String = when (unit) {
    PressureUnit.HPA -> stringResource(R.string.unit_hpa)
    PressureUnit.MMHG -> stringResource(R.string.unit_mmhg)
    PressureUnit.INHG -> stringResource(R.string.unit_inhg)
}

@Composable
private fun altitudeUnitShort(unit: AltitudeUnit): String = when (unit) {
    AltitudeUnit.METERS -> stringResource(R.string.unit_m)
    AltitudeUnit.FEET -> stringResource(R.string.unit_ft)
}

@Composable
private fun RowSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        }
    }
}
