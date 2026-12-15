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
import trade.scouter.app.BuildConfig
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.FairPrice
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.SOL_FEE_RESERVE_LAMPORTS
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.Metric
import trade.scouter.app.ui.components.ageHours
import trade.scouter.app.ui.components.formatAge
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

/** The sign is from the recipient's perspective, independent of Buy or Sell. */
internal enum class SpotPosition { ABOVE, BELOW, NEAR, UNAVAILABLE }

internal data class SpotCheck(
    val position: SpotPosition,
    val value: String,
    val warning: Boolean,
    val usdSummary: String? = null,
    val label: String = "Scouter fair-price check",
    val subCent: Boolean = false,
) {
    val available: Boolean get() = position != SpotPosition.UNAVAILABLE
    val text: String get() {
        val comparison = when (position) {
            SpotPosition.UNAVAILABLE -> "Reference price unavailable"
            SpotPosition.NEAR -> "Near CoinGecko spot"
            else -> "$value CoinGecko spot"
        }
        return if (warning) "$comparison. Review this quote." else comparison
    }
}

internal fun spotCheck(fair: FairPrice?): SpotCheck {
    val label = fair?.label?.takeIf { it.isNotBlank() } ?: "Scouter fair-price check"
    val spread = fair?.spreadBps?.takeIf { it.isFinite() && !fair.stale }
        ?: return SpotCheck(SpotPosition.UNAVAILABLE, "Unavailable", warning = false, label = label)
    val percent = BigDecimal.valueOf(abs(spread)).movePointLeft(2).setScale(2, RoundingMode.HALF_UP)
    val warning = fair.warning || spread > 300.0
    val usdIn = fair.quoteValueInUsd?.takeIf { it.isFinite() && it > 0.0 }
    val usdOut = fair.quoteValueOutUsd?.takeIf { it.isFinite() && it > 0.0 }
    val usdSummary = if (usdIn != null && usdOut != null) {
        "${formatBagUsd(usdIn)} → ${formatBagUsd(usdOut)} at CoinGecko spot"
    } else {
        null
    }
    val subCent = usdIn != null && usdOut != null && abs(usdIn - usdOut) < 0.01
    return when {
        percent.signum() == 0 -> SpotCheck(SpotPosition.NEAR, "Near spot", warning, usdSummary, label, subCent)
        // The API reports the shortfall (input minus output). Negative means more value received.
        spread < 0 -> SpotCheck(SpotPosition.ABOVE, "$percent% above", warning, usdSummary, label, subCent)
        else -> SpotCheck(SpotPosition.BELOW, "$percent% below", warning, usdSummary, label, subCent)
    }
}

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

data class TokenListState(
    val rows: List<TokenRow> = emptyList(),
    val pricesLoaded: Boolean = false,
    val delayed: Boolean = false,
    val comparison: MintComparison? = null,
    val comparisonExpired: Boolean = false,
    /** Missing key = loading, null value = failed. */
    val markets: Map<String, TokenHud?> = emptyMap(),
    val holding: String? = null,
    val nested: Boolean = false,
)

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
        intel.verificationFailed -> null
        trusted -> BadgeKind.VERIFIED
        hud == null && intel.selected == null -> null
        else -> BadgeKind.UNVERIFIED
    }
}

/** Keep the risk colour through the form and final mainnet confirmation. */
internal fun swapActionAccent(badge: BadgeKind?): Color = when (badge) {
    BadgeKind.DANGER, BadgeKind.COPYCAT_DANGER -> Coral
    BadgeKind.COPYCAT, BadgeKind.CAUTION -> Amber
    else -> IrisMint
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
        if (hud.poolUnavailable) {
            Metric("Pool", "unknown", TextMuted)
        } else if (hud.topPool == null && liq == null) {
            Metric("Pool", "none", Crimson)
        } else {
            Metric("Top pool", formatCompactUsd(liq), when { liq == null -> TextMuted; liq < 10_000 -> Crimson; liq < 100_000 -> Amber; else -> TextPrimary })
        },
    )
    hud.holders?.top10Pct?.takeIf { it in 0.0..100.0 && hud.holders.count != 0L }?.let {
        val n = hud.holders.count?.takeIf { count -> count > 0 }?.coerceAtMost(10) ?: 10
        add(Metric("Top $n", String.format(Locale.US, "%.0f%%", it.coerceIn(0.0, 100.0)), if (it > 50 && !hud.isTrusted) Amber else TextPrimary))
    }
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
fun sourceAppName(source: String): String? = when (trade.scouter.app.data.SpottedSource.fromRequestSource(source)) {
    trade.scouter.app.data.SpottedSource.TELEGRAM -> "Telegram"
    trade.scouter.app.data.SpottedSource.X -> "X"
    else -> null
}

