package com.barra.app

import android.app.Application
import com.barra.app.logging.AppLogging
import com.barra.app.logging.TimberDiagnosticLogger
import com.barra.core.datastore.DataStoreCalibrationStore
import com.barra.core.datastore.DataStoreRopeBuildingRepository
import com.barra.core.datastore.DataStoreSettingsRepository
import com.barra.core.database.BarRaDatabase
import com.barra.core.database.RawDataWriteBuffer
import com.barra.core.database.RoomDiagnosticLogRepository
import com.barra.core.database.RoomChartAggregatesRepository
import com.barra.core.database.RoomLogRepository
import com.barra.core.database.RoomRopeBuildingCatalogRepository
import com.barra.core.database.RoomRopeHistoryRepository
import com.barra.core.database.RoomRopeWorkSessionRepository
import com.barra.core.model.BarometerRepository
import com.barra.core.model.ChartAggregatesRepository
import com.barra.core.model.DiagnosticLogRepository
import com.barra.core.model.LogRepository
import com.barra.core.model.DefaultMotionActivityGate
import com.barra.core.model.MotionActivityGate
import com.barra.core.model.MotionDataSource
import com.barra.core.model.PowerModeController
import com.barra.core.model.RopeBuildingCatalogRepository
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.RopeHistoryRepository
import com.barra.core.model.RopeWorkSessionRepository
import com.barra.core.model.RopeSessionController
import com.barra.core.model.SettingsRepository
import com.barra.core.repository.DefaultBarometerRepository
import com.barra.core.repository.DefaultPowerModeController
import com.barra.core.repository.DefaultPressureFilter
import com.barra.core.repository.MutableRopeSessionController
import com.barra.core.repository.SystemStateMonitor
import com.barra.core.sensor.AndroidBarometerDataSource
import com.barra.core.sensor.AndroidMotionDataSource
import com.barra.network.createBarometricRemoteDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Process-wide sensor + DB pipeline. Started when the UI or the recording foreground service needs it.
 */
class BarRaAppGraph internal constructor(
    app: Application,
) {
    val database: BarRaDatabase = BarRaDatabase.create(app)

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(app)
    val rawDataWriteBuffer: RawDataWriteBuffer = RawDataWriteBuffer(database.rawDataDao())
    val ropeSessionController: RopeSessionController =
        MutableRopeSessionController(rawDataWriteBuffer, database.ropeWorkSessionDao())
    val powerModeController: PowerModeController =
        DefaultPowerModeController(
            scope = repositoryScope,
            settingsRepository = settingsRepository,
            ropeSessionController = ropeSessionController,
        )
    private val pollingModeFlow = powerModeController.effectivePollingMode
        .distinctUntilChanged()

    val barometerDataSource: AndroidBarometerDataSource =
        AndroidBarometerDataSource(app, pollingModeFlow)
    val motionActivityGate: MotionActivityGate = DefaultMotionActivityGate()
    val motionDataSource: AndroidMotionDataSource =
        AndroidMotionDataSource(app, pollingModeFlow, motionActivityGate.active)

    private val calibrationStore = DataStoreCalibrationStore(app)
    private val pressureFilter = DefaultPressureFilter()

    private val barometricRemote = createBarometricRemoteDataSource()

    val barometerRepository: BarometerRepository = DefaultBarometerRepository(
        scope = repositoryScope,
        barometerDataSource = barometerDataSource,
        motionDataSource = motionDataSource,
        settingsRepository = settingsRepository,
        powerModeController = powerModeController,
        pressureFilter = pressureFilter,
        calibrationStore = calibrationStore,
        rawDataWriteBuffer = rawDataWriteBuffer,
        ropeSessionController = ropeSessionController,
        barometricRemote = barometricRemote,
        motionActivityGate = motionActivityGate,
    )

    val ropeBuildingRepository: RopeBuildingRepository =
        DataStoreRopeBuildingRepository(app, repositoryScope)

    val ropeBuildingCatalogRepository: RopeBuildingCatalogRepository =
        RoomRopeBuildingCatalogRepository(database)

    val diagnosticLogRepository: DiagnosticLogRepository =
        RoomDiagnosticLogRepository(database)

    private val systemStateMonitor = SystemStateMonitor(
        scope = repositoryScope,
        logger = TimberDiagnosticLogger(),
        powerModeController = powerModeController,
        barometerRepository = barometerRepository,
        settingsRepository = settingsRepository,
    )

    init {
        repositoryScope.launch(Dispatchers.IO) {
            ropeBuildingRepository.migrateFromLegacySharedPreferencesIfNeeded()
            val fromLib = ropeBuildingRepository.loadAllLibraryProfiles()
            val current = ropeBuildingRepository.profile.value
            val merged = buildList {
                addAll(fromLib)
                if (current.name.isNotBlank() &&
                    fromLib.none { it.name.trim() == current.name.trim() }
                ) {
                    add(current)
                }
            }
            ropeBuildingCatalogRepository.importLegacyProfilesIfEmpty(merged)
        }
    }

    val logRepository: LogRepository = RoomLogRepository(database, app)
    val ropeHistoryRepository: RopeHistoryRepository = RoomRopeHistoryRepository(database)

    val ropeWorkSessionRepository: RopeWorkSessionRepository =
        RoomRopeWorkSessionRepository(database)
    val chartAggregatesRepository: ChartAggregatesRepository =
        RoomChartAggregatesRepository(database)

    init {
        AppLogging.setSink { entry ->
            repositoryScope.launch(Dispatchers.IO) {
                diagnosticLogRepository.insert(entry)
            }
        }
        systemStateMonitor.start()
    }

    fun shutdown() {
        systemStateMonitor.stop()
        barometerRepository.cancelAglDemAlignment()
        repositoryScope.cancel()
        barometricRemote.close()
    }
}

class AppGraphHolder(private val app: Application) {
    private val lock = Any()
    private var refCount = 0
    private var graph: BarRaAppGraph? = null

    fun acquire() {
        synchronized(lock) {
            if (refCount++ == 0) {
                graph = BarRaAppGraph(app)
            }
        }
    }

    fun release() {
        synchronized(lock) {
            if (--refCount == 0) {
                graph?.shutdown()
                graph = null
            }
        }
    }

    fun requireGraph(): BarRaAppGraph = synchronized(lock) {
        graph ?: error("BarRa graph not started")
    }

    /**
     * Returns the live graph if it is currently acquired, or `null` otherwise.
     * Safe for background consumers (e.g. [com.barra.app.maintenance.MaintenanceWorker])
     * that must not pin the graph just to peek at long-lived singletons.
     */
    fun peekGraph(): BarRaAppGraph? = synchronized(lock) { graph }
}
