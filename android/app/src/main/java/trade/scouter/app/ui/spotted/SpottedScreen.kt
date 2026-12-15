package trade.scouter.app.ui.spotted

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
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
import kotlin.math.abs
import trade.scouter.app.BuildConfig
import trade.scouter.app.alerts.LocalWatches
import trade.scouter.app.alerts.PriceAlert
import trade.scouter.app.alerts.WatchControls
import trade.scouter.app.ui.components.DisclosureGlyph
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.R
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.Verification
import trade.scouter.app.data.percentSince
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.CoinLogo
import trade.scouter.app.ui.components.GroupLabel
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.RowShape
import trade.scouter.app.ui.components.ScreenHeader
import trade.scouter.app.ui.components.ScreenTabs
import trade.scouter.app.ui.components.Skeleton
import trade.scouter.app.ui.components.SourceChip
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.appPanel
import trade.scouter.app.ui.components.changeTint
import trade.scouter.app.ui.components.compactLayout
import trade.scouter.app.ui.components.formatTimeAgo
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.components.signedPercent
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

/** Token history, with live price changes since the first check. */
@Composable
fun SpottedScreen(onOpen: (SpottedEntry) -> Unit, modifier: Modifier = Modifier, onOpenSandbox: (() -> Unit)? = null) {
    val viewModel: SpottedViewModel = viewModel()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    val watched by viewModel.watchedMints.collectAsStateWithLifecycle()
    // Fires when the tab opens and when Scouter comes back from a sheet; no polling.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onShown() }
    val now = remember(entries, prices) { System.currentTimeMillis() }
    SpottedBody(
        entries = entries,
        prices = prices,
        nowMillis = now,
        onRefresh = viewModel::pull,
        onOpen = onOpen,
        modifier = modifier,
        onOpenSandbox = onOpenSandbox,
        watchedMints = watched,
        onToggleAlert = viewModel::toggleAlert,
        onRemove = viewModel::remove,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpottedBody(
    entries: List<SpottedEntry>,
    prices: SpottedPrices,
    nowMillis: Long,
    onRefresh: () -> Unit,
    onOpen: (SpottedEntry) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSandbox: (() -> Unit)? = null,
    watchedMints: Set<String> = emptySet(),
    onToggleAlert: ((SpottedEntry, Double?) -> Unit)? = null,
    onRemove: ((String) -> Unit)? = null,
) {
    var byMove by rememberSaveable { mutableStateOf(false) }
    val (sandbox, real) = remember(entries, prices.usd, byMove) {
        val ordered = if (byMove) byLargestMove(entries, prices.usd) else entries
        ordered.partition { it.isSandbox }
    }
    val controls = LocalWatches.current
    var showWatches by rememberSaveable { mutableStateOf(false) }
    val initialLoading = prices.fetchedAtMillis == 0L && prices.refreshing && prices.usd.isEmpty()
    PullToRefreshBox(isRefreshing = prices.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") { Header(prices, if (controls == null) watchedMints.size else 0) }
            if (controls != null && controls.alerts.isNotEmpty()) {
                val expanded = real.isEmpty() || showWatches
                item(key = "watches") {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable(enabled = real.isNotEmpty(), role = Role.Button) { showWatches = !showWatches },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Watches · ${controls.alerts.size}", Modifier.weight(1f), style = AppType.CardTitle, color = TextPrimary)
                        if (!controls.enabled) QuietAction("Enable alerts", controls.enable, color = Amber)
                        if (real.isNotEmpty()) DisclosureGlyph(IrisMint, up = expanded, modifier = Modifier.size(14.dp, 10.dp))
                    }
                }
                if (expanded) items(controls.alerts, key = { "watch-" + it.mint }) { watch ->
                    WatchRow(watch, controls)
                }
            }
            if (real.size > 1 || sandbox.size > 1) {
                item(key = "sort") {
                    ScreenTabs(listOf(false, true), byMove, { if (it) "Biggest moves" else "Recent" }) { byMove = it }
                }
            }
            if (entries.isEmpty()) {
                item(key = "empty") {
                    if (controls != null && controls.alerts.isNotEmpty()) {
                        Text("History is empty. Saved watches are still available above.", style = AppType.Body, color = TextSecondary)
                    } else EmptyState(onOpenSandbox)
                }
            }
            items(real, key = { it.mint }) { entry ->
                SpottedRow(
                    entry = entry,
                    nowPrice = prices.usd[entry.mint]?.takeUnless { controls != null && (prices.stale || prices.failed) },
                    nowMillis = nowMillis,
                    onOpen = onOpen,
                    loadingPrices = initialLoading,
                    watching = entry.mint in watchedMints,
                    onToggleAlert = onToggleAlert?.let { cb -> { cb(entry, prices.usd[entry.mint]) } },
                    onRemove = onRemove?.let { cb -> { cb(entry.mint) } },
                )
            }
            if (sandbox.isNotEmpty()) {
                item(key = "sandbox-label") {
                    GroupLabel(
                        "Sandbox",
                        Modifier.padding(top = if (real.isEmpty()) 0.dp else 18.dp),
                    )
                }
                items(sandbox, key = { "sandbox-" + it.mint }) { entry ->
                    SpottedRow(entry, prices.usd[entry.mint], nowMillis, onOpen, quiet = true, loadingPrices = initialLoading)
                }
            }
        }
    }
}