/** "4 tokens in your clipboard" and the like. */
fun listHeader(count: Int, source: String): String = when {
    source == SheetRequest.SOURCE_SCREENSHOT -> "$count tokens in your screenshot"
    source == SheetRequest.SOURCE_SELECTION -> "$count tokens in your selection"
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
    change == null || !change.isFinite() -> TextMuted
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
    val pnl = pnlUsd?.let { usd -> signedBagUsd(usd) + (pnlPct?.let { " (${signedPercent1(it)})" } ?: "") }
    return BagLine(holding, pnl, changeColor(pnlPct ?: pnlUsd), bag.stale)
}

/** Bag amounts, short so the HUD row never truncates: see [formatShortAmount]. */
fun formatBagAmount(amount: Double): String = formatShortAmount(BigDecimal.valueOf(amount))

/**
 * A token amount in about 4 significant digits, rounded down so it never overstates:
 * `2.557`, `0.4957`, `0.00001234`; whole and grouped from 1,000 (`1,234`); compact from a
 * million (`201.46M`, `1.20B`).
 */
fun formatShortAmount(value: BigDecimal): String {
    if (value.signum() == 0) return "0"
    val sign = if (value.signum() < 0) "\u2212" else ""
    val v = value.abs()
    return sign + when {
        v >= BILLION -> String.format(Locale.US, "%.2fB", v.divide(BILLION))
        v >= MILLION -> String.format(Locale.US, "%.2fM", v.divide(MILLION))
        v >= THOUSAND -> String.format(Locale.US, "%,d", v.setScale(0, RoundingMode.DOWN).toBigInteger())
        else -> v.round(MathContext(4, RoundingMode.DOWN)).stripTrailingZeros().toPlainString()
    }
}

private val THOUSAND = BigDecimal(1_000)
private val MILLION = BigDecimal(1_000_000)
private val BILLION = BigDecimal(1_000_000_000)

/** A quote amount in base units as `0.4957 USDC` ([formatShortAmount]); `—` when missing. */
fun shortAmountText(amount: BigInteger?, asset: Asset): String =
    if (amount == null) "\u2014" else "${formatShortAmount(amount.toUiAmount(asset.decimals))} ${asset.symbol}"

internal fun maxUnavailableText(bag: WalletBag?, spend: Asset): String {
    val balance = bag?.balanceUnits(spend) ?: return "Couldn’t refresh your balance. Try MAX again."
    if (balance.signum() == 0) return "This wallet has no ${spend.symbol} available for MAX."
    if (spend.mint == SOL_MINT && balance <= SOL_FEE_RESERVE_LAMPORTS) {
        return "Your ${orderAmountText(balance, spend)} balance is within the MAX reserve."
    }
    return "Couldn’t size this trade. Try MAX again."
}

internal fun shortfallText(shortfall: Shortfall): String = with(shortfall) {
    "You have ${orderAmountText(balance, spend)}. This trade needs ${orderAmountText(required, spend)} before fees."
}

/** A small remaining balance warrants a warning until the wallet-specific quote checks the route. */
internal fun solFeeNote(bag: WalletBag?, spend: Asset, amount: BigInteger?): String? {
    if (spend.mint != SOL_MINT || amount == null || amount.signum() <= 0) return null
    val balance = bag?.balanceUnits(spend) ?: return null
    val remaining = balance - amount
    if (remaining.signum() < 0 || remaining >= SOL_FEE_RESERVE_LAMPORTS) return null
    return "${orderAmountText(remaining, spend)} left before fees and account rent."
}

/** Keep every significant digit of the prepared order, including the minimum after slippage. */
internal fun orderAmountText(amount: BigInteger?, asset: Asset): String {
    val value = amount?.toUiAmount(asset.decimals) ?: return "—"
    return String.format(Locale.US, "%,.${value.scale().coerceAtLeast(0)}f %s", value, asset.symbol)
}

/** Price impact as `−0.17%` (two decimals, true minus); `—` when missing. */
fun impactText(percent: Double?): String {
    if (percent == null || !percent.isFinite()) return "\u2014"
    val formatted = String.format(Locale.US, "%.2f%%", percent)
    if (!BuildConfig.HAS_SCANNER && formatted == "-0.00%") return "0.00%"
    return formatted.replace('-', '\u2212')
}

/**
 * Bag dollars, never long: cents from $0.01 (`$0.49`, `$1,234.56`; a value that rounds to a
 * cent counts), `<$0.01` below that, `$0.00` for nothing, and compact from $100K (`$39.49M`).
 */
fun formatBagUsd(value: Double): String {
    val v = abs(value)
    if (v >= 100_000) return formatCompactUsd(v)
    if (v == 0.0) return "$0.00"
    val cents = BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP)
    return if (cents < CENT) "<$0.01" else String.format(Locale.US, "$%,.2f", cents)
}

private val CENT = BigDecimal("0.01")

/** `+$42.10` / `−$0.01` with a true minus. Under a cent it is just `<$0.01`: the colour and percent carry the sign. */
fun signedBagUsd(value: Double): String {
    val text = formatBagUsd(value)
    return when {
        text.startsWith("<") || value == 0.0 -> text
        value > 0.0 -> "+$text"
        else -> "\u2212$text"
    }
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
