package trade.scouter.app.swap

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/** One side of a swap: a mint with the symbol and decimals needed to show and convert amounts. */
@Serializable
data class Asset(val mint: String, val symbol: String, val decimals: Int)

@Serializable
enum class Side { BUY, SELL }

/** What the user pays with when buying, or receives when selling. */
enum class QuoteAsset(val asset: Asset) {
    SOL(Asset(SOL_MINT, "SOL", 9)),
    USDC(Asset(USDC_MINT, "USDC", 6)),
    ;

    val mint: String get() = asset.mint
}

const val SOL_MINT = "So11111111111111111111111111111111111111112"
const val USDC_MINT = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"

/** Preset trade sizes in USD. */
val PRESETS_USD: List<BigDecimal> = listOf(1L, 5L, 10L, 25L).map { BigDecimal.valueOf(it) }

/** Custom amounts above this are refused; Scouter is for quick, small trades. */
val MAX_USD: BigDecimal = BigDecimal.valueOf(10_000)

/**
 * USD → integer base units of an asset priced at [priceUsd]. Rounds down, so the swap never
 * spends more than the USD shown. Null when the price or decimals are missing, or the result is 0.
 */
fun usdToBaseUnits(usd: BigDecimal, priceUsd: Double?, decimals: Int?): BigInteger? {
    if (priceUsd == null || !priceUsd.isFinite() || priceUsd <= 0.0 || decimals == null || usd.signum() <= 0) return null
    val units = usd.divide(BigDecimal.valueOf(priceUsd), decimals, RoundingMode.DOWN).toBaseUnits(decimals)
    return units.takeIf { it.signum() > 0 }
}

/** Parses a typed USD amount (`12`, `12.50`, `$12`). Null when empty, not positive, or above [MAX_USD]. */
fun parseUsd(text: String): BigDecimal? {
    val cleaned = text.trim().removePrefix("$").replace(",", "").trim()
    val value = cleaned.toBigDecimalOrNull() ?: return null
    return value.takeIf { it.signum() > 0 && it <= MAX_USD }
}

/** Input/output mints and the input amount for a trade of [usd] worth of [token]. */
data class SwapLeg(val input: Asset, val output: Asset, val amount: BigInteger)

/**
 * Plans the order for a Buy (pay [quote], get [token]) or Sell (pay [token], get [quote]).
 * A Buy converts USD with the quote asset's price, a Sell with the token's. Null when that
 * price is missing, the amount rounds to 0, or [token] is the quote asset itself.
 */
fun planSwap(
    side: Side,
    token: Asset,
    tokenPriceUsd: Double?,
    quote: QuoteAsset,
    quotePriceUsd: Double?,
    usd: BigDecimal,
): SwapLeg? {
    if (token.mint == quote.mint) return null
    return when (side) {
        Side.BUY -> usdToBaseUnits(usd, quotePriceUsd, quote.asset.decimals)?.let { SwapLeg(quote.asset, token, it) }
        Side.SELL -> usdToBaseUnits(usd, tokenPriceUsd, token.decimals)?.let { SwapLeg(token, quote.asset, it) }
    }
}
