package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface CalibrationStore {
    val calibration: Flow<CalibrationState>

    suspend fun setSeaLevel(
        referencePressureHpa: Double,
        calibratedAtMillis: Long = System.currentTimeMillis(),
        sourceKind: MslSourceKind = MslSourceKind.MANUAL,
        sourceDetail: String? = null,
        bumpFilterVersion: Boolean = false,
    )

    suspend fun setObjectBase(
        zeroPressureHpa: Double,
        calibratedAtMillis: Long = System.currentTimeMillis(),
        methodKind: AglMethodKind = AglMethodKind.MANUAL_HERE,
        gpsQualitySummary: String? = null,
        demQualitySummary: String? = null,
    )

    suspend fun clear()
}
