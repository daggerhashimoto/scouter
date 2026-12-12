package trade.scouter.app.ui.sandbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.data.TokenPrice
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.query
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.CoinLogo
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.GroupLabel
import trade.scouter.app.ui.components.ScreenHeader
import trade.scouter.app.ui.components.Segmented
import trade.scouter.app.ui.components.SkeletonBar
import trade.scouter.app.ui.components.StatusBadge
import trade.scouter.app.ui.components.changeTint
import trade.scouter.app.ui.components.signedPercent
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

/** Real tokens, a planted fake and a mock chat, so the whole flow works without any grant or wallet. */
@Composable
fun SandboxScreen(onScout: (query: String) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SandboxViewModel = viewModel()
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    SandboxBody(prices, onScout, modifier)
}

private class GroupSpec(val group: SandboxGroup, val title: String, val note: String, val badge: BadgeKind, val tone: GlassTone)

private val GROUPS = listOf(
    GroupSpec(SandboxGroup.VERIFIED, "Verified", "Real tokens. The HUD checks them live.", BadgeKind.VERIFIED, GlassTone.Neutral),
    GroupSpec(SandboxGroup.COPYCAT, "Copycat demo", "A planted fake that copies the real TSLAx ticker and name.", BadgeKind.COPYCAT_DANGER, GlassTone.Danger),
    GroupSpec(SandboxGroup.XSTOCKS, "xStocks", "Tokenized stocks, trading around the clock.", BadgeKind.XSTOCK, GlassTone.Neutral),
)

@Composable
private fun SandboxBody(prices: PricesResponse?, onScout: (String) -> Unit, modifier: Modifier = Modifier) {
    GlassScreen(modifier) {
        ScreenHeader(
            "Sandbox",
            "No wallet, no permissions. Tap a token to open the HUD, as the pill would. One of them is a fake.",
            below = { CoinGeckoAttribution() },
        )
        GROUPS.forEachIndexed { i, spec ->
            if (i > 0) Spacer(Modifier.height(22.dp))
            GroupLabel(spec.title, note = spec.note)
            GlassPanel(tone = spec.tone, outer = spec.tone != GlassTone.Neutral, padding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                val tokens = SANDBOX_TOKENS.filter { it.group == spec.group }
                tokens.forEachIndexed { j, token ->
                    if (j > 0) GlassDivider(Modifier.padding(horizontal = 12.dp))
                    TokenRow(token, spec.badge, prices, onScout)
                }
            }
        }
        Spacer(Modifier.height(30.dp))
        InContext(prices, onScout)
    }
}

/** One tile, laid out like a row of the HUD's token picker. */
@Composable
private fun TokenRow(token: SandboxToken, badge: BadgeKind, prices: PricesResponse?, onScout: (String) -> Unit) {
    val price = prices?.prices?.get(token.mint)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) { onScout(token.query) }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinLogo(token.icon, token.symbol, 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$" + token.symbol, style = AppType.Symbol, color = TextPrimary, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                StatusBadge(badge)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (token.group == SandboxGroup.COPYCAT) "CA ${token.mint.shortAddress()} · ${token.name}" else token.name,
                style = HudType.Label,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        PriceColumn(price, loading = prices == null)
    }
}

@Composable
private fun PriceColumn(price: TokenPrice?, loading: Boolean) {
    Column(horizontalAlignment = Alignment.End) {
        if (loading) {
            SkeletonBar(58.dp, height = 13.dp)
            Spacer(Modifier.height(6.dp))
            SkeletonBar(40.dp, height = 10.dp)
        } else {
            val priceText = hudPriceText(price?.usd)
            Text(priceText, Modifier.spokenPrices(priceText), style = HudType.ValueStrong.copy(fontSize = AppType.Body.fontSize), color = TextPrimary, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(signedPercent(price?.change24h), style = HudType.Label, color = changeTint(price?.change24h), maxLines = 1)
        }
    }
}

/** The same tokens where they would really turn up: a mock group chat and feed. */
@Composable
private fun InContext(prices: PricesResponse?, onScout: (String) -> Unit) {
    var feed by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        GroupLabel(
            if (feed) "In a feed" else "In a chat",
            Modifier.weight(1f),
            note = if (feed) "Sample posts. Tap any highlighted token." else "Sample messages. Tap any highlighted token.",
        )
        Segmented(
            options = listOf(false, true),
            selected = feed,
            label = { if (it) "Feed" else "Group chat" },
            onSelect = { feed = it },
        )
    }
    Spacer(Modifier.height(4.dp))
    GlassPanel(padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        val messages = if (feed) MOCK_FEED else MOCK_CHAT
        messages.forEachIndexed { i, message ->
            if (i > 0) GlassDivider()
            MessageRow(message, prices, onScout, chat = !feed)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageRow(message: MockMessage, prices: PricesResponse?, onScout: (String) -> Unit, chat: Boolean) {
    val spans = remember(message.text) { tokenSpans(message.text) }
    val text = remember(message.text) { highlighted(message.text, spans, onScout) }
    Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(SurfaceRaised)
                .border(1.dp, Color.White.copy(alpha = 0.06f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(message.author.take(1), style = HudType.ValueStrong, color = TextSecondary)
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(message.author, style = HudType.ValueStrong, color = TextPrimary)
                Text(
                    if (chat) message.time else "@${message.handle} · ${message.time}",
                    style = HudType.Label,
                    color = TextMuted,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(text, style = AppType.Body, color = TextSecondary)
            val chips = spans.map { it.detected }.distinctBy { it.key }
            if (chips.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    chips.forEach { PriceChip(it, prices, onScout) }
                }
            }
        }
    }
}

/** `$BONK $0.0₄1234 +2.10%`, tappable like the highlighted text. */
@Composable
private fun PriceChip(detected: Detected, prices: PricesResponse?, onScout: (String) -> Unit) {
    val price = detected.sandboxMint()?.let { prices?.prices?.get(it) }
    val label = when (detected) {
        is Detected.Cashtag -> "$" + detected.symbol
        is Detected.Mint -> detected.address.shortAddress()
    }
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
            .clickable(role = Role.Button) { onScout(detected.query) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = HudType.ValueStrong.copy(fontSize = HudType.Label.fontSize), color = TextPrimary)
        if (price?.usd != null) {
            val priceText = hudPriceText(price.usd)
            Text(priceText, Modifier.spokenPrices(priceText), style = HudType.Label, color = TextSecondary)
            Text(signedPercent(price.change24h), style = HudType.Label, color = changeTint(price.change24h))
        }
    }
}

/** Message text with each token as a link that opens the HUD. */
private fun highlighted(text: String, spans: List<TokenSpan>, onScout: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    spans.forEach { span ->
        append(text, cursor, span.start)
        val link = LinkAnnotation.Clickable(
            tag = span.query,
            styles = TextLinkStyles(SpanStyle(color = TextPrimary, fontWeight = FontWeight.SemiBold, background = Color.White.copy(alpha = 0.08f))),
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
