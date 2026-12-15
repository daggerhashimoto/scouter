package trade.scouter.app.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import trade.scouter.app.BuildConfig
import trade.scouter.app.R
import trade.scouter.app.data.priceBatches
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.signedPercent
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.shortAddress

/**
 * Periodic phone-native background job that polls CoinGecko batch prices (`/v1/prices`) for tokens
 * the user is watching and posts one-tap notifications that open [SheetActivity] directly to trade.
 * Standard verifies delivery eligibility before consuming a move.
 */
class PriceAlertJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runJob: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        runJob?.cancel()
        runJob = scope.launch {
            try {
                checkAlerts(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        runJob?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 4207
        private const val INTERVAL_MS = 15 * 60 * 1000L
        internal const val CHANNEL_ID = "price_alerts"
        private val checking = Mutex()

        internal fun notificationsAllowed(context: Context): Boolean {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return false
            if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return false
            if (!manager.areNotificationsEnabled()) return false
            val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return true
            if (channel.importance == NotificationManager.IMPORTANCE_NONE) return false
            return Build.VERSION.SDK_INT < 28 || channel.group?.let { manager.getNotificationChannelGroup(it)?.isBlocked } != true
        }

        internal fun lastCheck(context: Context): Long =
            context.getSharedPreferences(CHANNEL_ID, Context.MODE_PRIVATE).getLong("checked", 0L)

        internal suspend fun checkStandard(context: Context): WatchCheck = withContext(Dispatchers.IO) {
            val app = context.scouterApp
            checking.withLock {
                val result = checkWatches(app.alerts, { notificationsAllowed(app) }, app.api::prices) { hit ->
                    try {
                        postNotification(app, hit)
                    } catch (error: RuntimeException) {
                        LabLog.error("Price notification", error)
                        false
                    }
                }
                if (result.complete) {
                    app.getSharedPreferences(CHANNEL_ID, Context.MODE_PRIVATE).edit {
                        putLong("checked", System.currentTimeMillis())
                    }
                }
                syncSchedule(app, app.alerts.alerts.value.size)
                result
            }
        }

        /** Schedules or cancels the periodic 15-minute CoinGecko price-alert job. */
        fun syncSchedule(context: Context, activeCount: Int) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (activeCount <= 0) {
                scheduler.cancel(JOB_ID)
                return
            }
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(JOB_ID, ComponentName(context, PriceAlertJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(INTERVAL_MS)
                .build()
            scheduler.schedule(info)
        }

        /** Runs an immediate alert check; returns the number of triggered alerts posted. */
        suspend fun checkAlerts(context: Context): Int {
            if (!BuildConfig.HAS_SCANNER) return checkStandard(context).posted
            val app = context.scouterApp
            val alerts = app.alerts.load()
            if (alerts.isEmpty()) {
                syncSchedule(context, 0)
                return 0
            }
            val prices = mutableMapOf<String, Double?>()
            for (batch in priceBatches(alerts.map { it.mint })) {
                try {
                    val res = app.api.prices(batch)
                    if (!res.stale) {
                        res.prices.forEach { (mint, entry) -> prices[mint] = entry.usd }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    LabLog.error("Alert price check", e)
                }
            }
            val now = System.currentTimeMillis()
            val hits = evaluateAlerts(alerts, prices, now)
            if (hits.isNotEmpty()) {
                hits.forEach { postNotification(context, it) }
                app.alerts.markNotified(hits, now)
            }
            return hits.size
        }

        private fun postNotification(context: Context, hit: TriggeredAlert): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            val nm = context.getSystemService(NotificationManager::class.java) ?: return false
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Price alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Alerts when a watched Solana token moves past your threshold"
                },
            )
            val label = hit.alert.symbol?.let { "$$it" } ?: hit.alert.mint.shortAddress()
            val move = signedPercent(hit.movePct)
            val from = hudPriceText(hit.alert.anchorPriceUsd).text
            val to = hudPriceText(hit.currentPriceUsd).text
            val open = SheetActivity.intent(context, hit.alert.mint, SheetRequest.SOURCE_SPOTTED, hud = !BuildConfig.HAS_SCANNER)
                .apply { if (!BuildConfig.HAS_SCANNER) data = android.net.Uri.fromParts("scouter-watch", hit.alert.mint, null) }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            val pending = PendingIntent.getActivity(
                context,
                hit.alert.mint.hashCode(),
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_scouter_notification)
                .setContentTitle("$label $move")
                .setContentText("Moved from $from to $to · Tap to review & swap")
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            if (BuildConfig.HAS_SCANNER) {
                nm.notify(hit.alert.mint.hashCode(), notification)
            } else {
                if (!notificationsAllowed(context)) return false
                nm.notify(hit.alert.mint, JOB_ID, notification)
            }
            return true
        }
    }
}
