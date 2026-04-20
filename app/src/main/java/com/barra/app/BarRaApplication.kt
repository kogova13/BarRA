package com.barra.app

import android.app.Application
import com.barra.app.logging.AppLogging
import com.barra.app.maintenance.MaintenanceScheduler
import com.barra.core.datastore.DataStoreSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

class BarRaApplication : Application() {

    lateinit var graphHolder: AppGraphHolder
        private set

    private val _foregroundRecording = MutableStateFlow(false)
    val foregroundRecording: StateFlow<Boolean> = _foregroundRecording.asStateFlow()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    internal fun setForegroundRecordingActive(active: Boolean) {
        _foregroundRecording.value = active
    }

    override fun onCreate() {
        super.onCreate()
        AppLogging.install()
        graphHolder = AppGraphHolder(this)

        // Stage 4: Periodic DB retention. The worker is fully driven by settings,
        // so we only need to observe `maintenanceEnabled` and enqueue / cancel
        // the unique periodic work. Enqueueing is idempotent.
        val settingsRepo = DataStoreSettingsRepository(this)
        settingsRepo.settings
            .map { it.maintenanceEnabled }
            .distinctUntilChanged()
            .onEach { enabled ->
                if (enabled) {
                    MaintenanceScheduler.schedulePeriodic(this@BarRaApplication)
                } else {
                    MaintenanceScheduler.cancel(this@BarRaApplication)
                }
            }
            .launchIn(appScope)
    }
}
