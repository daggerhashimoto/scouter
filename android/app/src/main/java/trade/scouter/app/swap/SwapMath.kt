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
    if (priceUsd == null || !priceUsd.isFinite() || priceUsd <= 0.0 || decimals == null || decimals !in 0..255 || usd.signum() <= 0) return null
    val units = usd.divide(BigDecimal.valueOf(priceUsd), decimals, RoundingMode.DOWN).toBaseUnits(decimals)
    return units.takeIf { it.signum() > 0 && it.bitLength() <= 64 }
}

private val USD_INPUT = Regex("""(?:(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.[0-9]*)?|\.[0-9]+)""")
private val MIN_USD = BigDecimal("0.01")

/** Parse decimal dollars only. A misplaced separator must never silently change the amount. */
fun parseUsd(text: String): BigDecimal? {
    val cleaned = text.trim().removePrefix("$").trim()
    if (!USD_INPUT.matches(cleaned)) return null
    return cleaned.replace(",", "").toBigDecimalOrNull()?.takeIf { it in MIN_USD..MAX_USD }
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

// --- MAX: spend a wallet balance in exact base units, beside the USD path above ---

/**
 * SOL that MAX never spends: 0.01 SOL (10,000,000 lamports). A swap from SOL pays the network
 * fee and Jupiter's priority fee (well under 0.001 SOL), may pay rent for the output token's
 * account (about 0.00204 SOL, more for Token-2022) and for a temporary wSOL account (refunded
 * after the swap), and the wallet must keep enough SOL to stay rent-exempt and pay for its next
 * transaction, such as selling back. 0.01 SOL covers all of that with margin; spending the last
 * lamport would make the order fail instead.
 */
val SOL_FEE_RESERVE_LAMPORTS: BigInteger = BigInteger.valueOf(10_000_000)

/** Below this many base units a float balance converts exactly (its error stays under half a unit). */
private val EXACT_UNITS_LIMIT: BigDecimal = BigDecimal(BigInteger.ONE.shiftLeft(51))

/** Above [EXACT_UNITS_LIMIT], this many ulps-worth of base units are held back so a float can't overshoot. */
private val INEXACT_MARGIN_DIVISOR: BigDecimal = BigDecimal(BigInteger.ONE.shiftLeft(50))

/**
 * A balance in UI units, as the Worker's float `amount`, → integer base units. No USD round trip.
 * Exact up to 2^51 base units (2.2 billion at 6 decimals): the float's relative error is under
 * 2^-52, so rounding to the nearest unit recovers the integer balance. Above that the float can't
 * hold every unit, so it rounds down and holds back about 2^-50 of the balance: a little dust, but
 * an order never asks for more than the wallet has. Null when unknown, not finite, or not positive.
 */
fun balanceToBaseUnits(amount: Double?, decimals: Int?): BigInteger? {
    if (amount == null || !amount.isFinite() || amount <= 0.0 || decimals == null || decimals !in 0..255) return null
    val scaled = BigDecimal.valueOf(amount).movePointRight(decimals)
    val units = if (scaled < EXACT_UNITS_LIMIT) {
        scaled.setScale(0, RoundingMode.HALF_UP).toBigIntegerExact()
    } else {
        val margin = scaled.divide(INEXACT_MARGIN_DIVISOR, 0, RoundingMode.CEILING)
        scaled.subtract(margin).setScale(0, RoundingMode.DOWN).toBigIntegerExact()
    }
    return units.takeIf { it.signum() > 0 && it.bitLength() <= 64 }
}

/**
 * The most of [input] a MAX swap spends from a [balance] in UI units: all of it, less
 * [SOL_FEE_RESERVE_LAMPORTS] when [input] is SOL. Converts with [input]'s decimals. Null when
 * the balance is unknown or nothing is left to spend.
 */
fun maxSpendUnits(input: Asset, balance: Double?): BigInteger? {
    val units = balanceToBaseUnits(balance, input.decimals) ?: return null
    val spendable = if (input.mint == SOL_MINT) units - SOL_FEE_RESERVE_LAMPORTS else units
    return spendable.takeIf { it.signum() > 0 }
}

/** The asset a trade spends: the quote asset on a Buy, the token on a Sell. */
fun spendAsset(side: Side, token: Asset, quote: QuoteAsset): Asset = if (side == Side.BUY) quote.asset else token

/**
 * Plans a MAX order: a Buy spends the [quote] balance, a Sell the [token] balance (decimals from
 * [token], i.e. the token payload). [balance] is that spent asset's balance in UI units. Null when
 * it is unknown or too small, or [token] is the quote asset itself.
 */
fun planMaxSwap(side: Side, token: Asset, quote: QuoteAsset, balance: Double?): SwapLeg? {
    if (token.mint == quote.mint) return null
    val input = spendAsset(side, token, quote)
    val units = maxSpendUnits(input, balance) ?: return null
    return when (side) {
        Side.BUY -> SwapLeg(quote.asset, token, units)
        Side.SELL -> SwapLeg(token, quote.asset, units)
    }
}

/** USD value of a leg's input at [inputPriceUsd], for a MAX ticket (it has no typed USD amount). Zero when unpriced. */
fun legUsdEstimate(leg: SwapLeg, inputPriceUsd: Double?): BigDecimal {
    if (inputPriceUsd == null || !inputPriceUsd.isFinite() || inputPriceUsd <= 0.0) return BigDecimal.ZERO
    return leg.amount.toUiAmount(leg.input.decimals).multiply(BigDecimal.valueOf(inputPriceUsd)).setScale(2, RoundingMode.DOWN)
}
