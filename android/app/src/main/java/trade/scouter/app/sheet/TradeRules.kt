package trade.scouter.app.sheet

import trade.scouter.app.BuildConfig
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.swap.SwapTicket
import kotlin.math.abs
import trade.scouter.app.data.TopHolder
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.PRESETS_USD
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.balanceToBaseUnits
import trade.scouter.app.swap.maxSpendUnits
import trade.scouter.app.swap.spendAsset
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.swap.usdToBaseUnits
import trade.scouter.app.ui.components.BadgeKind
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

// Pure rules behind the trade sheet's defaults, its no-dead-end state, the risky-swap hold, the
// receipt's exit and the top-holders bar. Unit-tested; nothing here touches the UI or the network.

/** The amount the default pay asset must cover when none is picked yet: the smallest preset ($1). */
val DEFAULT_TRADE_USD: BigDecimal = PRESETS_USD.first()

/**
 * What [asset] can spend from [bag], in USD at [prices]: the balance less the SOL fee reserve
 * (see [maxSpendUnits]). Zero when the wallet doesn't hold it or holds no more than the reserve;
 * null when its price is unknown.
 */
fun spendableUsd(bag: WalletBag, asset: QuoteAsset, prices: Map<String, Double?>): BigDecimal? {
    val units = maxSpendUnits(asset.asset, bag.amountOf(asset.mint)) ?: return BigDecimal.ZERO
    val price = prices[asset.mint]?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    return units.toUiAmount(asset.asset.decimals).multiply(BigDecimal.valueOf(price))
}

/**
 * The pay asset a Buy starts with, before the user picks one:
 * - no wallet connected: SOL;
 * - a wallet whose balances aren't known yet ([bag] null): null, keep what is shown;
 * - Prefer an asset that leaves the MAX reserve intact. Otherwise try an asset that covers
 *   the requested input before fees, then whichever has the larger MAX.
 * Only assets other than [tokenMint] are candidates, so a USDC sheet always pays with SOL.
 */
fun defaultPayAsset(
    walletConnected: Boolean,
    bag: WalletBag?,
    tokenMint: String?,
    usd: BigDecimal,
    prices: Map<String, Double?>,
): QuoteAsset? {
    val options = QuoteAsset.entries.filter { it.mint != tokenMint }
    options.singleOrNull()?.let { return it }
    if (!walletConnected) return QuoteAsset.SOL
    if (bag == null || bag.stale) return null
    val spendable = options.associateWith { spendableUsd(bag, it, prices) }
    options.firstOrNull { asset -> spendable[asset]?.let { it >= usd } == true }?.let { return it }
    options.firstOrNull { bag.coversInput(it, usd, prices) }?.let { return it }
    return options.maxWith(compareBy<QuoteAsset> { spendable[it] ?: BigDecimal.ZERO }.thenByDescending { it.ordinal })
}

/** One-tap ways out of a [Shortfall]. */
sealed interface ShortfallFix {
    /** Buy with the other pay asset, which covers the amount. */
    data class PayWith(val asset: QuoteAsset) : ShortfallFix

    /**
     * Spend everything spendable instead: about [usd] (null when it can't be priced). [payWith] set
     * means switch a Buy to that pay asset first (the current one has nothing spendable, or less).
     */
    data class UseMax(val usd: BigDecimal?, val payWith: QuoteAsset? = null) : ShortfallFix
}

/** An absent mint only means zero when the wallet scan was complete. */
internal fun WalletBag.balanceUnits(asset: Asset): BigInteger? {
    if (stale) return null
    val holding = holdings[asset.mint] ?: return if (truncated) null else BigInteger.ZERO
    if (holding.amount == 0.0) return BigInteger.ZERO
    return balanceToBaseUnits(holding.amount, asset.decimals)
}

private fun WalletBag.coversInput(pay: QuoteAsset, usd: BigDecimal, prices: Map<String, Double?>): Boolean {
    val input = usdToBaseUnits(usd, prices[pay.mint], pay.asset.decimals) ?: return false
    val balance = balanceUnits(pay.asset) ?: return false
    return input <= balance
}

/** The connected wallet can't cover the requested input, even before network costs. */
data class Shortfall(val spend: Asset, val balance: BigInteger, val required: BigInteger, val fix: ShortfallFix?)

/**
 * Whether the connected wallet can pay for a trade spending [spendUnits] (base units of the asset
 * it spends: the pay asset on a Buy, the token on a Sell). Null means fine, or unknown: no wallet,
 * incomplete balances, or nothing planned yet. MAX reserves SOL when suggesting a size. For an
 * explicit amount the wallet-specific order determines whether the route can be funded, including
 * any fees and rent. On a Buy the fix is the other pay asset if it covers [usd]; otherwise MAX of
 * whichever can spend more (the other pay asset only on a Buy); no fix when nothing is spendable.
 */
