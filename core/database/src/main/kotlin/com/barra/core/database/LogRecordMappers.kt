package com.barra.core.database

import com.barra.core.model.LogRecord

internal fun RawDataEntity.toLogRecord(): LogRecord = LogRecord(
    id = id,
    timestampMillis = timestampMillis,
    pressureHpa = pressureHpa,
    filteredPressureHpa = filteredPressureHpa,
    altitudeMeters = altitudeMeters,
    verticalSpeedMps = verticalSpeedMps,
    shockFlag = shockFlag,
    sessionId = sessionId,
)

internal fun LogRecord.toRawDataEntityForInsert(): RawDataEntity = RawDataEntity(
    id = 0L,
    timestampMillis = timestampMillis,
    pressureHpa = pressureHpa,
    filteredPressureHpa = filteredPressureHpa,
    altitudeMeters = altitudeMeters,
    verticalSpeedMps = verticalSpeedMps,
    shockFlag = shockFlag,
    sessionId = sessionId,
)
