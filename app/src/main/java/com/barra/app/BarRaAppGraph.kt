package com.barra.app

import android.app.Application
import com.barra.core.datastore.DataStoreCalibrationStore
import com.barra.core.datastore.DataStoreRopeBuildingRepository
import com.barra.core.datastore.DataStoreSettingsRepository
import com.barra.core.database.BarRaDatabase
import com.barra.core.database.RawDataWriteBuffer
import com.barra.core.database.RoomChartAggregatesRepository
import com.barra.core.database.RoomLogRepository
import com.barra.core.database.RoomRopeHistoryRepository
import com.barra.core.model.BarometerRepository
import com.barra.core.model.ChartAggregatesRepository
import com.barra.core.model.LogRepository
import com.barra.core.model.MotionDataSource
import com.barra.core.model.RopeBuildingRepository
import com.barra.core.model.RopeHistoryRepository
import com.barra.core.model.RopeSessionController
import com.barra.core.model.SettingsRepository
import com.barra.core.repository.DefaultBarometerRepository
import com.barra.core.repository.DefaultPressureFilter
import com.barra.core.repository.MutableRopeSessionController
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
    private val pollingModeFlow = settingsRepository.settings
        .map { it.pollingMode }
        .distinctUntilChanged()

    val barometerDataSource: AndroidBarometerDataSource =
        AndroidBarometerDataSource(app, pollingModeFlow)
    val motionDataSource: AndroidMotionDataSource =
        AndroidMotionDataSource(app, pollingModeFlow)

    val rawDataWriteBuffer: RawDataWriteBuffer = RawDataWriteBuffer(database.rawDataDao())
    val ropeSessionController: RopeSessionController =
        MutableRopeSessionController(rawDataWriteBuffer)

    private val calibrationStore = DataStoreCalibrationStore(app)
    private val pressureFilter = DefaultPressureFilter()

    private val barometricRemote = createBarometricRemoteDataSource()

    val barometerRepository: BarometerRepository = DefaultBarometerRepository(
        scope = repositoryScope,
        barometerDataSource = barometerDataSource,
        motionDataSource = motionDataSource,
        settingsRepository = settingsRepository,
        pressureFilter = pressureFilter,
        calibrationStore = calibrationStore,
        rawDataWriteBuffer = rawDataWriteBuffer,
        ropeSessionController = ropeSessionController,
        barometricRemote = barometricRemote,
    )

    val ropeBuildingRepository: RopeBuildingRepository =
        DataStoreRopeBuildingRepository(app, repositoryScope).also { repo ->
            repositoryScope.launch(Dispatchers.IO) {
                repo.migrateFromLegacySharedPreferencesIfNeeded()
            }
        }

    val logRepository: LogRepository = RoomLogRepository(database, app)
    val ropeHistoryRepository: RopeHistoryRepository = RoomRopeHistoryRepository(database)
    val chartAggregatesRepository: ChartAggregatesRepository =
        RoomChartAggregatesRepository(database)

    fun shutdown() {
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
}