fun swapShortfall(
    walletConnected: Boolean,
    bag: WalletBag?,
    side: Side,
    token: Asset,
    pay: QuoteAsset,
    spendUnits: BigInteger?,
    usd: BigDecimal?,
    prices: Map<String, Double?>,
    tokenPriceUsd: Double?,
): Shortfall? {
    if (!walletConnected || bag == null || bag.mint != token.mint || spendUnits == null || spendUnits.signum() <= 0) return null
    val spend = spendAsset(side, token, pay)
    val balance = bag.balanceUnits(spend) ?: return null
    if (spendUnits <= balance) return null
    val other = if (side == Side.BUY) QuoteAsset.entries.firstOrNull { it != pay && it.mint != token.mint } else null
    val otherUsd = other?.let { spendableUsd(bag, it, prices) }
    if (other != null && usd != null && bag.coversInput(other, usd, prices)) {
        return Shortfall(spend, balance, spendUnits, ShortfallFix.PayWith(other))
    }
    val spendable = maxSpendUnits(spend, bag.amountOf(spend.mint)) ?: BigInteger.ZERO
    val price = if (side == Side.BUY) prices[pay.mint] else tokenPriceUsd
    val ownMax = if (spendable.signum() > 0) {
        ShortfallFix.UseMax(
            price?.takeIf { it.isFinite() && it > 0.0 }?.let { spendable.toUiAmount(spend.decimals).multiply(BigDecimal.valueOf(it)).cents() },
        )
    } else {
        null
    }
    val otherMax = if (other != null && otherUsd != null && otherUsd.signum() > 0) ShortfallFix.UseMax(otherUsd.cents(), other) else null
    val fix = when {
        ownMax == null -> otherMax
        otherMax == null -> ownMax
        (otherMax.usd ?: BigDecimal.ZERO) > (ownMax.usd ?: BigDecimal.ZERO) -> otherMax
        else -> ownMax
    }
    return Shortfall(spend, balance, spendUnits, fix)
}

private fun BigDecimal.cents(): BigDecimal = setScale(2, RoundingMode.DOWN)

internal enum class ImpactLevel { UNKNOWN, NORMAL, HIGH, EXTREME }

// Jupiter supplies percent units. These are presentation and review thresholds, never quote math.
internal val SwapTicket.impactLevel: ImpactLevel
    get() {
        val percent = order.priceImpact?.takeIf(Double::isFinite)?.let(::abs) ?: return ImpactLevel.UNKNOWN
        return when {
            percent >= 10.0 -> ImpactLevel.EXTREME
            percent > 3.0 -> ImpactLevel.HIGH
            else -> ImpactLevel.NORMAL
        }
    }

internal val SwapTicket.pausedForImpact: Boolean
    get() = !BuildConfig.HAS_SCANNER && impactLevel == ImpactLevel.EXTREME && !spotCheck(order.fairPrice).available

/** A real swap of a token with this badge needs the deliberate hold. Paper fill never does. */
fun requiresHold(badge: BadgeKind?): Boolean =
    badge == BadgeKind.DANGER || badge == BadgeKind.COPYCAT || badge == BadgeKind.COPYCAT_DANGER

/** A verdict that warns with a haptic when it lands on the HUD. */
fun warnsOnLanding(badge: BadgeKind?): Boolean = requiresHold(badge)

/** The receipt's primary button: back to the app underneath, or just close inside Scouter. */
enum class ReceiptExit(val label: String) {
    BACK_TO_CHAT("Back to chat"),
    BACK_TO_X("Back to X"),
    BACK("Back"),
    DONE("Done"),
}

/** Sources that open the sheet from Scouter's own tabs. */
private val IN_APP_SOURCES = setOf(
    SheetRequest.SOURCE_SANDBOX, SheetRequest.SOURCE_SANDBOX_HISTORY, SheetRequest.SOURCE_SEARCH, SheetRequest.SOURCE_SPOTTED,
)

/** Only name the destination when the source identifies the app beneath the sheet. */
fun receiptExit(source: String, ownTask: Boolean): ReceiptExit {
    if (!ownTask && source in IN_APP_SOURCES) return ReceiptExit.DONE
    return when (SpottedSource.fromRequestSource(source)) {
        SpottedSource.X -> ReceiptExit.BACK_TO_X
        SpottedSource.TELEGRAM -> ReceiptExit.BACK_TO_CHAT
        else -> ReceiptExit.BACK
    }
}

/** How concentrated the top holders are, for the bar's colour. */
enum class Concentration { LOW, MEDIUM, HIGH }

/**
 * The top-holders bar: up to ten shares of supply in percent, largest first, and what's left.
 * [largestLabel] is the payload's label for the largest holder, if it has one.
 */
data class HolderBar(
    val shares: List<Double>,
    val rest: Double,
    val largest: Double,
    val largestLabel: String?,
    val top: Double,
    val concentration: Concentration,
)

/**
 * The bar for [topHolders], or null to hide it (no payload, or no usable percentages). Shares over
 * 100 % in total (a bad payload) are scaled down to fit. HIGH: the largest holds 30 % or the top
 * ten 70 %; MEDIUM: 15 % or over 50 %; else LOW.
 */
fun holderBar(topHolders: List<TopHolder>?): HolderBar? {
    val ranked = topHolders.orEmpty()
        .filter { (it.percentage ?: 0.0).let { p -> p.isFinite() && p > 0.0 } }
        .sortedByDescending { it.percentage }
        .take(10)
    if (ranked.isEmpty()) return null
    val raw = ranked.map { it.percentage!! }
    val sum = raw.sum()
    val shares = if (sum > 100.0) raw.map { it * 100.0 / sum } else raw
    val top = shares.sum().coerceAtMost(100.0)
    val largest = shares.first()
    val concentration = when {
        largest >= 30.0 || top >= 70.0 -> Concentration.HIGH
        largest >= 15.0 || top > 50.0 -> Concentration.MEDIUM
        else -> Concentration.LOW
    }
    return HolderBar(shares, (100.0 - top).coerceAtLeast(0.0), largest, ranked.first().label?.trim()?.takeIf { it.isNotEmpty() }, top, concentration)
}
