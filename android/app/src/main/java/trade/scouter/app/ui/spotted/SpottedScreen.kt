package trade.scouter.app.ui.spotted

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.percentSince
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.CoinLogo
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GroupLabel
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.RowShape
import trade.scouter.app.ui.components.ScreenHeader
import trade.scouter.app.ui.components.SourceChip
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.changeTint
import trade.scouter.app.ui.components.signedPercent
import trade.scouter.app.ui.components.formatTimeAgo
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.glass

/** Every token the sheet loaded, newest first, with how its price moved since it was spotted. */
@Composable
fun SpottedScreen(onOpen: (mint: String) -> Unit, modifier: Modifier = Modifier, onOpenSandbox: (() -> Unit)? = null) {
    val viewModel: SpottedViewModel = viewModel()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    // Fires when the tab opens and when Scouter comes back from a sheet; no polling.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onShown() }
    val now = remember(entries, prices) { System.currentTimeMillis() }
    SpottedBody(entries, prices, now, viewModel::pull, onOpen, modifier, onOpenSandbox)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpottedBody(
    entries: List<SpottedEntry>,
    prices: SpottedPrices,
    nowMillis: Long,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSandbox: (() -> Unit)? = null,
) {
    val (sandbox, real) = remember(entries) { entries.partition { it.isSandbox } }
    PullToRefreshBox(isRefreshing = prices.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") { Header(prices) }
            if (entries.isEmpty()) {
                item(key = "empty") { EmptyState(onOpenSandbox) }
            }
            items(real, key = { it.mint }) { entry ->
                SpottedRow(entry, prices.usd[entry.mint], nowMillis, onOpen)
            }
            if (sandbox.isNotEmpty()) {
                item(key = "sandbox-label") {
                    GroupLabel(
                        "From the Sandbox",
                        Modifier.padding(top = if (real.isEmpty()) 0.dp else 18.dp),
                        note = "Demo taps, kept apart from what you spot for real.",
                    )
                }
                items(sandbox, key = { "sandbox-" + it.mint }) { entry ->
                    SpottedRow(entry, prices.usd[entry.mint], nowMillis, onOpen, quiet = true)
                }
            }
        }
    }
}

@Composable
private fun Header(prices: SpottedPrices) {
    ScreenHeader(
        "Spotted",
        "What you checked, and how it has moved since.",
        Modifier.padding(bottom = 0.dp),
        below = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoinGeckoAttribution()
                    if (prices.stale) TagBadge("delayed", TextMuted)
                }
                if (prices.failed) {
                    Text("Couldn't update every price. Pull down to retry.", style = HudType.Label, color = Amber)
                }
            }
        },
    )
}

@Composable
private fun EmptyState(onOpenSandbox: (() -> Unit)?) {
    GlassPanel(padding = PaddingValues(horizontal = 22.dp, vertical = 28.dp)) {
        ScopeMark(Modifier.align(Alignment.CenterHorizontally).size(72.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            "Nothing spotted yet",
            Modifier.fillMaxWidth(),
            style = AppType.CardTitle.copy(fontSize = AppType.Symbol.fontSize * 1.12f),
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Every token you check in Scouter lands here with its price at that moment. Come back later to see how it moved.",
            Modifier.fillMaxWidth(),
            style = AppType.Body,
            color = TextMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().glassInset().padding(horizontal = 16.dp, vertical = 6.dp)) {
            listOf("Tap the pill", "Share a post to Scouter", "Search on Home").forEachIndexed { i, way ->
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", Modifier.width(22.dp), style = HudType.ValueStrong, color = TextMuted)
                    Text(way, style = AppType.BodyStrong, color = TextSecondary)
                }
            }
        }
        if (onOpenSandbox != null) {
            Spacer(Modifier.height(18.dp))
            PrimaryCta("Try the Sandbox", onOpenSandbox)
        }
    }
}

