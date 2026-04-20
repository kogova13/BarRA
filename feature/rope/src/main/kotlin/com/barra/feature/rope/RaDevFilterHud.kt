@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.barra.feature.rope

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.barra.core.model.AppSettings
import com.barra.core.model.RaAltitudeState
import com.barra.core.model.SettingsRepository
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MilLevel {
    Off,
    Ok,
    Warn,
    Alert,
}

@Composable
private fun milColor(level: MilLevel): Color {
    val cs = MaterialTheme.colorScheme
    return when (level) {
        MilLevel.Off -> cs.outline.copy(alpha = 0.45f)
        MilLevel.Ok -> Color(0xFF43A047)
        MilLevel.Warn -> Color(0xFFFFA726)
        MilLevel.Alert -> Color(0xFFE53935)
    }
}

@Composable
private fun RaMilBadge(
    symbol: String,
    level: MilLevel,
    modifier: Modifier = Modifier,
) {
    val bg = milColor(level).copy(alpha = if (level == MilLevel.Off) 0.12f else 0.22f)
    val borderC = milColor(level).copy(alpha = if (level == MilLevel.Off) 0.28f else 0.65f)
    val ink = if (level == MilLevel.Off) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        milColor(level)
    }
    Box(
        modifier = modifier
            .size(width = 30.dp, height = 24.dp)
            .background(bg, RoundedCornerShape(6.dp))
            .border(1.dp, borderC, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.labelLarge,
            color = ink,
            textAlign = TextAlign.Center,
        )
    }
}

private fun badgeLevels(ra: RaAltitudeState?, ropeActive: Boolean): List<Pair<String, MilLevel>> {
    if (!ropeActive || ra == null) {
        return listOf(
            "∇" to MilLevel.Off,
            "B" to MilLevel.Off,
            "⚡" to MilLevel.Off,
            "↻" to MilLevel.Off,
            "‖" to MilLevel.Off,
        )
    }
    val grad = if (ra.isGradientClamped) MilLevel.Warn else MilLevel.Ok
    val burst = if (ra.isSpikeFrozen) MilLevel.Alert else MilLevel.Ok
    val shock = when {
        ra.shockStreak > 25 -> MilLevel.Alert
        ra.shockStreak > 0 -> MilLevel.Warn
        else -> MilLevel.Ok
    }
    val heal = if (ra.isRebasing) MilLevel.Warn else MilLevel.Ok
    val strict = if (ra.isStrictRealtime) MilLevel.Warn else MilLevel.Ok
    return listOf(
        "∇" to grad,
        "B" to burst,
        "⚡" to shock,
        "↻" to heal,
        "‖" to strict,
    )
}

/**
 * Top strip: MIL-style badges, legend, quick filter menu anchor.
 */
@Composable
fun RaDevFilterHudTopStrip(
    ra: RaAltitudeState?,
    ropeActive: Boolean,
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    filterMenuExpanded: Boolean,
    onFilterMenuExpandedChange: (Boolean) -> Unit,
    onLegendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val levels = badgeLevels(ra, ropeActive)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            levels.forEach { (sym, lv) ->
                RaMilBadge(symbol = sym, level = lv)
            }
        }
        IconButton(onClick = onLegendClick, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(R.string.ra_dev_filter_legend_cd),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Box {
            IconButton(
                onClick = { onFilterMenuExpandedChange(true) },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.ra_dev_filter_menu_cd),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            DropdownMenu(
                expanded = filterMenuExpanded,
                onDismissRequest = { onFilterMenuExpandedChange(false) },
                modifier = Modifier.widthIn(min = 260.dp, max = 300.dp),
            ) {
                // Bounded height must come before verticalScroll — DropdownMenu gives unbounded max height.
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        stringResource(R.string.ra_dev_filter_menu_freeze),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(700, 800, 900, 1000, 1200, 1400).forEach { v ->
                            FilterChip(
                                selected = settings.ropeShockFreezeMs == v,
                                onClick = {
                                    scope.launch {
                                        settingsRepository.setRopeShockFreezeMs(v)
                                        onFilterMenuExpandedChange(false)
                                    }
                                },
                                label = { Text(v.toString()) },
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.ra_dev_filter_menu_spike),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(1.2, 1.4, 1.6, 1.8, 2.0, 2.4).forEach { v ->
                            FilterChip(
                                selected = kotlin.math.abs(settings.ropeSpikeVsThresholdMps - v) < 0.0001,
                                onClick = {
                                    scope.launch {
                                        settingsRepository.setRopeSpikeVsThresholdMps(v)
                                        onFilterMenuExpandedChange(false)
                                    }
                                },
                                label = { Text(String.format("%.1f", v)) },
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.ra_dev_filter_menu_zupt_hold),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(200, 300, 350, 400, 500, 600, 650, 700, 800).forEach { v ->
                            FilterChip(
                                selected = settings.raZuptHoldMs == v,
                                onClick = {
                                    scope.launch {
                                        settingsRepository.setRaZuptHoldMs(v)
                                        onFilterMenuExpandedChange(false)
                                    }
                                },
                                label = { Text(v.toString()) },
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.ra_dev_filter_menu_stale_reset),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(0, 3000, 4000, 5000, 10000, 30000).forEach { v ->
                            FilterChip(
                                selected = settings.raShockStaleResetMs == v,
                                onClick = {
                                    scope.launch {
                                        settingsRepository.setRaShockStaleResetMs(v)
                                        onFilterMenuExpandedChange(false)
                                    }
                                },
                                label = {
                                    Text(
                                        when (v) {
                                            0 -> "off"
                                            else -> "${v / 1000}s"
                                        },
                                    )
                                },
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.ra_dev_filter_menu_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun RaDevFilterLegendDialog(
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ra_dev_filter_legend_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ra_dev_filter_legend_grad))
                Text(stringResource(R.string.ra_dev_filter_legend_burst))
                Text(stringResource(R.string.ra_dev_filter_legend_shock))
                Text(stringResource(R.string.ra_dev_filter_legend_heal))
                Text(stringResource(R.string.ra_dev_filter_legend_strict))
                Text(stringResource(R.string.ra_dev_filter_legend_colors))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.ra_dev_filter_ok))
            }
        },
    )
}

/**
 * Last ~60 samples at 1 Hz ≈ 1 minute of output altitude (m).
 */
@Composable
fun RaDevAltitudeSparkline(
    valuesMeters: List<Double>,
    modifier: Modifier = Modifier,
) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.ra_dev_sparkline_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            val w = size.width
            val h = size.height
            if (valuesMeters.size < 2) {
                drawLine(grid, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)
                return@Canvas
            }
            val minV = valuesMeters.minOrNull() ?: 0.0
            val maxV = valuesMeters.maxOrNull() ?: 1.0
            val span = abs(maxV - minV).coerceAtLeast(0.08)
            val pad = 4.dp.toPx()
            fun yOf(v: Double): Float =
                (h - pad - ((v - minV) / span).toFloat() * (h - 2 * pad)).coerceIn(pad, h - pad)
            drawLine(grid, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)
            val n = valuesMeters.lastIndex
            for (i in 0 until n) {
                val x0 = pad + (i / n.toFloat()) * (w - 2 * pad)
                val x1 = pad + ((i + 1) / n.toFloat()) * (w - 2 * pad)
                drawLine(
                    color = line,
                    start = Offset(x0, yOf(valuesMeters[i])),
                    end = Offset(x1, yOf(valuesMeters[i + 1])),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
