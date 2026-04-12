package com.barra.feature.log

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.DefaultCsvExporter
import com.barra.core.model.LogRecord
import com.barra.core.model.LogRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val RecentLimit = 500

@Composable
fun LogScreen(
    logRepository: LogRepository,
    modifier: Modifier = Modifier,
) {
    val csvExporter = remember { DefaultCsvExporter() }
    val context = LocalContext.current
    val records by logRepository.observeRecentRecords(RecentLimit)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var dbSizeBytes by remember { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()

    fun refreshDbSize() {
        scope.launch {
            dbSizeBytes = logRepository.databaseSizeBytes()
        }
    }

    LaunchedEffect(logRepository) {
        refreshDbSize()
    }

    val timeFmt = remember {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
            .withZone(ZoneId.systemDefault())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.log_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.log_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            stringResource(R.string.log_db_size, formatBytes(dbSizeBytes)),
            style = MaterialTheme.typography.bodyLarge,
        )

        Button(
            onClick = {
                val dayAgo = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
                scope.launch {
                    logRepository.deleteOlderThan(dayAgo)
                    refreshDbSize()
                }
            },
        ) {
            Text(stringResource(R.string.log_delete_old))
        }

        Button(
            onClick = {
                scope.launch {
                    val rows = logRepository.getRecentRecordsChronological(RecentLimit)
                    if (rows.isEmpty()) return@launch
                    val csv = csvExporter.toCsv(rows)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_SUBJECT,
                            context.getString(R.string.log_share_subject),
                        )
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    context.startActivity(
                        Intent.createChooser(
                            send,
                            context.getString(R.string.log_share_chooser),
                        ),
                    )
                }
            },
            enabled = records.isNotEmpty(),
        ) {
            Text(stringResource(R.string.log_share_csv, RecentLimit))
        }

        if (records.isEmpty()) {
            Text(
                stringResource(R.string.log_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(records, key = { it.id }) { row ->
                    LogRecordRow(row, timeFmt)
                }
            }
        }
    }
}

@Composable
private fun LogRecordRow(
    row: LogRecord,
    timeFmt: DateTimeFormatter,
) {
    val time = remember(row.timestampMillis, timeFmt) {
        timeFmt.format(Instant.ofEpochMilli(row.timestampMillis))
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(time, style = MaterialTheme.typography.labelMedium)
            Text(
                stringResource(
                    R.string.log_row_pressure,
                    row.filteredPressureHpa,
                    row.pressureHpa,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                stringResource(
                    R.string.log_row_alt,
                    row.altitudeMeters,
                    row.verticalSpeedMps,
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            if (row.shockFlag) {
                Text(
                    stringResource(R.string.log_shock),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    return when {
        bytes < kb -> "$bytes B"
        bytes < kb * kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
        else -> String.format(Locale.US, "%.2f MB", bytes / (kb * kb))
    }
}

private object PreviewLogRepository : LogRepository {
    override fun observeRecentRecords(limit: Int) = flowOf(
        listOf(
            LogRecord(
                id = 1L,
                timestampMillis = System.currentTimeMillis(),
                pressureHpa = 1013.2,
                filteredPressureHpa = 1013.1,
                altitudeMeters = 42.0,
                verticalSpeedMps = 0.01,
                shockFlag = false,
                sessionId = null,
            ),
        ),
    )
    override suspend fun insertBatch(records: List<LogRecord>) {}
    override suspend fun deleteOlderThan(cutoffMillis: Long) {}
    override suspend fun databaseSizeBytes(): Long = 12_345L
    override suspend fun getRecentRecordsChronological(limit: Int): List<LogRecord> = listOf(
        LogRecord(
            id = 1L,
            timestampMillis = System.currentTimeMillis(),
            pressureHpa = 1013.2,
            filteredPressureHpa = 1013.1,
            altitudeMeters = 42.0,
            verticalSpeedMps = 0.01,
            shockFlag = false,
            sessionId = null,
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun LogScreenPreview() {
    MaterialTheme(colorScheme = lightColorScheme()) {
        LogScreen(logRepository = PreviewLogRepository)
    }
}
