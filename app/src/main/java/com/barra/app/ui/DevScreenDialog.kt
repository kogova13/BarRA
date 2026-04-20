package com.barra.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.app.maintenance.MaintenanceScheduler
import com.barra.core.model.AppSettings
import com.barra.core.model.DevCenterStore
import com.barra.core.model.SettingsRepository
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun DevScreenDialog(
    onClose: () -> Unit,
    settingsRepository: SettingsRepository? = null,
) {
    val context = LocalContext.current
    val sections by DevCenterStore.sections.collectAsStateWithLifecycle(initialValue = emptyMap())
    val logs by DevCenterStore.logLines.collectAsStateWithLifecycle(initialValue = emptyList())
    val logEnabled by DevCenterStore.logEnabled.collectAsStateWithLifecycle(initialValue = true)
    val settings by (settingsRepository?.settings
        ?: kotlinx.coroutines.flow.flowOf(AppSettings.Default))
        .collectAsStateWithLifecycle(initialValue = AppSettings.Default)
    val scope = rememberCoroutineScope()
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    var includeLogs by remember { mutableStateOf(true) }

    sections.keys.forEach { key ->
        if (!selected.containsKey(key)) selected[key] = true
    }
    val sortedKeys = sections.keys.sorted()
    val selectedKeys = sortedKeys.filter { selected[it] == true }
    val importantSections = setOf(
        "Power pipeline",
        "RA runtime",
        "RA target",
        "Settings filters",
        "Home chart adaptation",
    )

    fun selectedDump(): List<String> {
        val lines = mutableListOf<String>()
        lines += "=== BarRa Dev Center Dump ==="
        lines += "ts=${System.currentTimeMillis()}"
        if (includeLogs) {
            lines += "--- logs (${logs.size}) ---"
            lines += logs
        }
        sections.forEach { (k, v) ->
            if (selected[k] == true) {
                lines += "--- $k ---"
                lines += v
            }
        }
        return lines
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("BarRa · Dev Center") },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Что регистрируется сейчас", style = MaterialTheme.typography.titleSmall)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Логов: ${logs.size}", style = MaterialTheme.typography.bodyMedium)
                        Text("Секций: ${sections.size}", style = MaterialTheme.typography.bodyMedium)
                        if (sections.isEmpty()) {
                            Text("Секции пока не опубликованы", style = MaterialTheme.typography.bodySmall)
                        } else {
                            sections.keys.sorted().forEach { key ->
                                val preview = sections[key]
                                    ?.lineSequence()
                                    ?.firstOrNull()
                                    ?.take(70)
                                    ?.ifBlank { "без данных" }
                                    ?: "без данных"
                                Text("• $key: $preview", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Запись логов", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = logEnabled, onCheckedChange = { DevCenterStore.setLogEnabled(it) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Включать логи в дамп", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = includeLogs, onCheckedChange = { includeLogs = it })
                }
                if (settingsRepository != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "RA: диагностика фильтра",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "Бейджи, мини-график и быстрое меню на экране RA",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.raDevRaFilterHudEnabled,
                            onCheckedChange = { v ->
                                scope.launch { settingsRepository.setRaDevRaFilterHudEnabled(v) }
                            },
                        )
                    }
                }

                if (settingsRepository != null) {
                    Text("Live-чарт (Home · ALT / RA)", style = MaterialTheme.typography.titleSmall)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Live-буфер вместо БД",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        "Когда выключено — график в ALT/RA берётся из aggregated_data",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.liveChartEnabled,
                                    onCheckedChange = { v ->
                                        scope.launch { settingsRepository.setLiveChartEnabled(v) }
                                    },
                                )
                            }

                            Text(
                                "Окно RA: ${settings.liveChartWindowRaSec} с",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(30, 60, 120, 300).forEach { s ->
                                    FilterChip(
                                        selected = settings.liveChartWindowRaSec == s,
                                        onClick = {
                                            scope.launch { settingsRepository.setLiveChartWindowRaSec(s) }
                                        },
                                        label = { Text(if (s < 60) "${s}s" else "${s / 60}m") },
                                    )
                                }
                            }

                            Text(
                                "Окно ALT: ${settings.liveChartWindowAltSec} с",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(60, 300, 600, 1_800).forEach { s ->
                                    FilterChip(
                                        selected = settings.liveChartWindowAltSec == s,
                                        onClick = {
                                            scope.launch { settingsRepository.setLiveChartWindowAltSec(s) }
                                        },
                                        label = { Text(if (s < 60) "${s}s" else "${s / 60}m") },
                                    )
                                }
                            }

                            Text(
                                "Децимация raw_data в RA: 1 из ${settings.raRawDataWriteDecimation}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                "Пишет каждую N-ю запись в БД. Фильтры, экран RA и live-чарт " +
                                    "получают все сэмплы без изменений.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(1, 2, 5, 10).forEach { n ->
                                    FilterChip(
                                        selected = settings.raRawDataWriteDecimation == n,
                                        onClick = {
                                            scope.launch { settingsRepository.setRaRawDataWriteDecimation(n) }
                                        },
                                        label = { Text(if (n == 1) "все" else "1/$n") },
                                    )
                                }
                            }
                        }
                    }

                    Text("Статус обслуживания", style = MaterialTheme.typography.titleSmall)
                    MaintenanceStateCard(
                        context = context,
                        lastRunMillis = settings.lastMaintenanceRunMillis,
                        lastVacuumMillis = settings.lastVacuumMillis,
                    )

                    Text("Обслуживание БД (retention)", style = MaterialTheme.typography.titleSmall)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Периодический воркер обслуживания",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        "Раз в сутки (deferred, device idle) подчищает raw_data / " +
                                            "aggregated_data / diagnostic_log и при необходимости делает VACUUM.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.maintenanceEnabled,
                                    onCheckedChange = { v ->
                                        scope.launch { settingsRepository.setMaintenanceEnabled(v) }
                                    },
                                )
                            }

                            Text(
                                "raw_data: ${settings.rawRetentionDays} дн.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(7, 14, 30, 60).forEach { d ->
                                    FilterChip(
                                        selected = settings.rawRetentionDays == d,
                                        onClick = {
                                            scope.launch { settingsRepository.setRawRetentionDays(d) }
                                        },
                                        label = { Text("$d д") },
                                    )
                                }
                            }

                            Text(
                                "aggregated_data: ${settings.aggregatedRetentionDays} дн.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(30, 90, 180, 365).forEach { d ->
                                    FilterChip(
                                        selected = settings.aggregatedRetentionDays == d,
                                        onClick = {
                                            scope.launch { settingsRepository.setAggregatedRetentionDays(d) }
                                        },
                                        label = { Text("$d д") },
                                    )
                                }
                            }

                            Text(
                                "diagnostic_log: ${settings.diagLogRetentionDays} дн.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(1, 3, 7, 14).forEach { d ->
                                    FilterChip(
                                        selected = settings.diagLogRetentionDays == d,
                                        onClick = {
                                            scope.launch { settingsRepository.setDiagLogRetentionDays(d) }
                                        },
                                        label = { Text("$d д") },
                                    )
                                }
                            }

                            Text(
                                if (settings.vacuumEveryDays == 0) "VACUUM: выключен"
                                else "VACUUM: не чаще ${settings.vacuumEveryDays} дн.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(0, 3, 7, 14).forEach { d ->
                                    FilterChip(
                                        selected = settings.vacuumEveryDays == d,
                                        onClick = {
                                            scope.launch { settingsRepository.setVacuumEveryDays(d) }
                                        },
                                        label = { Text(if (d == 0) "off" else "$d д") },
                                    )
                                }
                            }

                            FilledTonalButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { MaintenanceScheduler.runNow(context) },
                            ) { Text("Запустить обслуживание сейчас") }
                        }
                    }
                }

                Text("Разделы дампа (${selectedKeys.size}/${sortedKeys.size})", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            sortedKeys.forEach { key -> selected[key] = true }
                        },
                    ) { Text("Выбрать все") }
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            sortedKeys.forEach { key ->
                                selected[key] = key in importantSections
                            }
                        },
                    ) { Text("Только важное") }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sortedKeys.forEach { key ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(key, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            FilterChip(
                                selected = selected[key] == true,
                                onClick = { selected[key] = selected[key] != true },
                                label = { Text(if (selected[key] == true) "ВКЛ" else "ВЫКЛ") },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = { DevCenterStore.clearLogs() },
                    ) { Text("Очистить лог") }
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = { copyDump(context, selectedDump()) },
                    ) { Text("Копировать") }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = { saveDump(context, selectedDump(), "barra_dev_dump") },
                    ) { Text("Сохранить файл") }
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = { shareDump(context, selectedDump()) },
                    ) { Text("Поделиться") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("Закрыть") }
        },
    )
}

