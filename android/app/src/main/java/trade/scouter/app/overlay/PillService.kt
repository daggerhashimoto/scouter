package trade.scouter.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import trade.scouter.app.MainActivity
import trade.scouter.app.R
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp

/**
 * Foreground service that hosts the edge pill in both flavors. Start it only from a visible
 * activity: Android 12+ refuses background foreground-service starts. Its notification says the
 * pill is on and has a Stop action, which also turns the persisted "Start pill" setting off.
 */
class PillService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = scouterApp
        if (intent?.action == ACTION_STOP) {
            app.overlay.stop()
            LabLog.log("PillService: stopped from the notification")
            // Persist before stopping so Android's cached-app freezer cannot drop the DataStore write.
            app.scope.launch {
                try {
                    app.settings.setPillEnabled(false)
                } finally {
                    stopSelf(startId)
                }
            }
            return START_NOT_STICKY
        }
        // startForeground first on every start path: a startForegroundService() that never reaches it crashes.
        val foreground = try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), FOREGROUND_TYPE)
            true
        } catch (e: RuntimeException) { // ForegroundServiceStartNotAllowedException and type errors
            LabLog.error("PillService startForeground", e)
            false
        }
        if (!foreground || !app.overlay.start(this)) stopSelf()
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        scouterApp.overlay.onDisplayChanged()
    }

    override fun onDestroy() {
        scouterApp.overlay.stop()
        super.onDestroy()
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Pill", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while the Scouter pill is on"
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            0,
            Intent(this, PillService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_scouter_notification)
            .setContentTitle("Scouter pill is on")
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "pill"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "trade.scouter.app.action.STOP_PILL"
        private val FOREGROUND_TYPE =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0

        /**
         * Starts the pill. Call from a visible activity. Returns false without the overlay
         * permission or when Android refuses the start.
         */
        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            return try {
                ContextCompat.startForegroundService(context, Intent(context, PillService::class.java))
                true
            } catch (e: RuntimeException) { // ForegroundServiceStartNotAllowedException (Android 12+)
                LabLog.error("PillService start", e)
                false
            }
        }

        fun stop(context: Context) {
            context.scouterApp.overlay.stop()
            context.stopService(Intent(context, PillService::class.java))
        }
    }
}
