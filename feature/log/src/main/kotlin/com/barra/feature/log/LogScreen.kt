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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barra.core.model.DiagnosticLogEntry
import com.barra.core.model.DiagnosticLogRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val RecentLimit = 500

@Composable
fun LogScreen(
    diagnosticLogRepository: DiagnosticLogRepository,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val records by diagnosticLogRepository.observeRecent(RecentLimit)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val scope = rememberCoroutineScope()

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

        Button(
            onClick = {
                val dayAgo = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
                scope.launch {
                    diagnosticLogRepository.deleteOlderThan(dayAgo)
                }
            },
        ) {
            Text(stringResource(R.string.log_delete_old))
        }

        Button(
            onClick = {
                scope.launch {
                    val rows = diagnosticLogRepository.getRecentChronological(RecentLimit)
                    if (rows.isEmpty()) return@launch
                    val csv = buildString {
                        appendLine("timestampMillis,priority,tag,message,throwable")
                        rows.forEach { row ->
                            val msg = row.message.replace("\"", "\"\"")
                            val throwable = row.throwable?.replace("\"", "\"\"") ?: ""
                            appendLine("${row.timestampMillis},${row.priority},${row.tag ?: ""},\"$msg\",\"$throwable\"")
                        }
                    }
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
    row: DiagnosticLogEntry,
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
                    R.string.log_row_priority_tag,
                    row.priority,
                    row.tag ?: "-",
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                row.message,
                style = MaterialTheme.typography.bodySmall,
            )
            val throwableText = row.throwable
            if (throwableText != null) {
                Text(
                    throwableText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

private object PreviewLogRepository : DiagnosticLogRepository {
    override fun observeRecent(limit: Int) = flowOf(
        listOf(
            DiagnosticLogEntry(
                id = 1L,
                timestampMillis = System.currentTimeMillis(),
                priority = 3,
                tag = "SystemState",
                message = "mode=ROPE_ACTIVE clamp=false strict=true",
            ),
        ),
    )
    override suspend fun insert(entry: DiagnosticLogEntry) {}
    override suspend fun deleteOlderThan(cutoffMillis: Long) {}
    override suspend fun getRecentChronological(limit: Int): List<DiagnosticLogEntry> = listOf(
        DiagnosticLogEntry(
            id = 1L,
            timestampMillis = System.currentTimeMillis(),
            priority = 3,
            tag = "SystemState",
            message = "mode=ROPE_ACTIVE clamp=false strict=true",
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun LogScreenPreview() {
    MaterialTheme(colorScheme = lightColorScheme()) {
        LogScreen(diagnosticLogRepository = PreviewLogRepository)
    }
}
