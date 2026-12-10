package trade.scouter.app.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.scanner.Detected
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Mono
import trade.scouter.app.ui.theme.Numeric
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted

/** Sheet body. Intel is a placeholder until the Worker's `/v1/token` route lands. */
@Composable
fun SheetContent(request: SheetRequest) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header(request)
        if (request.token == null) {
            Text(
                "No \$TICKER or mint address found. Share a message that contains one.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
            )
        } else {
            IntelPlaceholder()
        }
    }
}

@Composable
private fun Header(request: SheetRequest) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (val token = request.token) {
            is Detected.Cashtag -> Text("$" + token.symbol, style = MaterialTheme.typography.titleLarge)
            is Detected.Mint -> {
                Text(token.address.shortAddress(), style = MaterialTheme.typography.titleLarge)
                Text(token.address, style = Mono, color = TextMuted)
            }
            null -> Text("Nothing to scout", style = MaterialTheme.typography.titleLarge)
        }
        Text("via ${sourceLabel(request.source)}", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
    }
}

@Composable
private fun IntelPlaceholder() {
    GlassCard {
        SectionLabel("Market")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("Price", "—")
            Stat("24h", "—")
            Stat("Liquidity", "—")
        }
        Text(
            "Scouter check: pending",
            modifier = Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )
        CoinGeckoAttribution(Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = Numeric)
    }
}

private fun sourceLabel(source: String) = when (source) {
    "org.telegram.messenger", "org.telegram.messenger.web" -> "Telegram"
    "com.twitter.android" -> "X"
    SheetRequest.SOURCE_SANDBOX -> "Sandbox"
    SheetRequest.SOURCE_SHARE -> "Share sheet"
    SheetRequest.SOURCE_SEARCH -> "Search"
    else -> source
}

@Preview
@Composable
private fun SheetContentPreview() {
    ScouterTheme { SheetContent(SheetRequest(Detected.Cashtag("BONK"), "org.telegram.messenger")) }
}