/** Concentric rings with a centre dot: the Spotted tab glyph, large and quiet. */
@Composable
private fun ScopeMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2
        listOf(1f to 0.06f, 0.68f to 0.10f, 0.36f to 0.18f).forEach { (k, a) ->
            drawCircle(Color.White.copy(alpha = a), r * k - 1.dp.toPx(), c, style = Stroke(1.dp.toPx()))
        }
        drawCircle(TextSecondary, 3.dp.toPx(), c)
    }
}

@Composable
private fun SpottedRow(entry: SpottedEntry, nowPrice: Double?, nowMillis: Long, onOpen: (String) -> Unit, quiet: Boolean = false) {
    val change = percentSince(entry.firstPriceUsd, nowPrice)
    // Sandbox rows sit recessed instead of raised: the same facts, quieter.
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (quiet) Modifier.glassInset(RowShape) else Modifier.glass(RowShape, outer = false).clip(RowShape))
            .clickable(role = Role.Button) { onOpen(entry.mint) }
            .padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinLogo(entry.imageUrl, entry.symbol, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.symbol?.let { "$$it" } ?: entry.mint.shortAddress(),
                    Modifier.weight(1f, fill = false),
                    style = AppType.Symbol,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                verdictTag(entry)?.let { (label, color) ->
                    Spacer(Modifier.width(8.dp))
                    TagBadge(label, color)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!quiet) {
                    SourceChip(sourceLabel(entry.source))
                    Spacer(Modifier.width(8.dp))
                }
                Text(spottedLine(entry, nowMillis), style = HudType.Label, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            val prices = buildAnnotatedString {
                append(hudPriceText(entry.firstPriceUsd))
                append("  →  ")
                append(hudPriceText(nowPrice))
            }
            Text(
                prices,
                Modifier.spokenPrices(prices),
                style = HudType.Value,
                color = TextSecondary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(signedPercent(change), style = AppType.BigChange, color = changeTint(change), maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text("since spotted", style = AppType.Caption, color = TextMuted)
        }
    }
}

/**
 * The stored Scouter check verdict from when the token was spotted. Safe stays neutral so mint is left
 * for the figures. No xStock tag: the log keeps no verification, and fakes copy the name.
 */
private fun verdictTag(entry: SpottedEntry): Pair<String, Color>? = when (entry.verdict) {
    Verdict.DANGER -> "Danger" to Crimson
    Verdict.CAUTION -> "Caution" to Amber
    Verdict.SAFE -> "Safe" to TextSecondary
    null -> null
}

private fun spottedLine(entry: SpottedEntry, nowMillis: Long): String {
    val ago = formatTimeAgo(entry.firstSeenMillis, nowMillis)
    return if (entry.count > 1) "$ago · seen ${entry.count}×" else ago
}

private fun sourceLabel(source: SpottedSource): String = when (source) {
    SpottedSource.TELEGRAM -> "Telegram"
    SpottedSource.X -> "X"
    SpottedSource.CLIPBOARD -> "Clipboard"
    SpottedSource.SEARCH -> "Search"
    SpottedSource.SHARE -> "Share"
    SpottedSource.SANDBOX -> "Sandbox"
    SpottedSource.OTHER -> "Other"
}

@Preview
@Composable
private fun SpottedPreview() {
    val now = 1_765_400_000_000
    val entries = listOf(
        SpottedEntry("A", "BONK", "Bonk", null, now - 7_200_000, 0.00002, Verdict.SAFE, SpottedSource.TELEGRAM, now - 600_000, 3),
        SpottedEntry("B", "FWOG", "Fwog", null, now - 90_000_000, 0.05, Verdict.DANGER, SpottedSource.X, now - 90_000_000),
        SpottedEntry("C", "TSLAx", "Tesla xStock", null, now - 300_000, 351.41, Verdict.CAUTION, SpottedSource.SANDBOX, now - 300_000),
    )
    ScouterTheme {
        SpottedBody(entries, SpottedPrices(usd = mapOf("A" to 0.000023, "B" to 0.031, "C" to 350.2)), now, {}, {})
    }
}

@Preview
@Composable
private fun SpottedEmptyPreview() {
    ScouterTheme { SpottedBody(emptyList(), SpottedPrices(), 0, {}, {}, onOpenSandbox = {}) }
}
