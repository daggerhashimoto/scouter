package trade.scouter.app.ui.spotted

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.ScreenColumn
import trade.scouter.app.ui.theme.TextMuted

/** Placeholder: the Spotted log arrives in Slice 4. */
@Composable
fun SpottedScreen(modifier: Modifier = Modifier) {
    ScreenColumn("Spotted", modifier) {
        GlassCard {
            Text("Nothing spotted yet", style = MaterialTheme.typography.titleMedium)
            Text(
                "Tokens Scouter sees in Telegram and X will be listed here, with how they moved since you saw them.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
            )
        }
    }
}
