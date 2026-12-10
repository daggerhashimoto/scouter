package trade.scouter.app.ui.sandbox

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.ScreenColumn
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.theme.TextMuted

/** Placeholder: the mock Telegram chat and X feed arrive in Slice 2. */
@Composable
fun SandboxScreen(onScout: (query: String) -> Unit, modifier: Modifier = Modifier) {
    ScreenColumn("Sandbox", modifier) {
        Text(
            "A mock Telegram chat and X feed land here next, so you can try Scouter without granting any permission.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )
        GlassCard {
            SectionLabel("degen chat · just now")
            Text("gm. \$BONK holding up better than expected", Modifier.padding(vertical = 12.dp))
            OutlinedButton(onClick = { onScout(SAMPLE_QUERY) }) { Text("Scout $SAMPLE_QUERY") }
        }
    }
}

private const val SAMPLE_QUERY = "\$BONK"
