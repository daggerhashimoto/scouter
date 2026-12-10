package trade.scouter.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted

/** Grant and toggle callbacks shared by the Home setup card and Settings. */
class SetupActions(
    val onAllowOverlay: () -> Unit = {},
    val onAllowNotifications: () -> Unit = {},
    val onOpenAccessibility: () -> Unit = {},
    val onOpenAppInfo: () -> Unit = {},
    val onPillChange: (Boolean) -> Unit = {},
    val onScanChange: (Boolean) -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** Android blocks these grants for apps installed from a download until the user unlocks them in App info. */
const val RESTRICTED_HELP = "Says \"App was denied access\"? Open App info, tap ⋮ (top right), choose Allow restricted settings, then tap Allow again."

const val SCANNER_PRIVACY_NOTE = "Chat text is read on this phone only and never stored or uploaded. Text you type is never read."

/** Home checklist: each grant with its live status and a link to fix it, then the pill switch. */
@Composable
fun SetupCard(state: SetupState, actions: SetupActions) {
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Set up the pill", Modifier.weight(1f))
            TextButton(onClick = actions.onDismiss) { Text("Hide") }
        }
        Text(
            if (state.hasScanner) {
                "Scouter spots tokens in Telegram and X. Or copy one and tap the pill."
            } else {
                "Copy a contract address or \$TICKER anywhere, then tap the pill to scout it."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Step("Display over other apps", "Lets the pill sit on the screen edge.", state.grants.overlay, "Allow", actions.onAllowOverlay)
            Step("Notifications", "Shows when the pill is on, with a Stop button.", state.grants.notifications, "Allow", actions.onAllowNotifications)
            if (state.hasScanner) {
                Step("Scan Telegram and X", SCANNER_PRIVACY_NOTE, state.grants.scanner, "Open settings", actions.onOpenAccessibility)
            }
            val needsRestricted = !state.grants.overlay || (state.hasScanner && !state.grants.scanner)
            if (needsRestricted) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(RESTRICTED_HELP, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    TextButton(onClick = actions.onOpenAppInfo) { Text("App info") }
                }
            }
            ToggleRow(
                title = "Start pill",
                body = if (state.grants.overlay) "Stays on until you stop it." else "Allow display over other apps first.",
                checked = state.pillOn,
                enabled = true,
                // Without the overlay grant, the switch takes the user to it instead of doing nothing.
                onCheckedChange = { on -> if (on && !state.grants.overlay) actions.onAllowOverlay() else actions.onPillChange(on) },
            )
        }
    }
}

@Composable
private fun Step(title: String, body: String, done: Boolean, action: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        if (done) {
            Text("✓ On", style = MaterialTheme.typography.labelLarge, color = Mint)
        } else {
            OutlinedButton(onClick = onAction) { Text(action) }
        }
    }
}

/** Title, muted body and a switch; reused by Settings. */
@Composable
fun ToggleRow(title: String, body: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Preview
@Composable
private fun SetupCardPreview() {
    ScouterTheme { SetupCard(SetupState(hasScanner = true, grants = Grants(overlay = true)), SetupActions()) }
}
