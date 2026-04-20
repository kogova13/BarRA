package com.barra.core.model

data class DiagnosticLogEntry(
    val id: Long = 0L,
    val timestampMillis: Long,
    val priority: Int,
    val tag: String?,
    val message: String,
    val throwable: String? = null,
)

