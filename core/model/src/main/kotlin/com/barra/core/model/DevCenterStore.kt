package com.barra.core.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object DevCenterStore {
    private const val MAX_LOG_LINES = 500

    private val _logEnabled = MutableStateFlow(true)
    val logEnabled: StateFlow<Boolean> = _logEnabled.asStateFlow()

    private val _logLines = MutableStateFlow<List<String>>(emptyList())
    val logLines: StateFlow<List<String>> = _logLines.asStateFlow()

    private val _sections = MutableStateFlow<Map<String, String>>(emptyMap())
    val sections: StateFlow<Map<String, String>> = _sections.asStateFlow()

    fun setLogEnabled(enabled: Boolean) {
        _logEnabled.value = enabled
    }

    fun appendLog(line: String) {
        if (!_logEnabled.value) return
        _logLines.update { (it + line).takeLast(MAX_LOG_LINES) }
    }

    fun clearLogs() {
        _logLines.value = emptyList()
    }

    fun updateSection(name: String, content: String) {
        _sections.update { it + (name to content) }
    }
}