/** Missing quotes sort last. Kotlin's stable sort preserves recency for ties. */
internal fun byLargestMove(entries: List<SpottedEntry>, usd: Map<String, Double?>): List<SpottedEntry> =
    entries.sortedByDescending { percentSince(it.firstPriceUsd, usd[it.mint])?.let { change -> abs(change) } }

@Composable
private fun WatchRow(watch: PriceAlert, controls: WatchControls) {
    GlassPanel(padding = PaddingValues(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(watch.symbol ?: "Token", style = AppType.CardTitle, color = TextPrimary)
                Text(watch.mint.shortAddress(), style = HudType.Label, color = TextSecondary)
            }
            QuietAction("Manage", { controls.manage(watch) }, Modifier.heightIn(min = 48.dp), color = IrisMint)
        }
        Spacer(Modifier.height(8.dp))
        Text(controls.label(watch.mint), style = HudType.ValueStrong, color = if (controls.enabled) IrisMint else Amber)
        Text("Reference  ${hudPriceText(watch.anchorPriceUsd).text}", style = HudType.Label, color = TextSecondary)
    }
}

@Composable
private fun Header(prices: SpottedPrices, watchedCount: Int = 0) {
    ScreenHeader(
        "Spotted",
        "Track prices from your first check.",
        below = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoinGeckoAttribution()
                    if (watchedCount > 0) TagBadge("$watchedCount ${if (watchedCount == 1) "alert" else "alerts"}", IrisMint)
                    if (prices.stale) TagBadge("Delayed", TextMuted)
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
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.spotted_scope),
            contentDescription = null,
            modifier = Modifier.size(width = 232.dp, height = 146.dp),
        )
        Spacer(Modifier.height(22.dp))
        Text(
            "Your first token goes here",
            Modifier.fillMaxWidth(),
            style = AppType.CardTitle.copy(fontSize = AppType.Symbol.fontSize * 1.12f),
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (BuildConfig.HAS_SCANNER) "Search on Home or tap the floating pill to start tracking a token."
            else "Search on Home or share a screenshot to Scouter to start tracking a token.",
            Modifier.fillMaxWidth(),
            style = AppType.Lede,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        if (onOpenSandbox != null) {
            Spacer(Modifier.height(24.dp))
            PrimaryCta("Try Sandbox", onOpenSandbox, accent = IrisMint)
        }
    }
}