private fun saveDump(context: Context, lines: List<String>, filePrefix: String): android.net.Uri? {
    val resolver = context.contentResolver
    val name = "${filePrefix}_${System.currentTimeMillis()}.txt"
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, name)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BarRa")
        }
    }
    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    return runCatching {
        resolver.openOutputStream(uri)?.use { it.write(lines.joinToString("\n").toByteArray()) }
        uri
    }.getOrNull()
}

private fun shareDump(context: Context, lines: List<String>) {
    val uri = saveDump(context, lines, "barra_dev_share")
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "BarRa dev dump")
        putExtra(Intent.EXTRA_TEXT, "BarRa development diagnostics")
        if (uri != null) {
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
        }
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться dev-данными"))
}

private fun copyDump(context: Context, lines: List<String>) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("BarRa Dev Dump", lines.joinToString("\n")))
}

@Composable
private fun MaintenanceStateCard(
    context: Context,
    lastRunMillis: Long,
    lastVacuumMillis: Long,
) {
    val periodic by MaintenanceScheduler.observePeriodicInfo(context)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val oneshot by MaintenanceScheduler.observeOneShotInfo(context)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val now = System.currentTimeMillis()

    val active = (oneshot + periodic)
        .firstOrNull { it.state == androidx.work.WorkInfo.State.RUNNING }
        ?: periodic.firstOrNull()
    val stateText = active?.state?.name ?: "NOT_ENQUEUED"
    val nextMs = active?.nextScheduleTimeMillis ?: Long.MAX_VALUE
    val nextLabel = if (active != null &&
        active.state == androidx.work.WorkInfo.State.ENQUEUED &&
        nextMs in (now + 1)..(now + 30L * 24 * 3_600_000L)
    ) {
        "через ${formatDurationShort(nextMs - now)}"
    } else when (active?.state) {
        androidx.work.WorkInfo.State.RUNNING -> "идёт сейчас"
        androidx.work.WorkInfo.State.FAILED -> "последний запуск упал"
        androidx.work.WorkInfo.State.CANCELLED -> "отменён"
        androidx.work.WorkInfo.State.BLOCKED -> "ожидает зависимости"
        androidx.work.WorkInfo.State.SUCCEEDED -> "следующий цикл назначит планировщик"
        null -> "ещё не назначен"
        else -> "—"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Состояние: $stateText", style = MaterialTheme.typography.bodySmall)
            Text("Следующий запуск: $nextLabel", style = MaterialTheme.typography.bodySmall)
            Text(
                "Последний успешный: " + if (lastRunMillis > 0L)
                    "${formatDurationShort(now - lastRunMillis)} назад"
                else "—",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Последний VACUUM: " + if (lastVacuumMillis > 0L)
                    "${formatDurationShort(now - lastVacuumMillis)} назад"
                else "ещё не выполнялся",
                style = MaterialTheme.typography.bodySmall,
            )
            if (active != null && active.runAttemptCount > 0 &&
                active.state != androidx.work.WorkInfo.State.SUCCEEDED
            ) {
                Text(
                    "Попыток: ${active.runAttemptCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatDurationShort(ms: Long): String {
    val absMs = if (ms < 0) 0L else ms
    val sec = absMs / 1_000L
    val min = sec / 60L
    val hr = min / 60L
    val day = hr / 24L
    return when {
        day >= 2 -> "${day} дн"
        hr >= 2 -> "${hr} ч"
        min >= 2 -> "${min} мин"
        else -> "${sec} с"
    }
}
