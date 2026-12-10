package trade.scouter.app.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import trade.scouter.app.BuildConfig
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.ScreenColumn
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.home.SCANNER_PRIVACY_NOTE
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupState
import trade.scouter.app.ui.home.ToggleRow
import trade.scouter.app.ui.theme.Mono
import trade.scouter.app.ui.theme.TextMuted

/**
 * Switches show what is actually running: a missing Android grant turns the switch off and
 * offers the link that fixes it. [onOpenLab] is null in release builds, which hides the Lab entry.
 */
@Composable
fun SettingsScreen(
    setup: SetupState,
    actions: SetupActions,
    onOpenLab: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ScreenColumn("Settings", modifier) {
        GlassCard {
            ToggleRow(
                title = "Pill",
                body = if (setup.grants.overlay) {
                    "An edge tab over other apps. Tap it to scout a token."
                } else {
                    "Needs permission to display over other apps."
                },
                checked = setup.pillOn,
                enabled = setup.grants.overlay,
                onCheckedChange = actions.onPillChange,
            )
            if (!setup.grants.overlay) {
                OutlinedButton(onClick = actions.onAllowOverlay, Modifier.padding(top = 12.dp)) { Text("Allow") }
            }
        }
        if (setup.hasScanner) {
            GlassCard {
                ToggleRow(
                    title = "Scan Telegram and X",
                    body = if (setup.grants.scanner) SCANNER_PRIVACY_NOTE else "Off in Android settings. Turn on Scouter token scanner.",
                    checked = setup.scanOn,
                    enabled = setup.grants.scanner,
                    onCheckedChange = actions.onScanChange,
                )
                if (!setup.grants.scanner) {
                    OutlinedButton(onClick = actions.onOpenAccessibility, Modifier.padding(top = 12.dp)) { Text("Open settings") }
                }
            }
        }
        GlassCard {
            SectionLabel("About")
            Text("Version ${BuildConfig.VERSION_NAME}", Modifier.padding(top = 8.dp))
            Text(BuildConfig.SCOUTER_API_BASE_URL, Modifier.fillMaxWidth().padding(top = 4.dp), style = Mono, color = TextMuted)
        }
        onOpenLab?.let { OutlinedButton(onClick = it) { Text("Open Lab (debug)") } }
    }
}
