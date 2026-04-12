package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface BarometerDataSource {
    val pressureReadings: Flow<PressureReading>
    val isAvailable: Flow<Boolean>
}
