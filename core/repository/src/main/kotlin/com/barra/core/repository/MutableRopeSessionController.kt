package com.barra.core.repository

import com.barra.core.database.RawDataWriteBuffer
import com.barra.core.model.RopeSessionController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MutableRopeSessionController(
    private val rawDataWriteBuffer: RawDataWriteBuffer,
) : RopeSessionController {

    private val _activeSessionId = MutableStateFlow<String?>(null)
    override val activeSessionId: Flow<String?> = _activeSessionId.asStateFlow()

    override suspend fun startSession(): String {
        val id = UUID.randomUUID().toString()
        _activeSessionId.value = id
        return id
    }

    override suspend fun endSession() {
        rawDataWriteBuffer.flush()
        _activeSessionId.value = null
    }
}
