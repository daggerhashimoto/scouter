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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import trade.scouter.app.BuildConfig
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.data.TokenPrice
import trade.scouter.app.overlay.EdgeHandle
import trade.scouter.app.overlay.pillLabel
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.TokenExtractor
import trade.scouter.app.scanner.query
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.CoinLogo
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.GroupLabel
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.ScreenHeader
import trade.scouter.app.ui.components.ScreenTabs
import trade.scouter.app.ui.components.SkeletonBar
import trade.scouter.app.ui.components.StatusBadge
import trade.scouter.app.ui.components.avatarColor
import trade.scouter.app.ui.components.changeTint
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.components.signedPercent
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.VioletText
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

/** Real tokens, a planted fake and a mock chat, so the whole flow works without any grant or wallet. */
@Composable
fun SandboxScreen(onScout: (query: String) -> Unit, onSample: (List<String>) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SandboxViewModel = viewModel()
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    val retrying by viewModel.retrying.collectAsStateWithLifecycle()
    SandboxBody(prices, onScout, modifier, onSample, failed, retrying, viewModel::refresh)
}

private enum class Practice(val title: String) { Tokens("Tokens"), Chat("Group chat"), Feed("X feed") }

private class GroupSpec(val group: SandboxGroup, val title: String, val note: String? = null, val tone: GlassTone = GlassTone.Neutral)

private val GROUPS = listOf(
    GroupSpec(SandboxGroup.VERIFIED, "Verified tokens"),
    GroupSpec(SandboxGroup.COPYCAT, "Spot the copycat", "Tap the imitation TSLAx to see the warning.", GlassTone.Danger),
    GroupSpec(SandboxGroup.XSTOCKS, "Tokenized stocks"),
)

@Composable
private fun SandboxBody(
    prices: PricesResponse?, onScout: (String) -> Unit, modifier: Modifier = Modifier,
    onSample: (List<String>) -> Unit = {}, failed: Boolean = false, retrying: Boolean = false, retry: () -> Unit = {},
) {
    var mode by rememberSaveable { mutableStateOf(Practice.Tokens) }
    GlassScreen(modifier) {
        ScreenHeader(
            "Sandbox",
            "Live quotes. Simulated swaps. No funds move.",
            below = { CoinGeckoAttribution() },
        )
        SampleChat(onSample)
        Spacer(Modifier.height(20.dp))
        if (failed || prices?.stale == true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (failed) "Prices unavailable" else "Delayed prices", Modifier.weight(1f), style = HudType.Label, color = Amber)
                QuietAction(if (retrying) "Retrying…" else "Retry", retry, enabled = !retrying, color = IrisMint)
            }
        }
        ScreenTabs(Practice.entries, mode, { it.title }) { mode = it }
        Spacer(Modifier.height(22.dp))
        if (mode != Practice.Tokens) {
            InContext(mode == Practice.Feed, prices, onScout)
            return@GlassScreen
        }
        GROUPS.forEachIndexed { i, spec ->
            if (i > 0) Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.Top) {
                GroupLabel(spec.title, Modifier.weight(1f), note = spec.note)
                if (spec.group != SandboxGroup.COPYCAT) {
                    Text("Price / 24h", Modifier.padding(top = 4.dp, end = 4.dp), style = HudType.Label, color = TextMuted)
                }
            }
            GlassPanel(tone = spec.tone, outer = spec.tone != GlassTone.Neutral, padding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                val tokens = SANDBOX_TOKENS.filter { it.group == spec.group }
                tokens.forEachIndexed { j, token ->
                    if (j > 0) GlassDivider(Modifier.padding(horizontal = 12.dp))
                    TokenRow(token, prices, onScout)
                }
            }
        }
    }
}

