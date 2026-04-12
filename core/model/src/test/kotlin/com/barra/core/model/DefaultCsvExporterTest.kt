package com.barra.core.model

import kotlin.test.Test
import kotlin.test.assertTrue

class DefaultCsvExporterTest {

    private val exporter = DefaultCsvExporter()

    @Test
    fun singleRow_noEscaping() {
        val csv = exporter.toCsv(
            listOf(
                LogRecord(
                    id = 1L,
                    timestampMillis = 1000L,
                    pressureHpa = 1013.25,
                    filteredPressureHpa = 1013.1,
                    altitudeMeters = 0.0,
                    verticalSpeedMps = 0.01,
                    shockFlag = false,
                    sessionId = null,
                ),
            ),
        )
        assertTrue(csv.startsWith("id,timestampMillis,"))
        assertTrue(csv.contains("1013.250000"))
        assertTrue(csv.contains(",false,\r\n") || csv.contains(",false,"))
    }

    @Test
    fun sessionId_withComma_quoted() {
        val csv = exporter.toCsv(
            listOf(
                LogRecord(
                    id = 2L,
                    timestampMillis = 0L,
                    pressureHpa = 1.0,
                    filteredPressureHpa = 1.0,
                    altitudeMeters = 0.0,
                    verticalSpeedMps = 0.0,
                    shockFlag = true,
                    sessionId = "a,b",
                ),
            ),
        )
        assertTrue(csv.contains("\"a,b\""))
    }
}
