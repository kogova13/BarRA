package com.barra.core.model

interface CsvExporter {
    fun toCsv(rows: List<LogRecord>): String
}
