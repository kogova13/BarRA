package com.barra.app.maintenance

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.barra.app.BarRaApplication
import com.barra.core.database.BarRaDatabase
import com.barra.core.database.RoomDiagnosticLogRepository
import com.barra.core.datastore.DataStoreSettingsRepository
import com.barra.core.model.DiagnosticLogRepository
import com.barra.core.model.SettingsRepository
import kotlinx.coroutines.flow.first
import timber.log.Timber

/**
 * Stage 4 — DB retention worker (no extra aggregation cascade).
 *
 * Responsibilities (all driven by [SettingsRepository] values, read once at the start):
 *  * trim `raw_data` older than `rawRetentionDays`;
 *  * trim `aggregated_data` older than `aggregatedRetentionDays` (large margin, cosmetic);
 *  * trim `diagnostic_log` older than `diagLogRetentionDays`;
 *  * run `VACUUM` at most once per `vacuumEveryDays` (0 disables VACUUM).
 *
 * The worker never pins the app graph: if the graph is already acquired (UI / FGS alive),
 * it reuses the existing database and settings repository to avoid double-opening SQLite;
 * otherwise it creates short-lived instances that are closed in `finally`.
 *
 * VACUUM is intentionally infrequent — it temporarily doubles disk usage and rewrites
 * the whole DB, so it pays for itself only after sustained delete churn. For day-to-day
 * retention the plain deletes are enough.
 */
internal class MaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext.applicationContext as? BarRaApplication
            ?: return Result.success()

        val liveGraph = app.graphHolder.peekGraph()
        val db: BarRaDatabase
        val settings: SettingsRepository
        val diag: DiagnosticLogRepository
        val ownsInstances: Boolean
        if (liveGraph != null) {
            db = liveGraph.database
            settings = liveGraph.settingsRepository
            diag = liveGraph.diagnosticLogRepository
            ownsInstances = false
        } else {
            db = BarRaDatabase.create(app)
            settings = DataStoreSettingsRepository(app)
            diag = RoomDiagnosticLogRepository(db)
            ownsInstances = true
        }

        return try {
            val snapshot = settings.settings.first()
            if (!snapshot.maintenanceEnabled) {
                Timber.i("MaintenanceWorker: disabled by settings, skipping")
                return Result.success()
            }

            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L

            val rawCutoff = now - snapshot.rawRetentionDays.coerceIn(3, 180).toLong() * dayMs
            val rawDeleted = db.rawDataDao().deleteOlderThan(rawCutoff)

            val aggCutoff = now - snapshot.aggregatedRetentionDays.coerceIn(14, 730).toLong() * dayMs
            val aggDeleted = db.aggregatedDataDao().deleteOlderThan(aggCutoff)

            val logCutoff = now - snapshot.diagLogRetentionDays.coerceIn(1, 30).toLong() * dayMs
            diag.deleteOlderThan(logCutoff)

            val vacEvery = snapshot.vacuumEveryDays.coerceIn(0, 30)
            var vacuumed = false
            if (vacEvery > 0) {
                val vacCutoff = now - vacEvery.toLong() * dayMs
                if (snapshot.lastVacuumMillis < vacCutoff) {
                    db.openHelper.writableDatabase.execSQL("VACUUM")
                    settings.setLastVacuumMillis(now)
                    vacuumed = true
                }
            }

            settings.setLastMaintenanceRunMillis(now)
            Timber.i(
                "MaintenanceWorker: rawDeleted=%d aggDeleted=%d vacuum=%s",
                rawDeleted,
                aggDeleted,
                vacuumed,
            )
            Result.success()
        } catch (t: Throwable) {
            Timber.e(t, "MaintenanceWorker failed")
            Result.retry()
        } finally {
            if (ownsInstances) {
                runCatching { db.close() }
            }
        }
    }
}
