package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface ForegroundMonitorController {
    val mode: Flow<MonitoringMode>
    val isRunning: Flow<Boolean>

    suspend fun start(mode: MonitoringMode)
    suspend fun stop()
}
