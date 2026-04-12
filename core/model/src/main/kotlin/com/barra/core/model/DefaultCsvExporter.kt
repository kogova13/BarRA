package com.barra.core.model

import java.util.Locale

/**
 * RFC 4180–style CSV: comma-separated, quoted fields when needed, CRLF line endings for broad tool compatibility.
 */
class DefaultCsvExporter : CsvExporter {

    override fun toCsv(rows: List<LogRecord>): String = buildString {
        append(HEADER)
        append("\r\n")
        rows.forEach { r ->
            append(r.id)
            append(',')
            append(r.timestampMillis)
            append(',')
            append(formatDouble(r.pressureHpa))
            append(',')
            append(formatDouble(r.filteredPressureHpa))
            append(',')
            append(formatDouble(r.altitudeMeters))
            append(',')
            append(formatDouble(r.verticalSpeedMps))
            append(',')
            append(if (r.shockFlag) "true" else "false")
            append(',')
            append(escapeCell(r.sessionId.orEmpty()))
            append("\r\n")
        }
    }

    private companion object {
        const val HEADER =
            "id,timestampMillis,pressureHpa,filteredPressureHpa,altitudeMeters,verticalSpeedMps,shockFlag,sessionId"

        fun formatDouble(v: Double): String = String.format(Locale.US, "%.6f", v)

        fun escapeCell(raw: String): String {
            val needsQuote = raw.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
            if (!needsQuote) return raw
            return "\"" + raw.replace("\"", "\"\"") + "\""
        }
    }
}
