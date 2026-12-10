package trade.scouter.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.Metric
import trade.scouter.app.ui.components.ageHours
import trade.scouter.app.ui.components.formatAge
import trade.scouter.app.ui.components.formatAmount
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.formatUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.abs

// Display mapping for the HUD and the trade sheet. Pure functions over the payloads; nothing here
// fetches, and nothing is shown that the payload doesn't carry.

/** One row of the multi-token list. */
data class TokenRow(
    val token: Detected,
    val candidate: Candidate? = null,
    val resolving: Boolean = true,
    val failed: Boolean = false,
    val clonesFiltered: Int = 0,
    val priceUsd: Double? = null,
    val change24h: Double? = null,
) {
    /** The mint to price: the resolved candidate's, or the address itself. */
    val mint: String? get() = candidate?.mint ?: (token as? Detected.Mint)?.address
}

data class TokenListState(val rows: List<TokenRow> = emptyList(), val pricesLoaded: Boolean = false)

/** A token's badge in the list: copycats are red (every live copycat Scouter has seen is also DANGER). */
fun rowBadge(candidate: Candidate?): BadgeKind? = when {
    candidate == null -> null
    candidate.scouterCheck == Verification.COPYCAT -> BadgeKind.COPYCAT_DANGER
    candidate.scouterCheck == Verification.VERIFIED && isXStock(candidate.name) -> BadgeKind.XSTOCK
    candidate.scouterCheck == Verification.VERIFIED -> BadgeKind.VERIFIED
    else -> BadgeKind.UNVERIFIED
}

/** xStocks are named "<Company> xStock". Only ever shown for a trusted token: fakes copy the name. */
fun isXStock(name: String?): Boolean = name?.contains("xStock", ignoreCase = true) == true

/**
 * The one status badge, at the worst severity. Text: COPYCAT beats the verdict (it says what is
 * wrong); colour: DANGER is red, copycat and caution amber; trusted and safe is VERIFIED.
 */
fun statusBadge(intel: IntelState): BadgeKind? {
    val hud = intel.hud
    val verdict = hud?.scouterCheck?.verdict
    val trusted = hud?.isTrusted == true || intel.selected?.scouterCheck == Verification.VERIFIED
    return when {
        intel.isCopycat -> if (verdict == Verdict.DANGER || verdict == null) BadgeKind.COPYCAT_DANGER else BadgeKind.COPYCAT
        verdict == Verdict.DANGER -> BadgeKind.DANGER
        verdict == Verdict.CAUTION -> BadgeKind.CAUTION
        trusted -> BadgeKind.VERIFIED
        hud == null && intel.selected == null -> null
        else -> BadgeKind.UNVERIFIED
    }
}

/** The violet xStock tag, only beside a VERIFIED badge. */
fun showsXStockTag(intel: IntelState): Boolean =
    statusBadge(intel) == BadgeKind.VERIFIED && isXStock(intel.hud?.name ?: intel.selected?.name)

/** The loud one-line reason under a COPYCAT, DANGER or CAUTION badge; null otherwise. */
fun reasonLine(intel: IntelState): String? {
    val badge = statusBadge(intel) ?: return null
    if (badge == BadgeKind.VERIFIED || badge == BadgeKind.UNVERIFIED || badge == BadgeKind.XSTOCK) return null
    val symbol = displaySymbol(intel.hud?.symbol ?: intel.selected?.symbol)
    val first = intel.hud?.scouterCheck?.reasons?.firstOrNull()
    return when {
        intel.isCopycat && symbol != null -> listOfNotNull("Not the verified \$$symbol", first).joinToString(" · ")
        else -> first
    }
}

/** HUD metric strip: top-pool liquidity, Top10 share, then mint authority (or pool age), from the payload only. */
fun hudMetrics(hud: TokenHud): List<Metric> = buildList {
    val liq = hud.liquidityUsd
    add(
        if (hud.topPool == null && liq == null) {
            Metric("Pool", "none", Crimson)
        } else {
            Metric("Top pool", formatCompactUsd(liq), when { liq == null -> TextMuted; liq < 10_000 -> Crimson; liq < 100_000 -> Amber; else -> TextPrimary })
        },
    )
    hud.holders?.top10Pct?.let { add(Metric("Top10", String.format(Locale.US, "%.0f%%", it.coerceIn(0.0, 100.0)), if (it > 50 && !hud.isTrusted) Amber else TextPrimary)) }
    when (hud.mintAuthority) {
        false -> add(Metric("Mint", "revoked", Mint))
        true -> add(Metric("Mint", if (hud.isTrusted) "issuer" else "active", if (hud.isTrusted) TextPrimary else Crimson))
        null -> formatAge(hud.topPool?.createdAt)?.let { age ->
            val hours = ageHours(hud.topPool?.createdAt)
            add(Metric("Pool age", age, if (hours != null && hours < 24) Amber else TextPrimary))
        }
    }
}.take(3)

