package trade.scouter.app.sheet

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import trade.scouter.app.BuildConfig
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import java.util.Locale

/** The posted mint always stays first. The other side is never an implicit trading selection. */
data class MintComparison(val supplied: Candidate, val verified: Candidate) {
    val candidates get() = listOf(supplied, verified)
    val symbol get() = displaySymbol(verified.symbol).orEmpty()
}

internal fun compareMints(supplied: Candidate, matches: List<Candidate>): MintComparison? {
    if (supplied.scouterCheck == Verification.VERIFIED) return null
    val symbol = normalizedSymbol(supplied.symbol)
    if (symbol.isEmpty()) return null
    val verified = matches.filter {
        it.scouterCheck == Verification.VERIFIED && normalizedSymbol(it.symbol) == symbol
    }.distinctBy { it.mint }.singleOrNull() ?: return null
    if (supplied.mint == verified.mint) return null
    return MintComparison(supplied.copy(scouterCheck = Verification.COPYCAT), verified)
}

internal fun comparisonForRows(rows: List<TokenRow>): MintComparison? {
    if (rows.size != 2 || rows.any { it.resolving || it.failed }) return null
    val mint = rows.singleOrNull { it.token is Detected.Mint }?.candidate ?: return null
    val ticker = rows.singleOrNull { it.token is Detected.Cashtag }?.candidate ?: return null
    return compareMints(mint, listOf(ticker))
}

internal fun suppliedLabel(source: String) = when (source) {
    SheetRequest.SOURCE_SANDBOX -> if (BuildConfig.HAS_SCANNER) "In this message" else "Sample address"
    SheetRequest.SOURCE_CLIPBOARD -> "From clipboard"
    SheetRequest.SOURCE_SCREENSHOT -> "From screenshot"
    SheetRequest.SOURCE_SELECTION -> "From selection"
    SheetRequest.SOURCE_SHARE -> "Shared address"
    SheetRequest.SOURCE_SEARCH -> "Your search"
    SheetRequest.SOURCE_SPOTTED, SheetRequest.SOURCE_SANDBOX_HISTORY -> "From Spotted"
    else -> "On screen"
}

internal fun concentration(hud: TokenHud): String? {
    val count = hud.holders?.count
    if (count != null && count <= 0) return null
    val bar = holderBar(hud.topHolders)
    val reported = hud.holders?.top10Pct?.takeIf { it.isFinite() && it in 0.0..100.0 }
    val n = count?.takeIf { it > 0 }?.coerceAtMost(10)?.toInt()
    val total = when {
        reported != null && n != null -> n to reported
        bar != null && (n == null || bar.shares.size <= n) -> bar.shares.size to bar.top
        reported != null -> 10 to reported
        else -> return null
    }
    val label = if (total.first == 1) "Largest holds" else "Top ${total.first} hold"
    return "$label " + String.format(Locale.US, "%.1f%%", total.second)
}

internal fun holderSummary(hud: TokenHud): String {
    val label = when (val count = hud.holders?.count?.takeIf { it >= 0 }) {
        null -> "Holders unavailable"
        1L -> "1 holder"
        else -> String.format(Locale.US, "%,d holders", count)
    }
    return listOfNotNull(label, concentration(hud)).joinToString(" · ")
}

internal fun poolLabel(hud: TokenHud): String = when {
    hud.poolUnavailable -> "Couldn’t load pool data"
    hud.topPool == null && hud.liquidityUsd == null -> "No pool found"
    hud.liquidityUsd == null -> "Pool size unavailable"
    else -> "${formatCompactUsd(hud.liquidityUsd)} in top pool"
}

