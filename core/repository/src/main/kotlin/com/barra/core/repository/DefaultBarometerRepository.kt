package com.barra.core.repository

import com.barra.core.database.RawDataEntity
import com.barra.core.database.RawDataWriteBuffer
import com.barra.core.math.altitudeMetersFromCalibration
import com.barra.core.math.computeTrendSummary
import com.barra.core.math.referencePressureForRelativeAltitudeMeters
import com.barra.core.math.relativeAltitudeMetersBarometricDerivativeWrtCurrentPressureHpa
import com.barra.core.model.AppSettings
import com.barra.core.model.AglMethodKind
import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.AltitudeSample
import com.barra.core.model.BaroWeatherInputLimiter
import com.barra.core.model.BarometricRemoteDataSource
import com.barra.core.model.BarometerDataSource
import com.barra.core.model.BarometerRepository
import com.barra.core.model.CalibrationState
import com.barra.core.model.CalibrationStore
import com.barra.core.model.DevCenterStore
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.MotionActivityGate
import com.barra.core.model.MotionDataSource
import com.barra.core.model.MslSourceKind
import com.barra.core.model.PowerMode
import com.barra.core.model.PowerModeController
import com.barra.core.model.ProcessingProfile
import com.barra.core.model.PressureFilter
import com.barra.core.model.RaAltitudeState
import com.barra.core.model.RopeSessionController
import com.barra.core.model.SettingsRepository
import com.barra.core.model.TrendSummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/**
 * Legacy default max |vertical speed| (m/s) for RA gradient clamp.
 * Effective value is [com.barra.core.model.AppSettings.raGradientClampMaxVsMps] (typically 0.8…8.0).
 */
