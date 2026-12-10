package trade.scouter.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import trade.scouter.app.BuildConfig
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.ScreenColumn
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.theme.Mono
import trade.scouter.app.ui.theme.TextMuted

/** [onOpenLab] is null in release builds, which hides the Lab entry. */
@Composable
fun SettingsScreen(
    scanEnabled: Boolean,
    onScanEnabledChange: (Boolean) -> Unit,
    onOpenLab: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ScreenColumn("Settings", modifier) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Scan Telegram and X", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Matching runs on this phone. Chat text is never stored or uploaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                }
                Switch(checked = scanEnabled, onCheckedChange = onScanEnabledChange)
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
