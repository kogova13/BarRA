package com.barra.core.model

import kotlinx.coroutines.flow.Flow

/**
 * Active rope recording: tags high-rate [LogRecord] / raw rows with [activeSessionId] while non-null.
 */
interface RopeSessionController {

    val activeSessionId: Flow<String?>

    /** Starts a new session and returns its id. Replaces any previous active session. */
    suspend fun startSession(): String

    /**
     * Старт спуска с метаданными для журнала Room; тот же [id] пишется в `raw_data.sessionId`.
     */
    suspend fun startDescentSession(params: RopeDescentSessionParams): String

    /** Ends recording (clears active id). Implementations should flush any write buffer. */
    suspend fun endSession()
}
