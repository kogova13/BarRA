package com.barra.core.repository

import com.barra.core.database.RawDataEntity
import com.barra.core.database.RawDataWriteBuffer
import com.barra.core.math.altitudeMetersFromCalibration
import com.barra.core.math.computeTrendSummary
import com.barra.core.math.referencePressureForRelativeAltitudeMeters
import com.barra.core.model.AglMethodKind
import com.barra.core.model.AnalysisWindowHours
import com.barra.core.model.AltitudeSample
import com.barra.core.model.BaroWeatherInputLimiter
import com.barra.core.model.BarometricRemoteDataSource
import com.barra.core.model.BarometerDataSource
import com.barra.core.model.BarometerRepository
import com.barra.core.model.CalibrationState
import com.barra.core.model.CalibrationStore
import com.barra.core.model.FilteredPressureSample
import com.barra.core.model.MotionDataSource
import com.barra.core.model.MslSourceKind
import com.barra.core.model.PressureFilter
import com.barra.core.model.RopeSessionController
import com.barra.core.model.SettingsRepository
import com.barra.core.model.TrendSummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.util.concurrent.atomic.AtomicReference

class DefaultBarometerRepository(
    private val scope: CoroutineScope,
    private val barometerDataSource: BarometerDataSource,
    private val motionDataSource: MotionDataSource,
    private val settingsRepository: SettingsRepository,
    pressureFilter: PressureFilter,
    private val calibrationStore: CalibrationStore,
    private val rawDataWriteBuffer: RawDataWriteBuffer,
    private val ropeSessionController: RopeSessionController,
    private val barometricRemote: BarometricRemoteDataSource? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BarometerRepository {

    private val lastFilteredPressureHpa = AtomicReference<Double?>(null)
    private val aglTargetZeroHpa = AtomicReference<Double?>(null)
    private var aglNudgeJob: Job? = null

    private val shockFlow = settingsRepository.settings.map { it.shockThresholdMps2 }.distinctUntilChanged()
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

    private val altLock = Any()
    private var prevAlt: Pair<Long, Double>? = null

    private val altitudeShared = combine(filteredShared, calibrationState) { fp, cal ->
        val altM = altitudeMetersFromCalibration(cal, fp.pressureHpa)
        val alt = altM ?: 0.0
        val vs: Double
        synchronized(altLock) {
            val prev = prevAlt
            vs = if (prev != null) {
                val dt = (fp.timestampMillis - prev.first) / 1000.0
                if (dt > 1e-6) (alt - prev.second) / dt else 0.0
            } else {
                0.0
            }
            prevAlt = fp.timestampMillis to alt
        }
        AltitudeSample(fp.timestampMillis, alt, vs)
    }.shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    init {
        combine(filteredShared, altitudeShared, ropeSessionController.activeSessionId) { fp, alt, sessionId ->
            if (fp.timestampMillis == alt.timestampMillis) {
                RawDataEntity(
                    timestampMillis = fp.timestampMillis,
                    pressureHpa = fp.pressureHpa,
                    filteredPressureHpa = fp.pressureHpa,
                    altitudeMeters = alt.altitudeMeters,
                    verticalSpeedMps = alt.verticalSpeedMps,
                    shockFlag = fp.shockContaminated,
                    sessionId = sessionId,
                )
            } else {
                null
            }
        }
            .filterNotNull()
            .onEach { entity ->
                scope.launch(ioDispatcher) {
                    rawDataWriteBuffer.append(entity)
                }
            }
            .launchIn(scope)
    }

    override fun observeLivePressure(): Flow<FilteredPressureSample> = filteredShared

    override fun observeLiveAltitude(): Flow<AltitudeSample> = altitudeShared

    override fun observeAltitudeForRopeDisplay(): Flow<AltitudeSample> = altitudeShared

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
}
