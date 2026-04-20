package com.barra.core.database

import com.barra.core.model.DiagnosticLogEntry

internal fun DiagnosticLogEntity.toModel(): DiagnosticLogEntry = DiagnosticLogEntry(
    id = id,
    timestampMillis = timestampMillis,
    priority = priority,
    tag = tag,
    message = message,
    throwable = throwable,
)

internal fun DiagnosticLogEntry.toEntity(): DiagnosticLogEntity = DiagnosticLogEntity(
    id = id,
    timestampMillis = timestampMillis,
    priority = priority,
    tag = tag,
    message = message,
    throwable = throwable,
)

