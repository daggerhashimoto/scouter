package trade.scouter.app.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import trade.scouter.app.ui.components.GlassSurface
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

@Composable
internal fun WatchDialog(
    watch: PriceAlert,
    saved: Boolean,
    enabled: Boolean,
    full: Boolean,
    busy: Boolean,
    error: String?,
    save: (Boolean) -> Unit,
    stop: () -> Unit,
    dismiss: () -> Unit,
) {
    val name = watch.symbol ?: watch.mint.shortAddress()
    Dialog(onDismissRequest = dismiss) {
        GlassSurface {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("$name  ·  ${watch.mint.shortAddress()}", style = HudType.Label, color = IrisMint)
                val heading = when {
                    saved && !enabled -> "Alerts paused"
                    saved -> "Watching $name"
                    full -> "All $MAX_ALERTS watches in use"
                    else -> "Watch $name?"
                }
                Text(heading, style = AppType.CardTitle, color = TextPrimary)
                Text(
                    when {
                        !saved && full -> "Stop a watch in Spotted before adding this one."
                        saved && !enabled -> "This watch is saved. Turn on notifications to receive price alerts."
                        else -> "Get a notification when the price moves 10% up or down from your reference price."
                    },
                    style = AppType.Body, color = TextSecondary,
                )
                if (saved || !full) {
                    Text("Reference  ${hudPriceText(watch.anchorPriceUsd).text}", style = HudType.ValueStrong, color = TextPrimary)
                    Text("Scouter checks periodically. Each alert resets the reference price. At most one alert per hour for this token.",
                        style = HudType.Caption, color = TextSecondary)
                    if (!saved || !enabled) {
                        PrimaryCta(
                            if (enabled) "Watch $name" else if (saved) "Enable notifications" else "Watch and enable alerts",
                            { save(true) }, enabled = !busy, accent = IrisMint,
                        )
                    }
                    if (!saved && !enabled) QuietAction("Not now · Save only", { save(false) }, enabled = !busy, color = IrisMint)
                    if (saved) QuietAction("Stop watching $name", stop, enabled = !busy, color = Coral)
                }
                if (error != null) Text(error, style = HudType.Body, color = Amber)
                QuietAction(if (saved) "Done" else "Cancel", dismiss, enabled = !busy, color = TextSecondary)
            }
        }
    }
}

@Composable
internal fun ClearHistoryDialog(count: Int, dismiss: () -> Unit, clear: (stopWatches: Boolean) -> Unit) {
    val label = if (count == 1) "1 watch" else "$count watches"
    Dialog(onDismissRequest = dismiss) {
        GlassSurface {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Clear Spotted history?", style = AppType.CardTitle, color = TextPrimary)
                Text("This removes your checks and first prices from this phone. You can’t undo it.", style = AppType.Body, color = TextSecondary)
                PrimaryCta(if (count == 0) "Clear history" else "Clear history, keep $label", { clear(false) }, accent = IrisMint)
                if (count > 0) QuietAction("Clear history and stop $label", { clear(true) }, color = Coral)
                QuietAction("Cancel", dismiss, color = TextSecondary)
            }
        }
    }
}
