package com.barra.app.maintenance

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow

/**
 * Lightweight API around [WorkManager] for the Stage-4 DB retention worker.
 *
 * Policy:
 *  * periodic job runs roughly daily with a 2h flex window; the system chooses
 *    a battery-friendly moment (deferred / batched with other jobs);
 *  * constrained to `battery not low` and preferring "device idle" if the
 *    target OS supports it — never on a hot/loaded device;
 *  * re-scheduling uses [ExistingPeriodicWorkPolicy.UPDATE] so changing
 *    constraints / interval is safe across app launches.
 *
 * The "Run now" path uses [OneTimeWorkRequestBuilder] with KEEP policy so
 * rapidly tapping the Dev-center button cannot spawn duplicates.
 */
internal object MaintenanceScheduler {

    private const val UNIQUE_PERIODIC_NAME = "barra_maintenance_periodic"
    private const val UNIQUE_ONESHOT_NAME = "barra_maintenance_oneshot"

    fun schedulePeriodic(context: Context) {
        // NOTE: WorkManager forbids combining `setRequiresDeviceIdle(true)` with
        // `setBackoffCriteria(...)` — it throws IllegalArgumentException at build
        // time. For a 24h periodic job exponential backoff is redundant anyway
        // (the next period will retry on its own), so we drop the backoff call
        // and keep the idle constraint, which is the battery-friendly choice.
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .setRequiresBatteryNotLow(true)
            .setRequiresDeviceIdle(true)
            .build()

        val request = PeriodicWorkRequestBuilder<MaintenanceWorker>(
            24, TimeUnit.HOURS,
            2, TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .addTag(TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PERIODIC_NAME)
    }

    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<MaintenanceWorker>()
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_ONESHOT_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun observePeriodicInfo(context: Context): Flow<List<WorkInfo>> =
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(UNIQUE_PERIODIC_NAME)

    fun observeOneShotInfo(context: Context): Flow<List<WorkInfo>> =
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(UNIQUE_ONESHOT_NAME)

    const val TAG = "barra_maintenance"
}
