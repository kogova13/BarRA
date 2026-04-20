package com.barra.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.barra.core.model.PowerMode
import com.barra.core.model.PowerModeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the [BarRaAppGraph] acquired while the user records in the background (sensors + DB pipeline).
 */
class RecordingForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var powerStateCollectorJob: Job? = null
    private var notificationTickerJob: Job? = null
    private var latestPowerState: PowerModeState? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        (application as BarRaApplication).graphHolder.acquire()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRecordingAndShutdown()
            return START_NOT_STICKY
        }

        createChannelIfNeeded()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        startNotificationUpdates()
        (application as BarRaApplication).setForegroundRecordingActive(true)
        return START_STICKY
    }

    override fun onDestroy() {
        powerStateCollectorJob?.cancel()
        notificationTickerJob?.cancel()
        serviceScope.cancel()
        (application as BarRaApplication).setForegroundRecordingActive(false)
        (application as BarRaApplication).graphHolder.release()
        super.onDestroy()
    }

    private fun stopRecordingAndShutdown() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.recording_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.recording_notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    private fun startNotificationUpdates() {
        if (powerStateCollectorJob != null) return
        val graph = (application as BarRaApplication).graphHolder.requireGraph()
        val controller = graph.powerModeController

        // Single collector owns both notification updates and the RA/confirmation countdown
        // ticker. Ticker runs only while we actually need to update the countdown, so we
        // don't wake the service 1 Hz in ECO/ALT.
        powerStateCollectorJob = serviceScope.launch {
            controller.state.collectLatest { state ->
                latestPowerState = state
                updateNotification(state)
                val needsTicker = state.currentMode == PowerMode.ROPE_ACTIVE ||
                    state.awaitingUserConfirmation
                notificationTickerJob?.cancel()
                notificationTickerJob = if (needsTicker) {
                    serviceScope.launch {
                        while (true) {
                            delay(NOTIFICATION_TICK_MS)
                            val s = latestPowerState ?: controller.state.value
                            val stillNeeds = s.currentMode == PowerMode.ROPE_ACTIVE ||
                                s.awaitingUserConfirmation
                            if (!stillNeeds) break
                            updateNotification(s)
                        }
                    }
                } else {
                    null
                }
            }
        }
    }

    private fun updateNotification(state: PowerModeState) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun buildNotification(state: PowerModeState = latestPowerState ?: defaultPowerState()): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, RecordingForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val modeLabel = when (state.currentMode) {
            PowerMode.ECO -> getString(R.string.recording_notification_mode_eco)
            PowerMode.ALT_MEDIUM -> getString(R.string.recording_notification_mode_alt)
            PowerMode.ROPE_ACTIVE -> getString(R.string.recording_notification_mode_ra)
        }
        val contentText = when (state.currentMode) {
            PowerMode.ROPE_ACTIVE -> {
                val countdownMillis = if (state.awaitingUserConfirmation) {
                    state.confirmationDeadlineAtMillis?.minus(System.currentTimeMillis()) ?: 0L
                } else {
                    state.ropeSessionRemainingMillis
                        ?: state.expiresAtMillis?.minus(System.currentTimeMillis())
                        ?: 0L
                }.coerceAtLeast(0L)
                val formatted = formatCountdown(countdownMillis)
                if (state.awaitingUserConfirmation) {
                    getString(R.string.recording_notification_text_ra_confirmation, formatted)
                } else {
                    getString(R.string.recording_notification_text_ra_timer, formatted)
                }
            }
            else -> getString(R.string.recording_notification_text_mode, modeLabel)
        }

        val expandedText = expandedNotificationBody(state)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.recording_notification_title_mode, modeLabel))
            .setContentText(contentText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(expandedText),
            )
            .setSmallIcon(smallIconFor(state.currentMode))
            .setColor(modeAccentColor(state.currentMode))
            // Neutral card background in the shade; status is a thin accent (icon / title tint), not a full red/green fill.
            .setColorized(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.recording_notification_stop),
                stop,
            )
            .setOngoing(true)
            .build()
    }

    /**
     * Full text shown when the user expands the notification in the shade; collapsed title/line stay short.
     */
    private fun expandedNotificationBody(state: PowerModeState): String {
        return when (state.currentMode) {
            PowerMode.ECO -> getString(R.string.recording_notification_big_eco)
            PowerMode.ALT_MEDIUM -> getString(R.string.recording_notification_big_alt)
            PowerMode.ROPE_ACTIVE -> {
                val countdownMillis = if (state.awaitingUserConfirmation) {
                    state.confirmationDeadlineAtMillis?.minus(System.currentTimeMillis()) ?: 0L
                } else {
                    state.ropeSessionRemainingMillis
                        ?: state.expiresAtMillis?.minus(System.currentTimeMillis())
                        ?: 0L
                }.coerceAtLeast(0L)
                val formatted = formatCountdown(countdownMillis)
                if (state.awaitingUserConfirmation) {
                    getString(R.string.recording_notification_big_ra_confirmation, formatted)
                } else {
                    getString(R.string.recording_notification_big_ra_timer, formatted)
                }
            }
        }
    }

    private fun formatCountdown(millis: Long): String {
        val totalSec = millis / 1000L
        val minutes = totalSec / 60L
        val seconds = totalSec % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    private fun defaultPowerState(): PowerModeState = PowerModeState(
        currentMode = PowerMode.ECO,
        enteredAtMillis = System.currentTimeMillis(),
    )

    private fun smallIconFor(mode: PowerMode): Int = when (mode) {
        PowerMode.ECO -> R.drawable.ic_stat_ra_eco
        PowerMode.ALT_MEDIUM -> R.drawable.ic_stat_ra_alt
        PowerMode.ROPE_ACTIVE -> R.drawable.ic_stat_ra_active
    }

    /** Semantic accent for collapsed title / icon ring — matches [BarRaRef] (see `colors.xml`). */
    private fun modeAccentColor(mode: PowerMode): Int = when (mode) {
        PowerMode.ECO -> ContextCompat.getColor(this, R.color.semantic_success)
        PowerMode.ALT_MEDIUM -> ContextCompat.getColor(this, R.color.semantic_secondary)
        PowerMode.ROPE_ACTIVE -> ContextCompat.getColor(this, R.color.semantic_error)
    }

    companion object {
        const val CHANNEL_ID = "barra_background_recording"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.barra.app.action.STOP_RECORDING"

        // Foreground-service notification refresh cadence while RA/confirmation countdown is
        // active. 5s keeps the MM:SS countdown responsive enough while cutting NotificationManager
        // IPC traffic 5× vs. the previous 1s tick. Non-RA modes do not run this ticker at all.
        private const val NOTIFICATION_TICK_MS: Long = 5_000L

        fun start(context: Context) {
            val intent = Intent(context, RecordingForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RecordingForegroundService::class.java))
        }
    }
}