@Composable
private fun SampleChat(onSample: (List<String>) -> Unit) {
    val tokens = remember { TokenExtractor.extract(SAMPLE_MESSAGE) }
    val queries = remember(tokens) { tokens.map { it.query } }
    GlassPanel(padding = PaddingValues(vertical = 16.dp)) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Text("Sample message", style = HudType.ValueStrong, color = VioletText)
            Spacer(Modifier.height(10.dp))
            Text(SAMPLE_MESSAGE.substringBefore('\n'), style = AppType.BodyStrong, color = TextPrimary)
            Spacer(Modifier.height(5.dp))
            Text(SAMPLE_ADDRESS, style = HudType.Value, color = TextSecondary)
        }
        Spacer(Modifier.height(14.dp))
        if (!BuildConfig.HAS_SCANNER) {
            PrimaryCta("Compare SKR mints", { onSample(queries) }, Modifier.padding(horizontal = 16.dp), accent = IrisMint)
            return@GlassPanel
        }
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Compare SKR mints") { onSample(queries) },
            verticalAlignment = Alignment.CenterVertically) {
            Text("Tap the pill to compare mints", Modifier.weight(1f).padding(horizontal = 18.dp), style = HudType.Label, color = TextSecondary)
            EdgeHandle(pillLabel(tokens), tokens.size, flash = 0, danger = true, alarm = 1,
                modifier = Modifier.clearAndSetSemantics { contentDescription = "Sample SKR pill" })
        }
    }
}

/** One tile, laid out like a row of the HUD's token picker. */
@Composable
private fun TokenRow(token: SandboxToken, prices: PricesResponse?, onScout: (String) -> Unit) {
    val price = prices?.prices?.get(token.mint)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) { onScout(token.query) }
            .padding(horizontal = 12.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinLogo(token.icon, token.symbol, 43.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$" + token.symbol, Modifier.weight(1f, fill = false),
                    style = AppType.Symbol, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (token.group == SandboxGroup.COPYCAT) {
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(BadgeKind.COPYCAT_DANGER)
                }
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
        if (token.group != SandboxGroup.COPYCAT || price?.usd != null) {
            Spacer(Modifier.width(10.dp))
            PriceColumn(price, loading = prices == null)
        }
    }
}

@Composable
private fun PriceColumn(price: TokenPrice?, loading: Boolean) {
    Column(horizontalAlignment = Alignment.End) {
        if (loading) {
            SkeletonBar(58.dp, height = 13.dp)
            Spacer(Modifier.height(6.dp))
            SkeletonBar(40.dp, height = 10.dp)
        } else if (price?.usd?.isFinite() == true) {
            val priceText = hudPriceText(price.usd)
            Text(priceText, Modifier.spokenPrices(priceText), style = HudType.ValueStrong.copy(fontSize = AppType.Body.fontSize), color = TextPrimary, maxLines = 1)
            if (price.change24h?.isFinite() == true) {
                Spacer(Modifier.height(4.dp))
                Text(signedPercent(price.change24h), style = HudType.Label, color = changeTint(price.change24h), maxLines = 1)
            }
        } else {
            Text("No price", style = HudType.Label, color = TextMuted)
        }
    }
}

/** The same tokens where they would really turn up: a mock group chat and feed. */
@Composable
private fun InContext(feed: Boolean, prices: PricesResponse?, onScout: (String) -> Unit) {
    GroupLabel(
        if (feed) "Sample posts" else "Sample messages",
        note = "Tap a highlighted token to try a simulated swap.",
    )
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
    val text = remember(message.text, onScout) { highlighted(message.text, spans, onScout) }
    val accent = avatarColor(message.handle)
    Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.06f))))
                .border(1.dp, accent.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(message.author.take(1), Modifier.clearAndSetSemantics {}, style = AppType.BodyStrong, color = accent)
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(message.author, style = AppType.BodyStrong, color = TextPrimary)
                Text(
                    if (chat) message.time else "@${message.handle} · ${message.time}",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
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
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(13.dp))
            .clickable(role = Role.Button) { onScout(detected.query) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = HudType.ValueStrong.copy(fontSize = HudType.Label.fontSize), color = TextPrimary)
        if (price?.usd?.isFinite() == true) {
            val priceText = hudPriceText(price.usd)
            Text(priceText, Modifier.spokenPrices(priceText), style = HudType.Label, color = TextSecondary)
            if (price.change24h?.isFinite() == true) {
                Text(signedPercent(price.change24h), style = HudType.Label, color = changeTint(price.change24h))
            }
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
            styles = TextLinkStyles(SpanStyle(color = IrisMint, fontWeight = FontWeight.SemiBold)),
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
