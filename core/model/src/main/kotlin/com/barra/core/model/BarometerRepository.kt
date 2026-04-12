package com.barra.core.model

import kotlinx.coroutines.flow.Flow

interface BarometerRepository {
    fun observeLivePressure(): Flow<FilteredPressureSample>
    fun observeLiveAltitude(): Flow<AltitudeSample>

    /**
     * Altitude stream for the Rope UI: when rope tracking is enabled in settings, applies an extra
     * low-pass on altitude (and derived vertical speed) for steadier floor proximity.
     */
    fun observeAltitudeForRopeDisplay(): Flow<AltitudeSample>
    fun observeTrend(windowHours: Int): Flow<TrendSummary>
    fun observeCalibration(): Flow<CalibrationState>

    /**
     * Sets sea-level calibration. If [referencePressureHpa] is null, implementation may use current filtered pressure.
     * Does not bump MSL filter version (legacy quick action).
     */
    suspend fun setSeaLevelCalibration(referencePressureHpa: Double? = null)

    /** Sets object / work-site zero at current filtered pressure. */
    suspend fun setObjectBaseCalibration()

    /** MSL dialog Apply: writes reference and bumps [CalibrationState.SeaLevel.filterVersion]. */
    suspend fun applyMslCalibration(
        referencePressureHpa: Double,
        sourceKind: MslSourceKind,
        sourceDetail: String?,
    )

    /** Open-Meteo preview for MSL dialog (no persistence). */
    suspend fun fetchSuggestedMslOpenMeteo(latitude: Double, longitude: Double): Result<Double>

    /** METAR preview for MSL dialog (no persistence). */
    suspend fun fetchSuggestedMslMetar(icao: String): Result<Double>

    /** Last filtered station pressure for UI / alignment (hPa). */
    fun peekLastFilteredPressureHpa(): Double?

    suspend fun resetAglCalibration()

    /** Start gentle nudge of object-base zero toward DEM-aligned target (max [maxHpaPerHour]). */
    suspend fun startAglDemMetNoAlignment(
        latitude: Double,
        longitude: Double,
        maxHpaPerHour: Double = 0.3,
        gpsQualitySummary: String? = null,
    ): Result<Unit>

    fun cancelAglDemAlignment()
}
