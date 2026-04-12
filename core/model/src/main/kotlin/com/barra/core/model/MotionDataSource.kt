package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface MotionDataSource {
    val motionSamples: Flow<MotionSample>
    val isAvailable: Flow<Boolean>
}
