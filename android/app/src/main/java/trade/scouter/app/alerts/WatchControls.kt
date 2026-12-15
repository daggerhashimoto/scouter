package trade.scouter.app.alerts

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import trade.scouter.app.BuildConfig
import trade.scouter.app.scouterApp
import trade.scouter.app.ui.theme.ScouterTheme
import java.io.IOException

/** Activity-owned permission UI shared by the result, Spotted and Settings. */
internal class WatchControls(
    val alerts: List<PriceAlert>,
    val enabled: Boolean,
    val manage: (PriceAlert) -> Unit,
    val enable: () -> Unit,
) {
    fun saved(mint: String) = alerts.firstOrNull { it.mint == mint }

    fun label(mint: String) = when {
        saved(mint) == null -> "Watch ±10%"
        enabled -> "Watching ±10%"
        else -> "Saved · alerts paused"
    }

    fun open(mint: String, symbol: String?, price: Double?) {
        val existing = saved(mint)
        if (existing != null) manage(existing)
        else if (price != null && price.isFinite() && price > 0) {
            manage(PriceAlert(mint, symbol, price, createdAtMillis = System.currentTimeMillis()))
        }
    }
}

internal val LocalWatches = compositionLocalOf<WatchControls?> { null }

@Composable
internal fun ComponentActivity.ScouterSession(content: @Composable () -> Unit) {
    ScouterTheme {
        if (BuildConfig.HAS_SCANNER) content() else StandardWatchHost(content)
    }
}

@Composable
private fun ComponentActivity.StandardWatchHost(content: @Composable () -> Unit) {
    val app = scouterApp
    val watches by app.alerts.alerts.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<PriceAlert?>(null) }
    var enabled by remember { mutableStateOf(PriceAlertJobService.notificationsAllowed(app)) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { enabled = PriceAlertJobService.notificationsAllowed(app) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enabled = PriceAlertJobService.notificationsAllowed(app)
    }

    fun enable() {
        val notification = Manifest.permission.POST_NOTIFICATIONS
        val channel = PriceAlertJobService.CHANNEL_ID
        val prefs = app.getSharedPreferences(channel, Context.MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(notification) != PackageManager.PERMISSION_GRANTED &&
            (!prefs.getBoolean("asked", false) || shouldShowRequestPermissionRationale(notification))
        ) {
            prefs.edit { putBoolean("asked", true) }
            request.launch(notification)
            return
        }
        val manager = getSystemService(NotificationManager::class.java)
        val channelOff = manager?.areNotificationsEnabled() == true &&
            manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE
        val settings = if (channelOff) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS
        startActivity(Intent(settings).putExtra(Settings.EXTRA_APP_PACKAGE, packageName).apply {
            if (channelOff) putExtra(Settings.EXTRA_CHANNEL_ID, channel)
        })
    }

    val controls = WatchControls(watches, enabled, manage = { selected = it; error = null }, enable = ::enable)
    CompositionLocalProvider(LocalWatches provides controls, content = content)
    val target = selected ?: return
    val saved = controls.saved(target.mint)

    fun update(remove: Boolean, notify: Boolean) {
        if (busy) return
        busy = true
        error = null
        app.scope.launch {
            try {
                if (remove) app.alerts.remove(target.mint)
                else if (!app.alerts.save(target)) {
                    error = "Watch list full. Stop a watch in Spotted first."
                    return@launch
                }
                PriceAlertJobService.syncSchedule(app, app.alerts.alerts.value.size)
                if (notify && !enabled) {
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) enable()
                } else selected = null
            } catch (_: IOException) {
                error = "Couldn’t update this watch. Try again."
            } finally {
                busy = false
            }
        }
    }

    WatchDialog(
        saved ?: target, saved != null, enabled, watches.size >= MAX_ALERTS, busy, error,
        save = { notify -> if (saved != null) enable() else update(false, notify) },
        stop = { update(true, false) }, dismiss = { if (!busy) selected = null },
    )
}