internal fun holdingNote(
    pair: MintComparison,
    wallet: String?,
    bag: WalletBag?,
    now: Long,
    swappedAt: Long?,
): String? {
    val current = visibleBag(wallet, pair.verified.mint, bag) ?: return null
    if (current.stale || !bagIsCurrent(current, swappedAt)) return null
    if (now - (current.fetchedAtMillis ?: return null) !in 0 until WalletBagCache.TTL_MILLIS) return null
    if (now - (current.asOfMillis ?: return null) !in 0..60_000L) return null
    fun holds(mint: String) = current.holdings[mint]?.takeIf { it.mint == mint }?.amount?.let { it.isFinite() && it > 0 } == true
    if (!holds(pair.verified.mint)) return null
    if (holds(pair.supplied.mint)) return "You hold both mints. Check which address you want."
    if (current.truncated) return null
    return "You hold ${pair.symbol} at ${pair.verified.mint.shortAddress()}. The other address is different."
}

@Composable
internal fun ColumnScope.CompareTokens(pair: MintComparison, request: SheetRequest, list: TokenListState, actions: HudActions) {
    if (list.comparisonExpired) {
        Text("Check these mints again", style = HudType.Title, color = TextPrimary)
        Text("Verification has changed or expired.", style = HudType.Body, color = TextSecondary)
        MintDisclosure(pair.supplied.mint)
        PrimaryCta("Retry", actions.onRetry)
        return
    }
    Text("Same symbol, different mints", style = HudType.Title, color = TextPrimary)
    Text("Scouter check · Possible copycat", Modifier.padding(top = 4.dp), style = HudType.Label, color = Coral)
    if (request.practice && !BuildConfig.HAS_SCANNER) {
        var why by rememberSaveable(pair.supplied.mint) { mutableStateOf(false) }
        QuietAction(if (why) "Hide explanation" else "Show me why", { why = !why }, color = Mint)
        if (why) {
            val source = if (pair.verified.isCanonical) "Scouter’s reference list" else "Jupiter"
            Text("Both use ${pair.symbol}. The address in the sample ends in ${pair.supplied.mint.takeLast(4)}. " +
                "The mint from $source ends in ${pair.verified.mint.takeLast(4)}. Tap each mint to compare the full addresses.",
                style = HudType.Body, color = TextSecondary)
        }
    }
    list.holding?.let { Text(it, Modifier.padding(top = 10.dp), style = HudType.Body, color = TextPrimary) }
    pair.candidates.forEachIndexed { i, candidate ->
        Spacer(Modifier.height(12.dp))
        GlassDivider()
        Spacer(Modifier.height(12.dp))
        val heading = when {
            i == 0 -> suppliedLabel(request.source) + " · Unverified"
            candidate.isCanonical -> "Scouter token list"
            else -> "Verified by Jupiter"
        }
        Text(heading, style = HudType.Label, color = if (i == 0) Coral else Mint)
        Text(candidate.name.ifBlank { pair.symbol }, style = HudType.BodyStrong, color = TextPrimary)
        MintDisclosure(candidate.mint)
        val hud = list.markets[candidate.mint]
        when {
            candidate.mint !in list.markets -> Text("Checking market…", style = HudType.Label, color = TextSecondary)
            hud == null -> Text("Couldn’t load pool data", style = HudType.Body, color = Amber)
            else -> {
                Text(poolLabel(hud), style = HudType.ValueStrong, color = TextPrimary)
                Text(holderSummary(hud), style = HudType.Label, color = TextSecondary)
                if (hud.stale) Text("Delayed data", style = HudType.Label, color = Amber)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    CoinGeckoAttribution()
    if (list.markets.values.any { it == null || it.stale || it.poolUnavailable }) {
        QuietAction("Retry market data", actions.onRetry, color = Mint)
    }
    PrimaryCta("Preview verified ${pair.symbol}", { actions.onPickRow(Detected.Mint(pair.verified.mint)) }, Modifier.padding(top = 12.dp))
    QuietAction("Inspect ${pair.supplied.mint.shortAddress()}", { actions.onPickRow(Detected.Mint(pair.supplied.mint)) },
        Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp), color = TextSecondary)
}
