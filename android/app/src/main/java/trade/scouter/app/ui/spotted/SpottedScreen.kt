package trade.scouter.app.ui.spotted

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.percentSince
import trade.scouter.app.sheet.Badge
import trade.scouter.app.sheet.changeColor
import trade.scouter.app.sheet.verdictColor
import trade.scouter.app.ui.components.CardShape
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.components.formatPercent
import trade.scouter.app.ui.components.formatTimeAgo
import trade.scouter.app.ui.components.formatUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Numeric
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.Violet

/** Every token the sheet loaded, newest first, with how its price moved since it was spotted. */
@Composable
fun SpottedScreen(onOpen: (mint: String) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SpottedViewModel = viewModel()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    // Fires when the tab opens and when Scouter comes back from a sheet; no polling.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onShown() }
    val now = remember(entries, prices) { System.currentTimeMillis() }
    SpottedBody(entries, prices, now, viewModel::pull, onOpen, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpottedBody(
    entries: List<SpottedEntry>,
    prices: SpottedPrices,
    nowMillis: Long,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val (sandbox, real) = remember(entries) { entries.partition { it.isSandbox } }
    PullToRefreshBox(isRefreshing = prices.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") { Header(prices) }
            if (entries.isEmpty()) {
                item(key = "empty") { EmptyState() }
            }
            items(real, key = { it.mint }) { entry ->
                SpottedRow(entry, prices.usd[entry.mint], nowMillis, onOpen)
            }
            if (sandbox.isNotEmpty()) {
                item(key = "sandbox-label") { SectionLabel("From the Sandbox", Modifier.padding(top = 8.dp)) }
                items(sandbox, key = { it.mint }) { entry ->
                    SpottedRow(entry, prices.usd[entry.mint], nowMillis, onOpen)
                }
            }
        }
    }
}

@Composable
private fun Header(prices: SpottedPrices) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Spotted", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoinGeckoAttribution()
            if (prices.stale) Badge("delayed", TextMuted)
        }
        if (prices.failed) {
            Text("Couldn't update every price. Pull down to retry.", style = MaterialTheme.typography.labelSmall, color = Amber)
        }
    }
}

@Composable
private fun EmptyState() {
    GlassCard {
        Text("Nothing spotted yet", style = MaterialTheme.typography.titleMedium)
        Text(
            "Every token you check in Scouter lands here with its price at that moment. " +
                "Tap the pill, share a post to Scouter, or search on Home. Come back later to see how it moved.",
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )
    }
}

@Composable
private fun SpottedRow(entry: SpottedEntry, nowPrice: Double?, nowMillis: Long, onOpen: (String) -> Unit) {
    val change = percentSince(entry.firstPriceUsd, nowPrice)
    val small = Numeric.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize)
    GlassCard(Modifier.clip(CardShape).clickable { onOpen(entry.mint) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Logo(entry.imageUrl)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        entry.symbol?.let { "$$it" } ?: entry.mint.shortAddress(),
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    entry.verdict?.let { Badge(it.name, verdictColor(it)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(sourceLabel(entry.source), if (entry.isSandbox) Violet else TextMuted)
                    Text(
                        spottedLine(entry, nowMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatPercent(change), style = Numeric, color = changeColor(change))
                Text("since spotted", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
        Text(
            "${formatUsd(entry.firstPriceUsd)} → ${formatUsd(nowPrice)}",
            Modifier.padding(start = 52.dp, top = 8.dp),
            style = small,
            color = TextMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun Logo(url: String?) {
    val logo = Modifier.size(40.dp).clip(CircleShape).background(SurfaceRaised)
    if (url != null) AsyncImage(model = url, contentDescription = null, modifier = logo) else Box(logo)
}

private fun spottedLine(entry: SpottedEntry, nowMillis: Long): String {
    val ago = "spotted ${formatTimeAgo(entry.firstSeenMillis, nowMillis)}"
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
    ScouterTheme { SpottedBody(emptyList(), SpottedPrices(), 0, {}, {}) }
}