internal const val RaGradientClampMaxVsMps = 1.8

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class DefaultBarometerRepository(
    private val scope: CoroutineScope,
    private val barometerDataSource: BarometerDataSource,
    private val motionDataSource: MotionDataSource,
    private val settingsRepository: SettingsRepository,
    private val powerModeController: PowerModeController,
    pressureFilter: PressureFilter,
    private val calibrationStore: CalibrationStore,
    private val rawDataWriteBuffer: RawDataWriteBuffer,
    private val ropeSessionController: RopeSessionController,
    private val barometricRemote: BarometricRemoteDataSource? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val motionActivityGate: MotionActivityGate? = null,
) : BarometerRepository {
    private companion object {
        private const val ECO_UI_UPDATE_PERIOD_MS = 15_000L
        private const val ALT_UI_UPDATE_PERIOD_MS = 2_000L
        private const val ECO_DB_PERIOD_MIN_MS = 300_000L
        private const val ECO_DB_PERIOD_MAX_MS = 600_000L
        private const val ALT_DB_PERIOD_MIN_MS = 2_000L
        private const val ALT_DB_PERIOD_MAX_MS = 5_000L
        private const val DEV_STATS_UPDATE_PERIOD_MS = 2_000L
        /** Per-tick cap on median altitude jump while shock/burst — taps/squeezes spike pressure. */
        private const val RA_SHOCK_BURST_MAX_DELTA_M = 0.38
        private const val RA_KALMAN_R_MIN = 0.00005

        // --- Pressure-domain anti-tap (A) ---
        // Counts gradient-clamp events within a sliding window and treats a high
        // clamp density as a "pressure burst", independent of the accelerometer.
        // This catches soft taps / case squeezes / gentle shakes that produce big
        // barometer spikes but don't cross the accelerometer shock threshold.
        private const val RA_BURST_WINDOW_MS = 1_200L
        private const val RA_BURST_ENTER_HITS = 12
        private const val RA_BURST_EXIT_HITS = 5
        /**
         * If baro measurement disagrees with Kalman prediction by more than this (meters), the
         * divergence is almost always real vertical motion (lift), not a tap spike — do not apply
         * full shock/burst R inflation or the filter "freezes" mid-lift while IMU stays noisy.
         */
        private const val RA_LARGE_INNOVATION_TRUST_M = 1.25
        /**
         * Between this and [RA_LARGE_INNOVATION_TRUST_M]: elevator / rope often produces **per-tick**
         * innovations in this range while IMU stays in shock — full ×10 on R still freezes the
         * Kalman; use [AppSettings.raShockRModerateMultiplier] instead. Taps rarely exceed ~0.3–0.4 m/tick.
         */
        private const val RA_MODERATE_INNOVATION_RELAX_M = 0.55
        /** Post-Kalman output step multipliers (same innovation thresholds as R taper). */
        private const val RA_POST_KALMAN_SHOCK_STEP_MODERATE = 2.0
        private const val RA_POST_KALMAN_SHOCK_STEP_LARGE = 4.0
        /** Sliding window (ms) for jerk variance → continuous shock R scaling. */
        private const val RA_JERK_VAR_WINDOW_MS = 400L
        /** ZUPT: window (ms) for linear-accel Z variance. */
        private const val RA_ZUPT_LINZ_WINDOW_MS = 500L
        /**
         * Optional extra velocity damping in predict (1/s). 0 = disabled.
         * Full mass–spring–damper rope model would replace the constant-velocity predict — see docs.
         */
        private const val RA_ROPE_PREDICT_EXTRA_DAMPING_PER_S = 0.0
        private const val RA_BURST_TAP_IGNORE_MS = 220L
        // Per-tick velocity damping applied in the Kalman predict step while in
        // burst. This keeps the predicted height from walking away on a stale v
        // when measurement updates are almost fully suppressed by the inflated R.
        private const val RA_BURST_V_DECAY = 0.5
        // A burst that stays active continuously for at least this many ms is
        // considered "stuck" (e.g. sustained tapping / case-squeeze). In that
        // case we fall back to healing against the H_Kalman snapshot taken at
        // burst onset, since we won't have any clean quiet samples to heal to.
        private const val RA_BURST_STUCK_MS = 5_000L
        /**
         * Walking in a pocket (or any sustained micro‑motion) can clamp on almost every tick,
         * so the sliding clamp window never drops below the burst exit threshold — burst would
         * stay on indefinitely. After this duration we clear the window once so the gate can
         * recover; taps still re‑enter burst quickly when needed.
         */
        private const val RA_BURST_FORCE_RECOVER_AFTER_MS = 25_000L
        /** After [RA_BURST_FORCE_RECOVER_AFTER_MS], suppress burst re-entry (pocket walk). */
        private const val RA_BURST_RECOVER_COOLDOWN_MS = 6_000L
        private const val RA_STUCK_BURST_ALPHA_H = 0.05
        private const val RA_STUCK_BURST_MAX_STEP_M = 0.15
        // If the noise-estimator lands on a variance at or above the ceiling,
        // treat it as contaminated bootstrap and discard instead of locking R.
        // This prevents a permanently inflated kalmanR when RA entry coincides
        // with tapping — a scenario we saw in field dumps.
        private const val RA_NOISE_CEILING_REJECT_VAR = 0.045
        /** Min ARMA innovation samples before blending whitened variance into bootstrap R. */
        private const val RA_NOISE_ARMA_MIN_SAMPLES = 35

        // --- Raw-altitude median depth (B) ---
        // ~1.1 s at 10 Hz; stronger rejection of baro micro‑spikes from taps / case flex.
        private const val RA_RAW_MEDIAN_WINDOW_SIZE = 11

        // --- Drift healer (C) ---
        // When the pipeline is quiet (no clamp, no burst, near-zero vs) we softly
        // pull the Kalman height toward the median of recent clean samples and
        // damp the Kalman velocity toward zero. This heals drift accumulated
        // during tap bursts on a stationary device.
        private const val RA_HEALER_QUIET_SAMPLES = 8
        private const val RA_HEALER_CLEAN_WINDOW_SIZE = 8
        private const val RA_HEALER_ALPHA_H = 0.2
        private const val RA_HEALER_ALPHA_V = 0.4
        private const val RA_HEALER_MAX_STEP_M = 0.3

        // Motion-gate (accelerometer parking) tuning. Values are conservative:
        // we'd rather wake the accel a bit early than miss a moving lift.
        private const val MOTION_GATE_SETTLE_VS_MPS = 0.05
        private const val MOTION_GATE_WAKE_VS_MPS = 0.10
        private const val MOTION_GATE_SETTLE_HOLD_MS = 15_000L
    }

    private val lastFilteredPressureHpa = AtomicReference<Double?>(null)
    private val aglTargetZeroHpa = AtomicReference<Double?>(null)
    private var aglNudgeJob: Job? = null

    /**
     * Running sample counter in `ROPE_ACTIVE` used for configurable write-decimation.
     * Reset on every mode change so each RA session starts from index 0 and emits the
     * first sample deterministically (important for short sessions).
     */
    private var raRawWriteCounter: Long = 0L
    private var raRawWriteCounterModeKey: PowerMode? = null

    private val shockFlow = settingsRepository.settings.map { it.shockThresholdMps2 }.distinctUntilChanged()
    private val jerkThresholdFlow = settingsRepository.settings.map { it.jerkThresholdMps3 }.distinctUntilChanged()
    private val jerkHoldFlow = settingsRepository.settings.map { it.jerkHoldMillis }.distinctUntilChanged()
    private val medianFlow = settingsRepository.settings.map { it.medianWindowSize }.distinctUntilChanged()
    private val iirFlow = settingsRepository.settings.map { it.iirAlpha }.distinctUntilChanged()
    private val baroSlowIirFlow = settingsRepository.settings.map { it.baroSlowIirAlpha }.distinctUntilChanged()
    private val baroLimiterFlow = settingsRepository.settings.map { s ->
        BaroWeatherInputLimiter(
            maxSlopeHpaPerSec = s.baroInputMaxSlopeHpaPerSec,
            stationaryAccelToleranceMps2 = s.baroStationaryAccelToleranceMps2,
            freezeWhenMoving = s.baroFreezeWhenMoving,
            movingSlopeFactor = s.baroMovingSlopeFactor,
        )
    }.distinctUntilChanged()

    private val filteredBase = pressureFilter.filteredPressure(
        barometerDataSource.pressureReadings,
        motionDataSource.motionSamples,
        shockFlow,
        jerkThresholdFlow,
        jerkHoldFlow,
        medianFlow,
        iirFlow,
        baroSlowIirFlow,
        baroLimiterFlow,
    )

    private val pressureHistory = java.util.Collections.synchronizedList(mutableListOf<Pair<Long, Double>>())
    private val trendsByHour = MutableStateFlow<Map<Int, TrendSummary?>>(emptyMap())

    private val filteredShared = filteredBase
        .onEach { fp ->
            lastFilteredPressureHpa.set(fp.pressureHpa)
            updateTrendState(fp)
        }
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private fun updateTrendState(fp: FilteredPressureSample) {
        val now = fp.timestampMillis
        val retainMs = (AnalysisWindowHours.allowed.max() + 1) * 3_600_000L
        val minRetain = now - retainMs
        synchronized(pressureHistory) {
            pressureHistory.add(fp.timestampMillis to fp.baroWeatherPressureHpa)
            pressureHistory.removeIf { it.first < minRetain }
            val map = AnalysisWindowHours.allowed.associateWith { h ->
                computeTrendSummary(pressureHistory, h, now)
            }
            trendsByHour.value = map
        }
    }

    private val calibrationState = calibrationStore.calibration
        .stateIn(scope, SharingStarted.Eagerly, CalibrationState.Uncalibrated)
    private val powerModeForAltitudeState = powerModeController.state
        .map { it.currentMode }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, PowerMode.ECO)

    private val altLock = Any()
    private var prevAlt: Pair<Long, Double>? = null
    private val writeLock = Any()
    private var ecoLastWriteMs: Long = 0L
    private var ecoLastPressure: Double? = null
    private var ecoLastAltitude: Double? = null
    private var ecoAggStartMs: Long = 0L
    private var ecoAggCount: Int = 0
    private var ecoAggPressureSum: Double = 0.0
    private var ecoAggFilteredPressureSum: Double = 0.0
    private var ecoAggMinPressure: Double = Double.POSITIVE_INFINITY
    private var ecoAggMaxPressure: Double = Double.NEGATIVE_INFINITY
    private var ecoLastFlushCount: Int = 0
    private var ecoLastFlushAtMs: Long = 0L
    private var altLastWriteMs: Long = 0L
    private var altLastPressure: Double? = null
    private var devLastStatsAtMs: Long = 0L

    /** EMA state for [observeAltitudeForRopeDisplay] when rope tracking is on. */
    private val ropeAltLock = Any()
    private var ropeSmoothedAlt: Double? = null
    private var ropePrevTimeMillis: Long? = null
    private var ropePrevSmoothed: Double? = null
    private var ropeShockStreak: Int = 0
    /** Wall-clock start of current continuous shock-contamination span (RA); for stale streak reset. */
    private var ropeShockContaminatedSinceMs: Long? = null
    private var ropePrevGradientInputAlt: Double? = null
    private var ropePrevGradientInputTs: Long? = null
    private val ropeRawAltMedianWindow = ArrayDeque<Double>()
    private var ropeTapIgnoreUntilMs: Long = 0L
    private var ropeStationaryBaseAlt: Double? = null
    // 2D Kalman state for Rope/RA: x = [height, verticalSpeed].
    private var ropeKalmanH: Double? = null
    private var ropeKalmanV: Double? = null
    private var ropeP00: Double = 1.0
    private var ropeP01: Double = 0.0
    private var ropeP10: Double = 0.0
    private var ropeP11: Double = 1.0
    private var raMeasurementRFixed: Double? = null
    private var raNoiseWindowStartMs: Long = 0L
    private var raNoiseCount: Int = 0
    private var raNoiseMean: Double = 0.0
    private var raNoiseM2: Double = 0.0
    private var raNoiseInnovN: Int = 0
    private var raNoiseInnovMean: Double = 0.0
    private var raNoiseInnovM2: Double = 0.0
    private var raFreezeDevLastAtMs: Long = 0L
    private var raDevLastGradientClamped: Boolean = false
    private var raDevLastRawVsMps: Double = 0.0
    private var raDevLastClampedInputAltM: Double = 0.0
    private var raDevLastRawInputAltM: Double = 0.0
    private var raDevLastShockStreak: Int = 0
    private var raDevLastGradientClampMaxVsMps: Double = RaGradientClampMaxVsMps
    private var raDevLastStrictRealtime: Boolean = false
    private var raDevLastMeasurementR: Double = 0.0
    private var raDevMeasurementRFixed: Boolean = false
    private var raDevWindowStartMs: Long = 0L
    private var raDevWindowClampHits: Int = 0
    private var raDevWindowTapSuppressHits: Int = 0
    private var raDevWindowMaxRawVsAbs: Double = 0.0
    private var raDevWindowBurstSamples: Int = 0
    private var raDevWindowHealerTicks: Int = 0

    /**
     * When non-null, the next RA combine-emission will re-anchor the Kalman state to this
     * sensor-altitude value and clear burst/healer/clamp-hit state. Set by
     * [notifyRaCalibrationApplied] from the UI after a successful P2 calibration so the
     * Kalman estimate stops drifting relative to the freshly declared `Z_calib`.
     */
    private val ropeCalibrationResetAnchor = AtomicReference<Double?>(null)

    /** Sliding timestamps of recent gradient-clamp hits (A). */
    private val ropeClampHitTimestamps = ArrayDeque<Long>()
    private var ropeBurstActive: Boolean = false
    /** Wall-clock ms when the current burst became active; 0 when no active burst. */
    private var ropeBurstStartedAtMs: Long = 0L
    /** Snapshot of `ropeKalmanH` at the moment burst turned on; target for stuck-burst fallback healer. */
    private var ropeKalmanHAtBurstStart: Double? = null
    private var raDevLastBurstActive: Boolean = false
    private var raDevLastBurstHits: Int = 0
    private var raDevLastStuckBurst: Boolean = false
    private var raDevLastBurstDurMs: Long = 0L

    /** Rolling window of recent clean (unclamped, non-burst) altitude samples for the drift healer (C). */
    private val ropeCleanSampleWindow = ArrayDeque<Double>()
    private var ropeQuietStreak: Int = 0
    private var raDevLastHealerActive: Boolean = false
    private var raDevLastQuietStreak: Int = 0

    /** (ts, jerk) for variance-based continuous shock R. */
    private val ropeJerkHist = ArrayDeque<Pair<Long, Double>>()
    /** (ts, linearAccelZ) for ZUPT variance gate. */
    private val ropeLinZHist = ArrayDeque<Pair<Long, Double>>()
    private var ropeZuptQuietMs: Long = 0L
    private var raDevLastJerkVar: Double = 0.0
    private var raDevLastLinZVar: Double = 0.0
    private var raDevLastZuptActive: Boolean = false

    /** While `ts < this`, burst stays off after a forced window clear (pocket-walk re-entry guard). */
    private var ropeBurstRecoverCooldownUntilMs: Long = 0L

    private val altitudeShared = combine(filteredShared, calibrationState, powerModeForAltitudeState) { fp, cal, powerMode ->
        val altM = altitudeMetersFromCalibration(cal, fp.pressureHpa)
        val alt = altM ?: 0.0
        val vs: Double
        synchronized(altLock) {
            val prev = prevAlt
            vs = if (powerMode == PowerMode.ECO) {
                0.0
            } else if (prev != null) {
                val dt = (fp.timestampMillis - prev.first) / 1000.0
                if (dt > 1e-6) (alt - prev.second) / dt else 0.0
            } else {
                0.0
            }
            prevAlt = fp.timestampMillis to alt
        }
        AltitudeSample(fp.timestampMillis, alt, vs)
    }.shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val raAltitudeStateShared = combine(
        altitudeShared,
        settingsRepository.settings,
        filteredShared,
        powerModeController.state,
        calibrationState,
    ) { alt, settings, fp, powerState, cal ->
        synchronized(ropeAltLock) {
            if (powerState.currentMode != PowerMode.ROPE_ACTIVE) {
                ropeSmoothedAlt = null
                ropePrevTimeMillis = null
                ropePrevSmoothed = null
                ropeShockStreak = 0
                ropeShockContaminatedSinceMs = null
                ropePrevGradientInputAlt = null
                ropePrevGradientInputTs = null
                ropeRawAltMedianWindow.clear()
                ropeTapIgnoreUntilMs = 0L
                ropeStationaryBaseAlt = null
                ropeKalmanH = null
                ropeKalmanV = null
                ropeP00 = 1.0
                ropeP01 = 0.0
                ropeP10 = 0.0
                ropeP11 = 1.0
                raMeasurementRFixed = null
                raNoiseWindowStartMs = 0L
                raNoiseCount = 0
                raNoiseMean = 0.0
                raNoiseM2 = 0.0
                raNoiseInnovN = 0
                raNoiseInnovMean = 0.0
                raNoiseInnovM2 = 0.0
                raDevWindowStartMs = 0L
                raDevWindowClampHits = 0
                raDevWindowTapSuppressHits = 0
                raDevWindowMaxRawVsAbs = 0.0
                raDevWindowBurstSamples = 0
                raDevWindowHealerTicks = 0
                ropeClampHitTimestamps.clear()
                ropeBurstActive = false
                ropeBurstStartedAtMs = 0L
                ropeKalmanHAtBurstStart = null
                ropeCleanSampleWindow.clear()
                ropeQuietStreak = 0
                raDevLastBurstActive = false
                raDevLastBurstHits = 0
                raDevLastStuckBurst = false
                raDevLastBurstDurMs = 0L
                raDevLastHealerActive = false
                raDevLastQuietStreak = 0
                ropeBurstRecoverCooldownUntilMs = 0L
                return@combine RaAltitudeState(
                    timestampMillis = alt.timestampMillis,
                    rawAltitudeMeters = alt.altitudeMeters,
                    clampedInputAltitudeMeters = alt.altitudeMeters,
                    kalmanAltitudeMeters = alt.altitudeMeters,
                    outputAltitudeMeters = alt.altitudeMeters,
                    outputVerticalSpeedMps = alt.verticalSpeedMps,
                    isGradientClamped = false,
                    isSpikeFrozen = false,
                    isWatchdogUnfreeze = false,
                    isStrictRealtime = settings.raStrictRealtimeEnabled,
                    shockSpikeDetected = false,
                    shockStreak = 0,
                    freezeUntilMillis = 0L,
                    isRebasing = false,
                )
            }
            val ts = alt.timestampMillis
            // Consume a pending calibration reset if the UI requested one since the last
            // emission. We re-anchor the Kalman estimate to the freshly calibrated
            // sensor altitude so that Z = H - H_calib + Z_calib equals Z_calib on the
            // NEXT sample, and we drop all accumulated burst/healer/noise state so the
            // adaptive pipeline starts clean against the new reference.
            ropeCalibrationResetAnchor.getAndSet(null)?.let { anchorH ->
                ropeSmoothedAlt = null
                ropePrevTimeMillis = null
                ropePrevSmoothed = null
                ropeShockStreak = 0
                ropeShockContaminatedSinceMs = null
                ropePrevGradientInputAlt = null
                ropePrevGradientInputTs = null
                ropeRawAltMedianWindow.clear()
                ropeTapIgnoreUntilMs = 0L
                ropeStationaryBaseAlt = null
                ropeKalmanH = anchorH
                ropeKalmanV = 0.0
                ropeP00 = 1.0
                ropeP01 = 0.0
                ropeP10 = 0.0
                ropeP11 = 1.0
                raMeasurementRFixed = null
                raNoiseWindowStartMs = 0L
                raNoiseCount = 0
                raNoiseMean = 0.0
                raNoiseM2 = 0.0
                raNoiseInnovN = 0
                raNoiseInnovMean = 0.0
                raNoiseInnovM2 = 0.0
                ropeClampHitTimestamps.clear()
                ropeBurstActive = false
                ropeBurstStartedAtMs = 0L
                ropeKalmanHAtBurstStart = null
                ropeCleanSampleWindow.clear()
                ropeQuietStreak = 0
                ropeBurstRecoverCooldownUntilMs = 0L
                ropeJerkHist.clear()
                ropeLinZHist.clear()
                ropeZuptQuietMs = 0L
            }
            if (fp.shockContaminated) {
                if (ropeShockContaminatedSinceMs == null) {
                    ropeShockContaminatedSinceMs = ts
                }
                val cap = settings.raShockStreakCap.coerceIn(20, 2000)
                val staleMs = settings.raShockStaleResetMs
                if (staleMs > 0) {
                    val since = ropeShockContaminatedSinceMs!!
                    if (ts - since >= staleMs) {
                        ropeShockStreak = 0
                        ropeShockContaminatedSinceMs = ts
                    }
                }
                ropeShockStreak = (ropeShockStreak + 1).coerceAtMost(cap)
            } else {
                ropeShockStreak = 0
                ropeShockContaminatedSinceMs = null
            }
            val dtSec = ropePrevTimeMillis
                ?.let { ((ts - it) / 1000.0).coerceIn(0.02, 0.25) }
                ?: 0.1
            pushRaSlidingSample(ropeJerkHist, ts, kotlin.math.abs(fp.jerkMps3), RA_JERK_VAR_WINDOW_MS)
            pushRaSlidingSample(ropeLinZHist, ts, fp.linearAccelZMps2, RA_ZUPT_LINZ_WINDOW_MS)
            val strictRealtime = settings.raStrictRealtimeEnabled
            val raZuptLinzVarMax = settings.raZuptLinzVarMax
            val raZuptHoldMs = settings.raZuptHoldMs.toLong()
            val raZuptMeasurementRV = settings.raZuptMeasurementRV
            val raJerkRVarAlpha = settings.raJerkRVarAlpha
            val shockRMax = settings.raShockRMaxMultiplier.coerceIn(2.0, 30.0)
            val shockRModerate = settings.raShockRModerateMultiplier.coerceIn(1.2, 20.0)
            val burstRMax = settings.raBurstRMaxMultiplier.coerceIn(5.0, 80.0)
            val burstRTaper = settings.raBurstRTaperMultiplier.coerceIn(2.0, 40.0)
            val raPressureSpikeJumpM = settings.raPressureSpikeJumpM
            val raPressureSpikeIgnoreMs = settings.raPressureSpikeIgnoreMs.toLong()
            if (raDevWindowStartMs == 0L) {
                raDevWindowStartMs = ts
            }
            ropeRawAltMedianWindow.addLast(alt.altitudeMeters)
            while (ropeRawAltMedianWindow.size > RA_RAW_MEDIAN_WINDOW_SIZE) ropeRawAltMedianWindow.removeFirst()
            val medianRaw = ropeRawAltMedianWindow.sorted()[ropeRawAltMedianWindow.size / 2]

            val prevGradientOut = ropePrevGradientInputAlt
            if (!strictRealtime && prevGradientOut != null) {
                val ju = abs(medianRaw - prevGradientOut)
                if (ju >= raPressureSpikeJumpM) {
                    ropeTapIgnoreUntilMs = maxOf(ropeTapIgnoreUntilMs, ts + raPressureSpikeIgnoreMs)
                }
            }

            if (ropeBurstActive &&
                ropeBurstStartedAtMs > 0L &&
                (ts - ropeBurstStartedAtMs) >= RA_BURST_FORCE_RECOVER_AFTER_MS
            ) {
                ropeClampHitTimestamps.clear()
                ropeBurstRecoverCooldownUntilMs = ts + RA_BURST_RECOVER_COOLDOWN_MS
            }

            // --- A: pressure-domain burst detector (independent of accelerometer) ---
            // Probe current burst state using clamp density in a sliding window BEFORE
            // running the clamp on this sample. Hysteresis: enter at >=20, exit at <=5.
            val burstCutoffMs = ts - RA_BURST_WINDOW_MS
            while (ropeClampHitTimestamps.isNotEmpty() && ropeClampHitTimestamps.first() < burstCutoffMs) {
                ropeClampHitTimestamps.removeFirst()
            }
            val burstHitsPre = ropeClampHitTimestamps.size
            val burstActive = if (ts < ropeBurstRecoverCooldownUntilMs) {
                false
            } else {
                !strictRealtime && if (ropeBurstActive) {
                    burstHitsPre > RA_BURST_EXIT_HITS
                } else {
                    burstHitsPre >= RA_BURST_ENTER_HITS
                }
            }
            // Track burst transitions: on entry we snapshot the current Kalman height
            // as the anchor for the stuck-burst fallback healer; on exit we clear it
            // so the snapshot can't leak across unrelated bursts.
            if (burstActive && !ropeBurstActive) {
                ropeBurstStartedAtMs = ts
                ropeKalmanHAtBurstStart = ropeKalmanH
            } else if (!burstActive && ropeBurstActive) {
                ropeBurstStartedAtMs = 0L
                ropeKalmanHAtBurstStart = null
            }
            ropeBurstActive = burstActive
            val burstDurationMs = if (burstActive && ropeBurstStartedAtMs > 0L) {
                (ts - ropeBurstStartedAtMs).coerceAtLeast(0L)
            } else {
                0L
            }
            val stuckBurst = burstActive && burstDurationMs >= RA_BURST_STUCK_MS
            val shockOrBurst = fp.shockContaminated || burstActive

            // Arm short tap suppression on the initial accelerometer-shock burst (as before)
            // OR when we're entering a pressure burst. Only the first sample of the burst
            // triggers the ignore window so the pipeline keeps flowing afterwards.
            if (!strictRealtime) {
                if (fp.shockContaminated && ropeShockStreak <= 6) {
                    ropeTapIgnoreUntilMs = maxOf(ropeTapIgnoreUntilMs, ts + 280L)
                } else if (burstActive && !raDevLastBurstActive) {
                    ropeTapIgnoreUntilMs = ts + RA_BURST_TAP_IGNORE_MS
                }
            }
            val tapSuppressed = !strictRealtime && ts < ropeTapIgnoreUntilMs
            if (tapSuppressed) {
                raDevWindowTapSuppressHits += 1
            }
            val tapSuppressedRaw = if (tapSuppressed) {
                ropePrevGradientInputAlt ?: medianRaw
            } else {
                medianRaw
            }
            val shockLimitedRaw = if (!strictRealtime && shockOrBurst) {
                val prev = ropePrevGradientInputAlt
                if (prev != null) {
                    prev + (tapSuppressedRaw - prev).coerceIn(
                        -RA_SHOCK_BURST_MAX_DELTA_M,
                        RA_SHOCK_BURST_MAX_DELTA_M,
                    )
                } else {
                    tapSuppressedRaw
                }
            } else {
                tapSuppressedRaw
            }
            val gradClampMaxVs = settings.raGradientClampMaxVsMps.coerceIn(0.8, 8.0)
            raDevLastGradientClampMaxVsMps = gradClampMaxVs
            val gradient = applyGradientClamp(
                prevAltitudeMeters = ropePrevGradientInputAlt,
                prevTimestampMillis = ropePrevGradientInputTs,
                currentAltitudeMeters = shockLimitedRaw,
                currentTimestampMillis = ts,
                maxAbsVsMps = gradClampMaxVs,
                strictRealtimeEnabled = strictRealtime,
            )
            val clampedInput = gradient.clampedAltitudeMeters
            val gradientClamped = gradient.wasClamped
            val rawVsMps = gradient.rawVerticalSpeedMps
            if (gradientClamped) {
                raDevWindowClampHits += 1
                ropeClampHitTimestamps.addLast(ts)
            }
            if (burstActive) raDevWindowBurstSamples += 1
            raDevWindowMaxRawVsAbs = maxOf(raDevWindowMaxRawVsAbs, kotlin.math.abs(rawVsMps))
            ropePrevGradientInputAlt = clampedInput
            ropePrevGradientInputTs = ts
            raDevLastGradientClamped = gradientClamped
            raDevLastRawVsMps = rawVsMps
            raDevLastRawInputAltM = shockLimitedRaw
            raDevLastClampedInputAltM = clampedInput
            raDevLastShockStreak = ropeShockStreak
            raDevLastStrictRealtime = strictRealtime
            raDevLastBurstActive = burstActive
            raDevLastBurstHits = ropeClampHitTimestamps.size
            raDevLastLinZVar = varianceOfSamples(ropeLinZHist.map { it.second })
            val zuptCalm = raDevLastLinZVar <= raZuptLinzVarMax &&
                ropeLinZHist.size >= 5 &&
                !burstActive && !gradientClamped && !fp.shockContaminated && !strictRealtime
            if (zuptCalm) {
                ropeZuptQuietMs += (dtSec * 1000.0).toLong().coerceIn(0L, 1000L)
            } else {
                ropeZuptQuietMs = 0L
            }
            maybePublishRaFreezeStats(ts, settings)

            // Estimate measurement noise variance from stationary, non-burst samples once,
            // then keep fixed R. Burst samples are excluded so a noisy bootstrap session
            // doesn't lock R at a pathologically large value.
            val stationaryForNoise = kotlin.math.abs(alt.verticalSpeedMps) <= settings.ropeStationaryVsThresholdMps
            if (raMeasurementRFixed == null && stationaryForNoise && !burstActive && !gradientClamped && !fp.shockContaminated) {
                if (raNoiseWindowStartMs == 0L) raNoiseWindowStartMs = ts
                raNoiseCount += 1
                val delta = clampedInput - raNoiseMean
                raNoiseMean += delta / raNoiseCount
                val delta2 = clampedInput - raNoiseMean
                raNoiseM2 += delta * delta2
                val refP = referencePressureHpa(cal)
                val innovMeters = if (refP != null && raNoiseCount >= 2) {
                    fp.pressureDiffInnovationHpa * abs(
                        relativeAltitudeMetersBarometricDerivativeWrtCurrentPressureHpa(
                            refP,
                            fp.pressureHpa,
                        ),
                    )
                } else {
                    null
                }
                if (innovMeters != null) {
                    raNoiseInnovN += 1
                    val di = innovMeters - raNoiseInnovMean
                    raNoiseInnovMean += di / raNoiseInnovN
                    val d2i = innovMeters - raNoiseInnovMean
                    raNoiseInnovM2 += di * d2i
                }
                val elapsed = ts - raNoiseWindowStartMs
                if (elapsed >= 12_000L && raNoiseCount >= 40) {
                    val varHeight = raNoiseM2 / (raNoiseCount - 1).coerceAtLeast(1)
                    val varInnov = if (refP != null && raNoiseInnovN >= RA_NOISE_ARMA_MIN_SAMPLES) {
                        raNoiseInnovM2 / (raNoiseInnovN - 1).coerceAtLeast(1)
                    } else {
                        null
                    }
                    val rawVariance = if (varInnov != null) {
                        maxOf(varHeight, varInnov)
                    } else {
                        varHeight
                    }
                    if (rawVariance >= RA_NOISE_CEILING_REJECT_VAR) {
                        // Bootstrap window was contaminated — discard and restart the
                        // estimator instead of locking R at a pathologically large value.
                        raNoiseWindowStartMs = 0L
                        raNoiseCount = 0
                        raNoiseMean = 0.0
                        raNoiseM2 = 0.0
                        raNoiseInnovN = 0
                        raNoiseInnovMean = 0.0
                        raNoiseInnovM2 = 0.0
                    } else {
                        raMeasurementRFixed = rawVariance.coerceIn(RA_KALMAN_R_MIN, 0.05)
                    }
                }
            }
            val baseMeasurementR = raMeasurementRFixed ?: run {
                val measurementSigmaM = settings.ropeKalmanMeasurementSigmaM.coerceIn(0.005, 0.1)
                (measurementSigmaM * measurementSigmaM).coerceAtLeast(RA_KALMAN_R_MIN)
            }
            // Inflate R during pressure burst or IMU-flagged shock; taper by |innovation| below.
            raDevMeasurementRFixed = raMeasurementRFixed != null
            val sigmaA = settings.ropeKalmanProcessAccelSigmaMps2.coerceIn(0.1, 3.0)
            val sigmaA2 = sigmaA * sigmaA
            val dt2 = dtSec * dtSec
            val dt3 = dt2 * dtSec
            val q00 = (dt3 / 3.0) * sigmaA2
            val q01 = (dt2 / 2.0) * sigmaA2
            val q10 = q01
            val q11 = dtSec * sigmaA2

            if (ropeKalmanH == null || ropeKalmanV == null) {
                ropeKalmanH = clampedInput
                ropeKalmanV = 0.0
                ropeP00 = 0.6
                ropeP01 = 0.0
                ropeP10 = 0.0
                ropeP11 = 0.8
            }

            // Predict step (constant-velocity model).
            // While a pressure-burst is active, damp v0 before using it to predict
            // position. Otherwise the inflated-R update barely corrects v, and the
            // predicted H can walk off on a stale (and probably wrong) velocity.
            val h0 = ropeKalmanH ?: clampedInput
            val v0raw = ropeKalmanV ?: 0.0
            val v0pre = if (burstActive) v0raw * (1.0 - RA_BURST_V_DECAY) else v0raw
            val v0 = if (RA_ROPE_PREDICT_EXTRA_DAMPING_PER_S > 0.0 && !burstActive) {
                v0pre * kotlin.math.exp(-RA_ROPE_PREDICT_EXTRA_DAMPING_PER_S * dtSec)
            } else {
                v0pre
            }
            // Short-term IMU assist (device Z); barometer R is inflated during shock/tap anyway.
            val imuAssistVs = if (fp.shockContaminated && kotlin.math.abs(fp.linearAccelZMps2) > 0.05) {
                fp.linearAccelZMps2 * dtSec * 0.35
            } else {
                0.0
            }
            val vPred = v0 + imuAssistVs
            val hPred = h0 + vPred * dtSec
            val p00Pred = ropeP00 + dtSec * (ropeP10 + ropeP01) + dt2 * ropeP11 + q00
            val p01Pred = ropeP01 + dtSec * ropeP11 + q01
            val p10Pred = ropeP10 + dtSec * ropeP11 + q10
            val p11Pred = ropeP11 + q11

            // Update step: z = measured altitude.
            val innovation = clampedInput - hPred
            val absInnov = kotlin.math.abs(innovation)
            val jerkVar = varianceOfSamples(ropeJerkHist.map { it.second })
            raDevLastJerkVar = jerkVar
            val shockRContinuous = baseMeasurementR *
                (1.0 + raJerkRVarAlpha * jerkVar).coerceIn(1.0, shockRMax)
            val measurementRUsed = when {
                burstActive -> when {
                    absInnov > RA_LARGE_INNOVATION_TRUST_M ->
                        baseMeasurementR * burstRTaper.coerceAtMost(burstRMax)
                    else -> baseMeasurementR * burstRMax
                }
                fp.shockContaminated -> when {
                    absInnov > RA_LARGE_INNOVATION_TRUST_M ->
                        kotlin.math.min(baseMeasurementR, shockRContinuous)
                    absInnov > RA_MODERATE_INNOVATION_RELAX_M ->
                        kotlin.math.min(baseMeasurementR * shockRModerate, shockRContinuous)
                    else -> shockRContinuous
                }
                else -> baseMeasurementR
            }
            raDevLastMeasurementR = measurementRUsed
            val s = (p00Pred + measurementRUsed).coerceAtLeast(1e-9)
            val k0 = p00Pred / s
            val k1 = p10Pred / s
            var hUpd = hPred + k0 * innovation
            var vUpd = vPred + k1 * innovation
            var p00Upd = (1.0 - k0) * p00Pred
            var p01Upd = (1.0 - k0) * p01Pred
            var p10Upd = p10Pred - k1 * p00Pred
            var p11Upd = p11Pred - k1 * p01Pred

            val ropeZuptActive = !strictRealtime && ropeZuptQuietMs >= raZuptHoldMs
            raDevLastZuptActive = ropeZuptActive
            if (ropeZuptActive) {
                val innovV = 0.0 - vUpd
                val rV = raZuptMeasurementRV
                val sV = p11Upd + rV
                val kH = p01Upd / sV
                val kV = p11Upd / sV
                hUpd += kH * innovV
                vUpd += kV * innovV
                val hp0 = p10Upd
                val hp1 = p11Upd
                p00Upd -= kH * hp0
                p01Upd -= kH * hp1
                p10Upd -= kV * hp0
                p11Upd -= kV * hp1
            }

            val prevOutput = ropePrevSmoothed
            val postKalmanBase = settings.raPostKalmanShockMaxStepM
            val postKalmanShockStepCap = when {
                absInnov > RA_LARGE_INNOVATION_TRUST_M ->
                    postKalmanBase * RA_POST_KALMAN_SHOCK_STEP_LARGE
                absInnov > RA_MODERATE_INNOVATION_RELAX_M ->
                    postKalmanBase * RA_POST_KALMAN_SHOCK_STEP_MODERATE
                else -> postKalmanBase
            }
            val (hStable, vStable) = if (!strictRealtime && shockOrBurst && prevOutput != null) {
                val limitedH = prevOutput + (hUpd - prevOutput).coerceIn(
                    -postKalmanShockStepCap,
                    postKalmanShockStepCap,
                )
                val limitedV = ((limitedH - prevOutput) / dtSec).coerceIn(-6.0, 6.0)
                limitedH to limitedV
            } else {
                hUpd to vUpd
            }

            // --- C: drift healer on quiet periods ---
            // Track a rolling window of clean samples (no clamp, no burst) and count
            // consecutive quiet ticks. When we've been quiet for >= RA_HEALER_QUIET_SAMPLES,
            // softly pull the Kalman height toward the median of clean samples and damp
            // velocity toward zero. This corrects drift accumulated during earlier bursts
            // without producing visible jumps.
            //
            // NOTE: we intentionally do NOT require `!fp.shockContaminated` here.
            // Soft taps on the case often keep the accelerometer-based shockStreak
            // latched for tens of seconds even when the pressure pipe is perfectly
            // quiet — trusting the pressure-domain signals (gradientClamped + burst)
            // is more reliable and avoids an unkillable drift.
            val quietTick = !gradientClamped &&
                !burstActive &&
                kotlin.math.abs(vStable) < settings.ropeStationaryVsThresholdMps
            ropeQuietStreak = if (quietTick) {
                (ropeQuietStreak + 1).coerceAtMost(10_000)
            } else {
                0
            }
            if (!gradientClamped && !burstActive) {
                ropeCleanSampleWindow.addLast(clampedInput)
                while (ropeCleanSampleWindow.size > RA_HEALER_CLEAN_WINDOW_SIZE) {
                    ropeCleanSampleWindow.removeFirst()
                }
            }
            var healerActive = false
            var hHealed = hStable
            var vHealed = vStable
            if (!strictRealtime &&
                ropeQuietStreak >= RA_HEALER_QUIET_SAMPLES &&
                ropeCleanSampleWindow.size >= 5
            ) {
                val sortedClean = ropeCleanSampleWindow.sorted()
                val target = sortedClean[sortedClean.size / 2]
                val diff = (target - hStable).coerceIn(-RA_HEALER_MAX_STEP_M, RA_HEALER_MAX_STEP_M)
                hHealed = hStable + diff * RA_HEALER_ALPHA_H
                vHealed = vStable * (1.0 - RA_HEALER_ALPHA_V)
                healerActive = true
                raDevWindowHealerTicks += 1
            } else if (!strictRealtime && stuckBurst) {
                // Fallback: the burst has been active ≥ RA_BURST_STUCK_MS, so we
                // won't get clean samples any time soon. Anchor to the H_Kalman
                // we captured at burst onset — it represents our last un-drifted
                // state — and pull back with very conservative parameters.
                ropeKalmanHAtBurstStart?.let { anchor ->
                    val diff = (anchor - hStable).coerceIn(
                        -RA_STUCK_BURST_MAX_STEP_M,
                        RA_STUCK_BURST_MAX_STEP_M,
                    )
                    hHealed = hStable + diff * RA_STUCK_BURST_ALPHA_H
                    vHealed = vStable * (1.0 - RA_HEALER_ALPHA_V)
                    healerActive = true
                    raDevWindowHealerTicks += 1
                }
            }
            raDevLastHealerActive = healerActive
            raDevLastQuietStreak = ropeQuietStreak
            raDevLastStuckBurst = stuckBurst
            raDevLastBurstDurMs = burstDurationMs

            ropeKalmanH = hHealed
            ropeKalmanV = vHealed
            ropeP00 = p00Upd
            ropeP01 = p01Upd
            ropeP10 = p10Upd
            ropeP11 = p11Upd

            val moving = kotlin.math.abs(vHealed) > settings.ropeStationaryVsThresholdMps
            val sm = hHealed
            val clamped = if (!moving) {
                // When the healer is actively nudging h we must follow the baseline with it,
                // otherwise the stationary clamp would lock the output at the (drifted) baseline
                // and the healer's correction would never reach the screen.
                val baseline = if (healerActive) sm else (ropeStationaryBaseAlt ?: sm)
                ropeStationaryBaseAlt = baseline
                sm.coerceIn(
                    baseline - settings.ropeStationaryClampM,
                    baseline + settings.ropeStationaryClampM,
                )
            } else {
                ropeStationaryBaseAlt = null
                sm
            }
            val vsOut = vHealed
            ropeSmoothedAlt = clamped
            ropePrevSmoothed = clamped
            ropePrevTimeMillis = ts
            RaAltitudeState(
                timestampMillis = ts,
                rawAltitudeMeters = shockLimitedRaw,
                clampedInputAltitudeMeters = clampedInput,
                kalmanAltitudeMeters = hHealed,
                outputAltitudeMeters = clamped,
                outputVerticalSpeedMps = vsOut,
                isGradientClamped = gradientClamped,
                isSpikeFrozen = burstActive,
                isWatchdogUnfreeze = false,
                isStrictRealtime = strictRealtime,
                shockSpikeDetected = gradientClamped || burstActive,
                shockStreak = ropeShockStreak,
                freezeUntilMillis = 0L,
                isRebasing = healerActive,
            )
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)
    private val altitudeForRopeDisplayShared = raAltitudeStateShared
        .map { it.toAltitudeSample() }
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val powerModeShared = powerModeController.state
        .map { it.currentMode }
        .distinctUntilChanged()
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val processingProfileShared = powerModeShared
        .map { powerState ->
        if (powerState == PowerMode.ECO) {
            ProcessingProfile.ECO
        } else {
            ProcessingProfile.PRECISION
        }
    }.distinctUntilChanged().shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val livePressureShared = powerModeShared
        .flatMapLatest { mode ->
            when (mode) {
                PowerMode.ECO -> {
                filteredShared.sample(ECO_UI_UPDATE_PERIOD_MS)
                }
                PowerMode.ALT_MEDIUM -> {
                    filteredShared.sample(ALT_UI_UPDATE_PERIOD_MS)
                }
                PowerMode.ROPE_ACTIVE -> {
                    filteredShared
                }
            }
        }
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val liveAltitudeShared = powerModeShared
        .flatMapLatest { mode ->
            when (mode) {
                PowerMode.ECO -> {
                altitudeShared.sample(ECO_UI_UPDATE_PERIOD_MS)
                }
                PowerMode.ALT_MEDIUM -> {
                    altitudeShared.sample(ALT_UI_UPDATE_PERIOD_MS)
                }
                PowerMode.ROPE_ACTIVE -> {
                    altitudeShared
                }
            }
        }
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    init {
        // Split write pipeline by mode so ECO does NOT subscribe to `altitudeShared`.
        // In ECO the altitude is computed inline from `filteredShared` + calibration
        // (cheap stateless call), which lets `altitudeShared` and `prevAlt` go idle
        // when the only active consumer is the ECO background recorder.
        powerModeShared
            .flatMapLatest { mode ->
                when (mode) {
                    PowerMode.ECO -> combine(
                        filteredShared,
                        calibrationState,
                        ropeSessionController.activeSessionId,
                        settingsRepository.settings,
                    ) { fp, cal, sessionId, settings ->
                        resetAltTracking()
                        raRawWriteCounterModeKey = PowerMode.ECO
                        if (!settings.backgroundTrackingEnabled && sessionId == null) {
                            null
                        } else {
                            val altM = altitudeMetersFromCalibration(cal, fp.pressureHpa) ?: 0.0
                            val entity = RawDataEntity(
                                timestampMillis = fp.timestampMillis,
                                pressureHpa = fp.pressureHpa,
                                filteredPressureHpa = fp.baroWeatherPressureHpa,
                                altitudeMeters = altM,
                                verticalSpeedMps = 0.0,
                                shockFlag = fp.shockContaminated,
                                sessionId = sessionId,
                            )
                            val aggregated = aggregateEcoSample(
                                entity = entity,
                                periodMs = settings.backgroundEcoSamplePeriodMs.toLong(),
                            )
                            aggregated?.let { it to PowerMode.ECO }
                        }
                    }
                    else -> combine(
                        filteredShared,
                        altitudeShared,
                        ropeSessionController.activeSessionId,
                        settingsRepository.settings,
                    ) { fp, alt, sessionId, settings ->
                        if (fp.timestampMillis != alt.timestampMillis) {
                            null
                        } else {
                            val entity = RawDataEntity(
                                timestampMillis = fp.timestampMillis,
                                pressureHpa = fp.pressureHpa,
                                filteredPressureHpa = fp.baroWeatherPressureHpa,
                                altitudeMeters = alt.altitudeMeters,
                                verticalSpeedMps = alt.verticalSpeedMps,
                                shockFlag = fp.shockContaminated,
                                sessionId = sessionId,
                            )
                            when (mode) {
                                PowerMode.ROPE_ACTIVE -> {
                                    resetEcoAggregation()
                                    resetAltTracking()
                                    // Decimation is persistence-only. Kalman, RA display and live
                                    // charts still see every sample via their own shared flows; we
                                    // only skip Room writes. Keep first sample after a mode change
                                    // (idx 0) so a short RA session always leaves at least one row.
                                    val n = settings.raRawDataWriteDecimation.coerceAtLeast(1)
                                    if (raRawWriteCounterModeKey != PowerMode.ROPE_ACTIVE) {
                                        raRawWriteCounter = 0L
                                        raRawWriteCounterModeKey = PowerMode.ROPE_ACTIVE
                                    }
                                    val idx = raRawWriteCounter
                                    raRawWriteCounter = idx + 1
                                    val toWrite = if (n <= 1 || idx % n == 0L) entity else null
                                    toWrite?.let { it to PowerMode.ROPE_ACTIVE }
                                }
                                PowerMode.ALT_MEDIUM -> {
                                    resetEcoAggregation()
                                    raRawWriteCounterModeKey = PowerMode.ALT_MEDIUM
                                    if (!settings.backgroundTrackingEnabled && sessionId == null) {
                                        null
                                    } else {
                                        aggregateAltSample(entity)?.let { it to PowerMode.ALT_MEDIUM }
                                    }
                                }
                                PowerMode.ECO -> null
                            }
                        }
                    }
                }
            }
            .filterNotNull()
            .onEach { (entity, mode) ->
                maybePublishEcoAltRaStats(entity.timestampMillis, mode)
                scope.launch(ioDispatcher) {
                    rawDataWriteBuffer.append(entity)
                }
            }
            .launchIn(scope)

        // Motion-activity gate driver. Only in `ROPE_ACTIVE`: if the RA Kalman output has
        // been within ±MOTION_GATE_SETTLE_VS_MPS for MOTION_GATE_SETTLE_HOLD_MS, we close
        // the gate so the accelerometer listener can drop. Any vs above the wake threshold
        // opens it again instantly. In non-RA modes we always keep the gate open.
        motionActivityGate?.let { gate ->
            var settleSinceMs: Long? = null
            combine(
                powerModeShared,
                raAltitudeStateShared,
            ) { mode, raState ->
                when (mode) {
                    PowerMode.ROPE_ACTIVE -> {
                        val vs = abs(raState.outputVerticalSpeedMps)
                        val now = raState.timestampMillis
                        when {
                            vs >= MOTION_GATE_WAKE_VS_MPS -> {
                                settleSinceMs = null
                                true
                            }
                            vs < MOTION_GATE_SETTLE_VS_MPS -> {
                                val start = settleSinceMs ?: run { settleSinceMs = now; now }
                                now - start < MOTION_GATE_SETTLE_HOLD_MS
                            }
                            else -> {
                                settleSinceMs = null
                                true
                            }
                        }
                    }
                    else -> {
                        settleSinceMs = null
                        true
                    }
                }
            }
                .distinctUntilChanged()
                .onEach { active -> gate.setActive(active) }
                .launchIn(scope)
        }
    }

    override fun observeLivePressure(): Flow<FilteredPressureSample> = livePressureShared

    override fun observeLiveAltitude(): Flow<AltitudeSample> = liveAltitudeShared

    override fun observeAltitudeForRopeDisplay(): Flow<AltitudeSample> = altitudeForRopeDisplayShared
    override fun observeRaAltitudeState(): Flow<RaAltitudeState> = raAltitudeStateShared

    override fun observeProcessingProfile(): Flow<ProcessingProfile> = processingProfileShared

    override fun observeTrend(windowHours: Int): Flow<TrendSummary> {
        val h = AnalysisWindowHours.coerce(windowHours)
        return trendsByHour.mapNotNull { it[h] }
    }

    override fun observeCalibration(): Flow<CalibrationState> = calibrationStore.calibration

    override suspend fun setSeaLevelCalibration(referencePressureHpa: Double?) {
        val ref = referencePressureHpa ?: lastFilteredPressureHpa.get()
        if (ref != null && ref > 0.0) {
            calibrationStore.setSeaLevel(
                referencePressureHpa = ref,
                sourceKind = MslSourceKind.MANUAL,
                sourceDetail = null,
                bumpFilterVersion = false,
            )
        }
    }

    override suspend fun setObjectBaseCalibration() {
        val p = lastFilteredPressureHpa.get()
        if (p != null && p > 0.0) {
            calibrationStore.setObjectBase(
                zeroPressureHpa = p,
                methodKind = AglMethodKind.MANUAL_HERE,
                gpsQualitySummary = null,
                demQualitySummary = null,
            )
        }
    }

    override suspend fun applyMslCalibration(
        referencePressureHpa: Double,
        sourceKind: MslSourceKind,
        sourceDetail: String?,
    ) {
        calibrationStore.setSeaLevel(
            referencePressureHpa = referencePressureHpa,
            sourceKind = sourceKind,
            sourceDetail = sourceDetail,
            bumpFilterVersion = true,
        )
    }

    override suspend fun fetchSuggestedMslOpenMeteo(latitude: Double, longitude: Double): Result<Double> {
        val remote = barometricRemote ?: return Result.failure(IllegalStateException("Сеть недоступна"))
        return remote.fetchOpenMeteoPressureMslHpa(latitude, longitude)
    }

    override suspend fun fetchSuggestedMslMetar(icao: String): Result<Double> {
        val remote = barometricRemote ?: return Result.failure(IllegalStateException("Сеть недоступна"))
        return remote.fetchMetarPressureMslHpa(icao)
    }

    override fun peekLastFilteredPressureHpa(): Double? = lastFilteredPressureHpa.get()

    override suspend fun resetAglCalibration() {
        cancelAglDemAlignment()
        when (calibrationStore.calibration.first()) {
            is CalibrationState.ObjectBase -> calibrationStore.clear()
            else -> { /* no-op */ }
        }
    }

    override suspend fun startAglDemMetNoAlignment(
        latitude: Double,
        longitude: Double,
        maxHpaPerHour: Double,
        gpsQualitySummary: String?,
    ): Result<Unit> {
        val remote = barometricRemote ?: return Result.failure(IllegalStateException("BarometricRemoteDataSource missing"))
        val pair = remote.fetchMetNoPressureAndDemElevationM(latitude, longitude).getOrElse { return Result.failure(it) }
        val (_, demM) = pair
        val pStation = lastFilteredPressureHpa.get() ?: return Result.failure(IllegalStateException("No pressure sample"))
        val targetZero = try {
            referencePressureForRelativeAltitudeMeters(demM, pStation)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        aglTargetZeroHpa.set(targetZero)
        cancelAglDemAlignment()
        val demQ = "DEM Open-Meteo ~30m"
        calibrationStore.setObjectBase(
            zeroPressureHpa = pStation,
            methodKind = AglMethodKind.DEM_MET_NO,
            gpsQualitySummary = gpsQualitySummary,
            demQualitySummary = demQ,
        )
        aglNudgeJob = scope.launch {
            while (isActive) {
                delay(10_000L)
                val tgt = aglTargetZeroHpa.get() ?: break
                val cal = calibrationStore.calibration.first()
                if (cal !is CalibrationState.ObjectBase) break
                val cur = cal.zeroPressureHpa
                val diff = tgt - cur
                if (abs(diff) < 0.02) break
                val step = maxHpaPerHour / 3600.0 * 10.0
                val d = diff.coerceIn(-step, step)
                calibrationStore.setObjectBase(
                    zeroPressureHpa = cur + d,
                    methodKind = AglMethodKind.DEM_MET_NO,
                    gpsQualitySummary = gpsQualitySummary ?: cal.gpsQualitySummary,
                    demQualitySummary = demQ,
                )
            }
        }
        return Result.success(Unit)
    }

    override fun cancelAglDemAlignment() {
        aglNudgeJob?.cancel()
        aglNudgeJob = null
        aglTargetZeroHpa.set(null)
    }

    override fun notifyRaCalibrationApplied(newHcalibMeters: Double) {
        // Published via an atomic slot so the reset happens on the RA pipeline thread
        // (next combine emission), avoiding cross-thread writes to the non-atomic
        // Kalman/burst/noise state that live inside the RA critical section.
        ropeCalibrationResetAnchor.set(newHcalibMeters)
    }

    private fun resetEcoAggregation() = synchronized(writeLock) {
        ecoAggStartMs = 0L
        ecoAggCount = 0
        ecoAggPressureSum = 0.0
        ecoAggFilteredPressureSum = 0.0
        ecoAggMinPressure = Double.POSITIVE_INFINITY
        ecoAggMaxPressure = Double.NEGATIVE_INFINITY
    }

    private fun resetAltTracking() = synchronized(writeLock) {
        altLastWriteMs = 0L
        altLastPressure = null
    }

    private fun aggregateEcoSample(entity: RawDataEntity, periodMs: Long): RawDataEntity? = synchronized(writeLock) {
        val boundedPeriodMs = periodMs.coerceIn(ECO_DB_PERIOD_MIN_MS, ECO_DB_PERIOD_MAX_MS)
        if (ecoAggCount == 0) {
            ecoAggStartMs = entity.timestampMillis
        }
        ecoAggCount += 1
        ecoAggPressureSum += entity.pressureHpa
        ecoAggFilteredPressureSum += entity.filteredPressureHpa
        ecoAggMinPressure = minOf(ecoAggMinPressure, entity.filteredPressureHpa)
        ecoAggMaxPressure = maxOf(ecoAggMaxPressure, entity.filteredPressureHpa)

        val elapsed = entity.timestampMillis - ecoAggStartMs
        if (elapsed < boundedPeriodMs) return null
        val avgRaw = ecoAggPressureSum / ecoAggCount
        val avgFiltered = ecoAggFilteredPressureSum / ecoAggCount
        val aggregated = RawDataEntity(
            timestampMillis = entity.timestampMillis,
            pressureHpa = avgRaw,
            filteredPressureHpa = avgFiltered,
            altitudeMeters = 0.0,
            verticalSpeedMps = 0.0,
            shockFlag = false,
            sessionId = null,
        )
        ecoLastFlushCount = ecoAggCount
        ecoLastFlushAtMs = aggregated.timestampMillis
        resetEcoAggregation()
        ecoLastWriteMs = aggregated.timestampMillis
        ecoLastPressure = aggregated.filteredPressureHpa
        ecoLastAltitude = aggregated.altitudeMeters
        aggregated
    }

    private fun aggregateAltSample(entity: RawDataEntity): RawDataEntity? = synchronized(writeLock) {
        val now = entity.timestampMillis
        val periodOk = now - altLastWriteMs >= ALT_DB_PERIOD_MAX_MS.coerceIn(ALT_DB_PERIOD_MIN_MS, ALT_DB_PERIOD_MAX_MS)
        val pressureChanged = altLastPressure?.let { abs(entity.filteredPressureHpa - it) >= 0.03 } ?: true
        if (!periodOk && !pressureChanged) return null
        altLastWriteMs = now
        altLastPressure = entity.filteredPressureHpa
        return entity.copy(verticalSpeedMps = 0.0, shockFlag = false)
    }

    private fun maybePublishEcoAltRaStats(now: Long, mode: PowerMode) {
        if (now - devLastStatsAtMs < DEV_STATS_UPDATE_PERIOD_MS) return
        devLastStatsAtMs = now
        val modeLabel = when (mode) {
            PowerMode.ECO -> "ECO"
            PowerMode.ALT_MEDIUM -> "ALT"
            PowerMode.ROPE_ACTIVE -> "RA"
        }
        val nextEcoFlushInMs = synchronized(writeLock) {
            if (ecoAggCount == 0) 0L else (ECO_DB_PERIOD_MAX_MS - (now - ecoAggStartMs)).coerceAtLeast(0L)
        }
        DevCenterStore.updateSection(
            "Weather-only pipeline",
            buildString {
                appendLine("mode=$modeLabel")
                appendLine("uiEcoPeriodMs=$ECO_UI_UPDATE_PERIOD_MS uiAltPeriodMs=$ALT_UI_UPDATE_PERIOD_MS uiRaPeriodMs=0")
                appendLine("dbEcoWindowMs=${ECO_DB_PERIOD_MIN_MS}..${ECO_DB_PERIOD_MAX_MS}")
                appendLine("dbAltWindowMs=${ALT_DB_PERIOD_MIN_MS}..${ALT_DB_PERIOD_MAX_MS}")
                appendLine("ecoPendingSamples=$ecoAggCount nextEcoFlushInMs=$nextEcoFlushInMs")
                appendLine("ecoLastFlushCount=$ecoLastFlushCount ecoLastFlushAtMs=$ecoLastFlushAtMs")
                appendLine("altLastWriteAtMs=$altLastWriteMs")
            },
        )
    }

    private fun pushRaSlidingSample(deque: ArrayDeque<Pair<Long, Double>>, ts: Long, value: Double, windowMs: Long) {
        deque.addLast(ts to value)
        val cut = ts - windowMs
        while (deque.isNotEmpty() && deque.first().first < cut) deque.removeFirst()
    }

    private fun varianceOfSamples(samples: List<Double>): Double {
        if (samples.size < 3) return 0.0
        val mean = samples.sum() / samples.size
        return samples.sumOf { val d = it - mean; d * d } / samples.size
    }

    private fun maybePublishRaFreezeStats(now: Long, settings: AppSettings) {
        if (now - raFreezeDevLastAtMs < DEV_STATS_UPDATE_PERIOD_MS) return
        raFreezeDevLastAtMs = now
        val windowAgeMs = if (raDevWindowStartMs > 0L) (now - raDevWindowStartMs).coerceAtLeast(0L) else 0L
        DevCenterStore.updateSection(
            "RA signal gate",
            buildString {
                appendLine("strictRealtime=$raDevLastStrictRealtime")
                appendLine(
                    "zuptLinzVarMax=${String.format(Locale.US, "%.3f", settings.raZuptLinzVarMax)} " +
                        "zuptHoldMs=${settings.raZuptHoldMs} zuptMeasRV=${String.format(Locale.US, "%.4f", settings.raZuptMeasurementRV)} " +
                        "jerkRVarAlpha=${String.format(Locale.US, "%.4f", settings.raJerkRVarAlpha)}",
                )
                appendLine(
                    "Rmult shockMax=${String.format(Locale.US, "%.1f", settings.raShockRMaxMultiplier)} " +
                        "shockMod=${String.format(Locale.US, "%.1f", settings.raShockRModerateMultiplier)} " +
                        "burstMax=${String.format(Locale.US, "%.1f", settings.raBurstRMaxMultiplier)} " +
                        "burstTaper=${String.format(Locale.US, "%.1f", settings.raBurstRTaperMultiplier)}",
                )
                appendLine(
                    "pressureSpikeJumpM=${String.format(Locale.US, "%.3f", settings.raPressureSpikeJumpM)} " +
                        "pressureSpikeIgnoreMs=${settings.raPressureSpikeIgnoreMs}",
                )
                appendLine("RA_GRADIENT_CLAMP_MAX_VS_MPS=${String.format(Locale.US, "%.3f", raDevLastGradientClampMaxVsMps)}")
                appendLine("gradientClamped=$raDevLastGradientClamped rawVsMps=${String.format(Locale.US, "%.3f", raDevLastRawVsMps)}")
                appendLine("rawAltM=${String.format(Locale.US, "%.3f", raDevLastRawInputAltM)} clampedInAltM=${String.format(Locale.US, "%.3f", raDevLastClampedInputAltM)}")
                appendLine("kalmanR=${String.format(Locale.US, "%.6f", raDevLastMeasurementR)} rFixed=$raDevMeasurementRFixed")
                appendLine("windowMs=$windowAgeMs clampHits=$raDevWindowClampHits tapSuppressHits=$raDevWindowTapSuppressHits maxRawVsAbs=${String.format(Locale.US, "%.3f", raDevWindowMaxRawVsAbs)}")
                appendLine("shockStreak=$raDevLastShockStreak")
                appendLine("burstCooldownRemainMs=${(ropeBurstRecoverCooldownUntilMs - now).coerceAtLeast(0L)}")
                appendLine("burstActive=$raDevLastBurstActive burstHits15=$raDevLastBurstHits burstSamples=$raDevWindowBurstSamples")
                appendLine("stuckBurst=$raDevLastStuckBurst burstDurMs=$raDevLastBurstDurMs")
                appendLine("healerActive=$raDevLastHealerActive quietStreak=$raDevLastQuietStreak healerTicks=$raDevWindowHealerTicks")
                appendLine(
                    "jerkVar=${String.format(Locale.US, "%.6f", raDevLastJerkVar)} " +
                        "linZVar=${String.format(Locale.US, "%.6f", raDevLastLinZVar)} " +
                        "zuptActive=$raDevLastZuptActive zuptQuietMs=$ropeZuptQuietMs",
                )
            },
        )
        if (windowAgeMs >= 15_000L) {
            raDevWindowStartMs = now
            raDevWindowClampHits = 0
            raDevWindowTapSuppressHits = 0
            raDevWindowMaxRawVsAbs = 0.0
            raDevWindowBurstSamples = 0
            raDevWindowHealerTicks = 0
        }
    }

    private fun referencePressureHpa(cal: CalibrationState): Double? = when (cal) {
        CalibrationState.Uncalibrated -> null
        is CalibrationState.SeaLevel -> cal.referencePressureHpa
        is CalibrationState.ObjectBase -> cal.zeroPressureHpa
    }
}

internal data class GradientClampResult(
    val clampedAltitudeMeters: Double,
    val rawVerticalSpeedMps: Double,
    val wasClamped: Boolean,
)

internal fun applyGradientClamp(
    prevAltitudeMeters: Double?,
    prevTimestampMillis: Long?,
    currentAltitudeMeters: Double,
    currentTimestampMillis: Long,
    maxAbsVsMps: Double,
    strictRealtimeEnabled: Boolean,
): GradientClampResult {
    if (prevAltitudeMeters == null || prevTimestampMillis == null) {
        return GradientClampResult(
            clampedAltitudeMeters = currentAltitudeMeters,
            rawVerticalSpeedMps = 0.0,
            wasClamped = false,
        )
    }
    // Protect from unrealistically tiny dt (timestamp jitter/coalescing),
    // otherwise even small altitude deltas explode into huge raw |vs|.
    val gradDtSec = ((currentTimestampMillis - prevTimestampMillis) / 1000.0).coerceAtLeast(0.02)
    val rawVsMps = (currentAltitudeMeters - prevAltitudeMeters) / gradDtSec
    if (strictRealtimeEnabled || kotlin.math.abs(rawVsMps) <= maxAbsVsMps) {
        return GradientClampResult(
            clampedAltitudeMeters = currentAltitudeMeters,
            rawVerticalSpeedMps = rawVsMps,
            wasClamped = false,
        )
    }
    val clampedAltitude = prevAltitudeMeters + rawVsMps.coerceIn(-maxAbsVsMps, maxAbsVsMps) * gradDtSec
    return GradientClampResult(
        clampedAltitudeMeters = clampedAltitude,
        rawVerticalSpeedMps = rawVsMps,
        wasClamped = true,
    )
}

internal data class RopeFreezeDecision(
    val freezeTriggered: Boolean,
    val freezeUntilMillis: Long,
    val freezeStartedAtMillis: Long,
    val shouldBypassOutputByFreeze: Boolean,
    val shouldForceUnfreezeByWatchdog: Boolean,
    val ropeShockStreak: Int,
    val shockSpike: Boolean,
)

internal fun decideRopeFreezeGate(
    ts: Long,
    rawAltitudeMeters: Double,
    rawVerticalSpeedMps: Double,
    kalmanHeightMetersOrRaw: Double,
    kalmanVerticalSpeedMpsOrZero: Double,
    shockContaminated: Boolean,
    prevShockStreak: Int,
    prevFreezeUntilMillis: Long,
    prevFreezeStartedAtMillis: Long,
    frozenAltOrRaw: Double,
    spikeVsThresholdMps: Double,
    stationaryVsThresholdMps: Double,
    shockFreezeMs: Long,
    strictRealtimeEnabled: Boolean,
): RopeFreezeDecision {
    val innovationAbs = kotlin.math.abs(rawAltitudeMeters - kalmanHeightMetersOrRaw)
    val nearStationaryByKalman = kotlin.math.abs(kalmanVerticalSpeedMpsOrZero) <= stationaryVsThresholdMps * 2.0
    val vsSpikeLikeTap = kotlin.math.abs(rawVerticalSpeedMps) >= spikeVsThresholdMps &&
        innovationAbs >= 0.35 &&
        nearStationaryByKalman
    val shockStreak = if (shockContaminated) {
        (prevShockStreak + 1).coerceAtMost(2000)
    } else {
        0
    }
    val contaminatedTapLike =
        shockContaminated &&
            shockStreak <= 2 &&
            innovationAbs >= 0.28 &&
            nearStationaryByKalman
    val shockSpike = contaminatedTapLike || vsSpikeLikeTap

    var freezeUntil = prevFreezeUntilMillis
    var freezeStartedAt = prevFreezeStartedAtMillis
    var freezeTriggered = false
    if (shockSpike && !strictRealtimeEnabled) {
        // Do not keep extending freeze on every noisy sample, otherwise RA can become static.
        if (ts >= freezeUntil - 120L) {
            freezeUntil = ts + shockFreezeMs
            freezeStartedAt = ts
            freezeTriggered = true
        }
    }

    val freezeHeldMs = if (freezeStartedAt > 0L) ts - freezeStartedAt else 0L
    val freezeMaxMs = shockFreezeMs.coerceAtLeast(200L) * 3L
    val realMovementBreak =
        kotlin.math.abs(rawAltitudeMeters - frozenAltOrRaw) >= 0.55 ||
            kotlin.math.abs(rawVerticalSpeedMps) >= (spikeVsThresholdMps * 0.5)
    val shouldForceUnfreezeByWatchdog =
        !strictRealtimeEnabled &&
            ts < freezeUntil &&
            freezeHeldMs >= freezeMaxMs &&
            realMovementBreak
    if (shouldForceUnfreezeByWatchdog) {
        freezeUntil = 0L
        freezeStartedAt = 0L
    }
    val shouldBypassOutputByFreeze = !strictRealtimeEnabled && ts < freezeUntil

    return RopeFreezeDecision(
        freezeTriggered = freezeTriggered,
        freezeUntilMillis = freezeUntil,
        freezeStartedAtMillis = freezeStartedAt,
        shouldBypassOutputByFreeze = shouldBypassOutputByFreeze,
        shouldForceUnfreezeByWatchdog = shouldForceUnfreezeByWatchdog,
        ropeShockStreak = shockStreak,
        shockSpike = shockSpike,
    )
}
