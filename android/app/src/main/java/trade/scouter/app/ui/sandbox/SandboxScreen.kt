package trade.scouter.app.ui.sandbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.query
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.ScreenColumn
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.components.formatPercent
import trade.scouter.app.ui.components.formatUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.Hairline
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextMuted

/** Mock chat and feed with tappable tokens, so the whole flow works without any grant or wallet. */
@Composable
fun SandboxScreen(onScout: (query: String) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SandboxViewModel = viewModel()
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    SandboxBody(prices, onScout, modifier)
}

@Composable
private fun SandboxBody(prices: PricesResponse?, onScout: (String) -> Unit, modifier: Modifier = Modifier) {
    ScreenColumn("Sandbox", modifier) {
        Text(
            "Made-up messages. Tap a highlighted token to scout it. One of them is a fake.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )
        MessageCard("Group chat (mock)", MOCK_CHAT, prices, onScout, chat = true)
        MessageCard("Feed (mock)", MOCK_FEED, prices, onScout, chat = false)
    }
}

@Composable
private fun MessageCard(
    title: String,
    messages: List<MockMessage>,
    prices: PricesResponse?,
    onScout: (String) -> Unit,
    chat: Boolean,
) {
    GlassCard {
        SectionLabel(title)
        messages.forEachIndexed { i, message ->
            if (i > 0 && !chat) HorizontalDivider(color = Hairline)
            MessageRow(message, prices, onScout, chat)
        }
        if (prices != null) CoinGeckoAttribution(Modifier.padding(top = 8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageRow(message: MockMessage, prices: PricesResponse?, onScout: (String) -> Unit, chat: Boolean) {
    val spans = remember(message.text) { tokenSpans(message.text) }
    val text = remember(message.text) { highlighted(message.text, spans, onScout) }
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(SurfaceRaised),
            contentAlignment = Alignment.Center,
        ) {
            Text(message.author.take(1), style = MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(message.author, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    if (chat) message.time else "@${message.handle} · ${message.time}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
            Text(text, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium)
            val chips = spans.map { it.detected }.distinctBy { it.key }
            if (chips.isNotEmpty()) {
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    chips.forEach { PriceChip(it, prices, onScout) }
                }
            }
        }
    }
}

/** `$BONK $0.00001234 +2.10%`, tappable like the highlighted text. */
@Composable
private fun PriceChip(detected: Detected, prices: PricesResponse?, onScout: (String) -> Unit) {
    val price = detected.sandboxMint()?.let { prices?.prices?.get(it) }
    val label = when (detected) {
        is Detected.Cashtag -> "$" + detected.symbol
        is Detected.Mint -> detected.address.shortAddress()
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(SurfaceRaised)
            .clickable { onScout(detected.query) }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Mint)
        if (price?.usd != null) {
            Text(formatUsd(price.usd), style = MaterialTheme.typography.labelSmall)
            Text(formatPercent(price.change24h), style = MaterialTheme.typography.labelSmall, color = if ((price.change24h ?: 0.0) >= 0) Mint else Crimson)
        }
    }
}

/** Message text with each token as a link that opens the sheet. */
private fun highlighted(text: String, spans: List<TokenSpan>, onScout: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    spans.forEach { span ->
        append(text, cursor, span.start)
        val link = LinkAnnotation.Clickable(
            tag = span.query,
            styles = TextLinkStyles(SpanStyle(color = Mint, fontWeight = FontWeight.SemiBold)),
            linkInteractionListener = { onScout(span.query) },
        )
        withLink(link) { append(text, span.start, span.end) }
        cursor = span.end
    }
    append(text, cursor, text.length)
}

@Preview
@Composable
private fun SandboxPreview() {
    ScouterTheme { SandboxBody(prices = null, onScout = {}) }
}
