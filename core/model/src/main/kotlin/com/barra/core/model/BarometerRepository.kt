package com.barra.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface BarometerRepository {
    fun observeLivePressure(): Flow<FilteredPressureSample>
    fun observeLiveAltitude(): Flow<AltitudeSample>

    /**
     * Altitude stream for Rope/RA UI. In ROPE_ACTIVE it applies RA-specific pipeline stages
     * (anti-spike freeze gate, Kalman filter, stationary clamp); otherwise matches [observeLiveAltitude].
     * Raw logging still uses the live pipeline.
     */
    fun observeAltitudeForRopeDisplay(): Flow<AltitudeSample>
    fun observeRaAltitudeState(): Flow<RaAltitudeState> = observeAltitudeForRopeDisplay().map { sample ->
        RaAltitudeState(
            timestampMillis = sample.timestampMillis,
            rawAltitudeMeters = sample.altitudeMeters,
            clampedInputAltitudeMeters = sample.altitudeMeters,
            kalmanAltitudeMeters = sample.altitudeMeters,
            outputAltitudeMeters = sample.altitudeMeters,
            outputVerticalSpeedMps = sample.verticalSpeedMps,
            isGradientClamped = false,
            isSpikeFrozen = false,
            isWatchdogUnfreeze = false,
            isStrictRealtime = false,
            shockSpikeDetected = false,
            shockStreak = 0,
            freezeUntilMillis = 0L,
            isRebasing = false,
        )
    }
    fun observeProcessingProfile(): Flow<ProcessingProfile>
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

    /**
     * Notifies the RA pipeline that a fresh P2 building-calibration has just been applied.
     *
     * After the user confirms "I am at this floor/ground/roof", the internal Kalman state
     * can still carry drift (built up under burst/tap periods) and a residual velocity
     * from the motion that preceded the calibration. Leaving those intact makes the RA
     * readout wander away from the freshly declared `Z_calib` over the next seconds, and
     * also re-fires the stationary-drift advisor for a drift we just fixed.
     *
     * This method atomically:
     *  - re-anchors the Kalman height to [newHcalibMeters] (user said "I'm here"),
     *  - zeroes Kalman velocity and reinflates covariance so the next measurements
     *    can still correct the estimate,
     *  - clears burst / healer / shock / clamp-hit state,
     *  - restarts the adaptive noise (R) estimator.
     */
    fun notifyRaCalibrationApplied(newHcalibMeters: Double)

    /** Start gentle nudge of object-base zero toward DEM-aligned target (max [maxHpaPerHour]). */
    suspend fun startAglDemMetNoAlignment(
        latitude: Double,
        longitude: Double,
        maxHpaPerHour: Double = 0.3,
        gpsQualitySummary: String? = null,
    ): Result<Unit>

    fun cancelAglDemAlignment()
}
