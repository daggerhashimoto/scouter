package trade.scouter.app.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import trade.scouter.app.ui.components.GlassSwitch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import trade.scouter.app.scouterApp
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import java.io.IOException
import java.text.DateFormat
import java.util.Date

@Composable
internal fun WatchSettings(controls: WatchControls) {
    val app = LocalContext.current.scouterApp
    val scope = rememberCoroutineScope()
    var clearing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var result by remember(controls.enabled, controls.alerts.size) { mutableStateOf<String?>(null) }
    var historyResult by remember { mutableStateOf<String?>(null) }
    var checkedAt by remember { mutableStateOf(PriceAlertJobService.lastCheck(app)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { checkedAt = PriceAlertJobService.lastCheck(app) }
    val count = controls.alerts.size
    GlassPanel {
        Text("Price alerts", style = AppType.CardTitle, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                !controls.enabled -> "Notifications paused. Your watches stay saved."
                count == 0 -> "Notifications enabled. Watch a token from its first result."
                else -> "Notifications enabled. Scouter checks for a 10% move in either direction."
            },
            style = AppType.Body, color = TextSecondary,
        )
        if (count > 0) {
            val last = if (checkedAt == 0L) "No completed check yet"
            else "Last successful check · " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(checkedAt))
            Text(last, style = HudType.Caption, color = TextSecondary)
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallGlassButton(if (controls.enabled) "Manage" else "Enable alerts", controls.enable)
            SmallGlassButton(if (checking) "Checking…" else "Check alerts", {
                checking = true
                result = null
                scope.launch {
                    try {
                        result = PriceAlertJobService.checkStandard(app).message
                        checkedAt = PriceAlertJobService.lastCheck(app)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        result = "Couldn’t check alerts. Try again."
                    } finally {
                        checking = false
                    }
                }
            }, enabled = !checking && !saving)
        }
        result?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = HudType.Label, color = IrisMint)
        }
    }
    Spacer(Modifier.height(14.dp))
    GlassPanel {
        Text("Spotted history", style = AppType.CardTitle, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text("Your checks stay on this phone. You choose whether to keep saved watches.", style = AppType.Body, color = TextSecondary)
        val showRecent by app.settings.recentOnHome.collectAsStateWithLifecycle(false)
        Row(Modifier.fillMaxWidth().toggleable(showRecent, role = Role.Switch) { enabled ->
            app.scope.launch {
                try {
                    app.settings.setRecentOnHome(enabled)
                } catch (_: IOException) {
                    historyResult = "Couldn’t update the Home shortcut."
                }
            }
        }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Show last check on Home", Modifier.weight(1f).padding(end = 8.dp), style = AppType.BodyStrong, color = TextPrimary)
            GlassSwitch(checked = showRecent, enabled = true, onCheckedChange = null)
        }
        GlassDivider()
        QuietAction("Clear Spotted", { clearing = true }, enabled = !saving && !checking, color = Coral)
        historyResult?.let { Text(it, style = HudType.Label, color = TextSecondary) }
    }
    if (clearing) ClearHistoryDialog(count, dismiss = { clearing = false }) { stop ->
        clearing = false
        saving = true
        historyResult = null
        app.scope.launch {
            try {
                app.spotted.clear()
                if (stop) {
                    app.alerts.clear()
                    PriceAlertJobService.syncSchedule(app, app.alerts.alerts.value.size)
                }
                historyResult = when {
                    stop -> "History cleared and watches stopped"
                    count == 0 -> "History cleared"
                    else -> "History cleared. Watches kept in Spotted."
                }
            } catch (_: IOException) {
                historyResult = "Couldn’t finish clearing. Review Spotted and try again."
            } finally {
                saving = false
            }
        }
    }
}