@Composable
private fun SpottedRow(
    entry: SpottedEntry,
    nowPrice: Double?,
    nowMillis: Long,
    onOpen: (SpottedEntry) -> Unit,
    quiet: Boolean = false,
    loadingPrices: Boolean = false,
    watching: Boolean = false,
    onToggleAlert: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    val compact = compactLayout()
    val change = percentSince(entry.firstPriceUsd, nowPrice)
    val prices = buildAnnotatedString {
        if (entry.firstPriceUsd == null) {
            append("No price at first check")
        } else {
            append(hudPriceText(entry.firstPriceUsd))
            append(" → ")
            if (nowPrice != null) append(hudPriceText(nowPrice)) else append("Unavailable")
        }
    }

    @Composable
    fun Change() {
        if (loadingPrices && nowPrice == null) {
            Skeleton(Modifier.size(width = 64.dp, height = 18.dp))
        } else if (change != null) {
            Text(signedPercent(change), style = AppType.BigChange, color = changeTint(change))
        } else if (nowPrice != null) {
            val formatted = hudPriceText(nowPrice)
            Text(formatted, Modifier.spokenPrices(formatted), style = HudType.ValueStrong, color = TextPrimary)
        }
    }

    @Composable
    fun Prices(modifier: Modifier = Modifier) {
        if (loadingPrices && nowPrice == null && entry.firstPriceUsd != null) {
            Skeleton(Modifier.size(width = 92.dp, height = 12.dp))
        } else {
            Text(
                prices,
                modifier.spokenPrices(prices),
                style = HudType.Label,
                color = TextSecondary,
                textAlign = TextAlign.End,
            )
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .then(if (quiet) Modifier.glassInset(RowShape) else Modifier.appPanel(RowShape))
            .clickable(role = Role.Button) { onOpen(entry) }
            .padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoinLogo(entry.imageUrl, entry.symbol, 42.dp)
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
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.mint.shortAddress(), style = HudType.Value, color = TextSecondary)
                }
            }
            if (!compact) {
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.84f)) {
                    Change()
                    Spacer(Modifier.height(6.dp))
                    Prices()
                }
            }
        }
        if (compact) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Change()
                Spacer(Modifier.width(8.dp))
                Prices(Modifier.weight(1f))
            }
        }
        val controls = LocalWatches.current
        if (controls != null) {
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SourceChip(entry.method?.label ?: sourceLabel(entry.source))
                Text(spottedLine(entry, nowMillis), style = HudType.Label, color = TextSecondary)
            }
            if (!quiet) FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                val price = nowPrice?.takeIf { it.isFinite() && it > 0.0 }
                if (watching || price != null) {
                    QuietAction(controls.label(entry.mint), {
                        controls.open(entry.mint, entry.symbol, price)
                    }, Modifier.heightIn(min = 48.dp), color = if (watching && !controls.enabled) Amber else IrisMint)
                }
                if (onRemove != null) QuietAction("Remove check", onRemove, Modifier.heightIn(min = 48.dp), color = TextMuted)
            }
        } else {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                SourceChip(sourceLabel(entry.source))
                Spacer(Modifier.width(8.dp))
                Text(spottedLine(entry, nowMillis), Modifier.weight(1f), style = HudType.Label, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (onToggleAlert != null && (nowPrice != null || entry.firstPriceUsd != null)) {
                    QuietAction(
                        if (watching) "Alert on (±10%)" else "Alert ±10%",
                        onToggleAlert,
                        color = if (watching) IrisMint else TextSecondary,
                    )
                }
                if (onRemove != null) {
                    QuietAction("Remove", onRemove, color = TextMuted)
                }
            }
        }
        val (label, tint) = verdictTag(entry)
        Text(label, Modifier.padding(top = 6.dp), style = HudType.Label, color = tint)
    }
}

/** This observation belongs to the first visit. Reopening always requests current data. */
internal fun verdictTag(entry: SpottedEntry): Pair<String, Color> = when {
    entry.firstIdentity == Verification.COPYCAT -> "At first check · Possible copycat" to Crimson
    entry.verdict == Verdict.DANGER -> "At first check · Danger" to Crimson
    entry.verdict == Verdict.CAUTION -> "At first check · Caution" to Amber
    entry.firstChecksComplete && entry.verdict == Verdict.SAFE -> "No flags at first check" to TextSecondary
    else -> "At first check · Checks incomplete" to TextMuted
}

private fun spottedLine(entry: SpottedEntry, nowMillis: Long): String {
    val ago = (if (BuildConfig.HAS_SCANNER) "" else "First checked ") + formatTimeAgo(entry.firstSeenMillis, nowMillis)
    return if (entry.count > 1) "$ago · ${entry.count}×" else ago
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
internal fun SpottedPreview() {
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