/** The app the user came from, for "Never leave …"; null when unknown. */
fun sourceAppName(source: String): String? = when (source) {
    "org.telegram.messenger", "org.telegram.messenger.web" -> "Telegram"
    "com.twitter.android" -> "X"
    else -> null
}

/** "4 tokens in your clipboard" and the like. */
fun listHeader(count: Int, source: String): String = when {
    source == SheetRequest.SOURCE_CLIPBOARD -> "$count tokens in your clipboard"
    sourceAppName(source) != null -> "$count tokens on screen"
    else -> "$count tokens in this message"
}

/** How a query reads before it resolves: `$JUP`, `CA CDEH…pump`. */
fun queryLabel(token: Detected?): String = when (token) {
    is Detected.Cashtag -> "$" + token.symbol
    is Detected.Mint -> "CA " + token.address.shortAddress()
    null -> ""
}

/** `+2.59%` / `−0.87%` with a true minus, which matches the plus in width. */
fun signedPercent(value: Double?): String = trade.scouter.app.ui.components.formatPercent(value).replace('-', '\u2212')

/** Last day of closes for the HUD sparkline (24 one-hour candles matches the 24h change). */
fun sparkValues(hud: TokenHud): List<Double> = hud.candleList.takeLast(24).map { it.close }

fun verdictColor(verdict: Verdict): Color = when (verdict) {
    Verdict.SAFE -> Mint
    Verdict.CAUTION -> Amber
    Verdict.DANGER -> Crimson
}

fun changeColor(change: Double?): Color = when {
    change == null -> TextMuted
    kotlin.math.abs(change) < 0.005 -> TextMuted // +0.00% is no move
    change >= 0 -> Mint
    else -> Crimson
}

/**
 * The HUD's "Your bag" line: [holding] is `1,234.5 JUP · $512.40`, [pnl] is `+$42.10 (+8.9%)`
 * (null when CoinGecko has no P&L for the token). [pnlColor] follows the P&L's sign.
 */
data class BagLine(val holding: String, val pnl: String? = null, val pnlColor: Color = TextMuted, val stale: Boolean = false)

/**
 * The bag line for the viewed token, or null to hide the row: no bag (no wallet, public mode,
 * an error), or the token isn't held (absent, amount null or 0). [symbol] is the token payload's.
 */
fun bagLine(bag: WalletBag?, symbol: String?): BagLine? {
    val token = bag?.token ?: return null
    val amount = token.amount?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    val sym = displaySymbol(symbol) ?: displaySymbol(token.symbol)
    val holding = listOfNotNull(
        listOfNotNull(formatBagAmount(amount), sym).joinToString(" "),
        token.valueUsd?.takeIf { it.isFinite() }?.let(::formatBagUsd),
    ).joinToString(" · ")
    val pnlUsd = token.unrealizedPnlUsd?.takeIf { it.isFinite() }
    val pnlPct = token.pnlPct?.takeIf { it.isFinite() }
    val pnl = pnlUsd?.let { usd -> signedUsd(usd) + (pnlPct?.let { " (${signedPercent1(it)})" } ?: "") }
    return BagLine(holding, pnl, changeColor(pnlPct ?: pnlUsd), bag.stale)
}

/** Bag amounts: `1,234.5`, `0.76421`; from a million up, compact (`201.47M`) so the row fits. */
fun formatBagAmount(amount: Double): String = when {
    amount >= 1e9 -> String.format(Locale.US, "%.2fB", amount / 1e9)
    amount >= 1e6 -> String.format(Locale.US, "%.2fM", amount / 1e6)
    else -> formatAmount(BigDecimal.valueOf(amount))
}

/** `$512.40`, `$0.0001435`; from $100K up, compact (`$38.88M`). */
private fun formatBagUsd(value: Double): String = if (abs(value) >= 100_000) formatCompactUsd(value) else formatUsd(value)

/** `+$42.10` / `−$3.07` with a true minus; zero has no sign. */
private fun signedUsd(value: Double): String = when {
    value > 0.0 -> "+" + formatBagUsd(value)
    value < 0.0 -> "\u2212" + formatBagUsd(-value)
    else -> formatBagUsd(0.0)
}

/** `+8.9%` / `−93.3%`, one decimal, true minus. */
private fun signedPercent1(value: Double): String = String.format(Locale.US, "%+.1f%%", value).replace('-', '\u2212')

/** Small tinted label, used by the Spotted tab. */
@Composable
fun Badge(text: String, color: Color, onClick: (() -> Unit)? = null) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}
