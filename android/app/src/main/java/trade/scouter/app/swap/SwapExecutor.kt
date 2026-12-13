package trade.scouter.app.swap

import kotlinx.serialization.Serializable
import trade.scouter.app.data.SwapOrder
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * A quote the user can fill: the Jupiter order plus what's needed to show and record it.
 * [order] is the display quote (no taker) until [SwapExecutor.prepare] swaps in the exact
 * order that executor will fill.
 */
data class SwapTicket(
    val side: Side,
    /** The token being scouted (output of a Buy, input of a Sell). */
    val token: Asset,
    val input: Asset,
    val output: Asset,
    val usd: BigDecimal,
    /** CoinGecko spot price of [token] when quoted. */
    val tokenPriceUsd: Double?,
    val order: SwapOrder,
    /** When [SwapExecutor.prepare] fetched [order] with the wallet as taker; null for display quotes. */
    val preparedAtMillis: Long? = null,
    /** Wallet that requested this executable order. Never copied into a receipt. */
    val preparedFor: String? = null,
    /** MAX comes from a specific wallet balance, even before requesting an executable order. */
    val maxWallet: String? = null,
    /** Stays attached even if a stale callback hands a Sandbox quote to a live executor. */
    val practice: Boolean = false,
) {
    val inAmount: BigInteger? get() = order.inAmount?.toBigIntegerOrNull()
    val outAmount: BigInteger? get() = order.outAmount?.toBigIntegerOrNull()

    /** Least the swap may return after slippage. */
    val minOutAmount: BigInteger? get() = order.otherAmountThreshold?.toBigIntegerOrNull()

    /** A quote must describe the exact input we asked for before we display or prepare it. */
    fun matchesOrder(amount: BigInteger): Boolean {
        val outputUnits = outAmount ?: return false
        return (order.errorCode == null || order.errorCodeInt == 0) &&
            order.inputMint == input.mint && order.outputMint == output.mint &&
            amount.signum() > 0 && amount.bitLength() <= 64 && inAmount == amount &&
            outputUnits.signum() > 0 && outputUnits.bitLength() <= 64 &&
            (order.otherAmountThreshold == null || minOutAmount?.let { it.signum() >= 0 && it <= outputUnits } == true)
    }
}

/** A filled swap, simulated ([paper]) or landed on chain ([signature] set). Amounts are base units. */
@Serializable
data class SwapReceipt(
    val id: String,
    val paper: Boolean,
    val side: Side,
    val token: Asset,
    val input: Asset,
    val output: Asset,
    val inAmount: String,
    val outAmount: String,
    /** USD per whole [token] implied by this fill; null without a USD value for the input. */
    val fillPriceUsd: Double? = null,
    val usdValue: Double? = null,
    val router: String? = null,
    val timeMillis: Long,
    val signature: String? = null,
)

/**
 * Fills a quote. The sheet always quotes without a wallet, then:
 * 1. [prepare] fixes the exact order to fill; the confirm step shows its amounts.
 * 2. [execute] fills that order and returns a receipt, or throws ([SwapFailure] for known problems).
 *
 * [PaperExecutor] (the default) records a simulated fill; [SeedVaultExecutor] re-quotes with the
 * wallet as taker, has the wallet sign, and submits. A `signAndSendTransactions` variant would be
 * another implementation of this interface; nothing else changes.
 */
interface SwapExecutor {
    val isPaper: Boolean

    suspend fun prepare(quote: SwapTicket): SwapTicket

    suspend fun execute(ticket: SwapTicket): SwapReceipt
}

/** Builds a receipt for [ticket] with the given final amounts. */
internal fun receiptFor(
    ticket: SwapTicket,
    id: String,
    paper: Boolean,
    inAmount: BigInteger,
    outAmount: BigInteger,
    timeMillis: Long,
    signature: String? = null,
): SwapReceipt {
    val usdIn = ticket.order.inUsdValue ?: ticket.order.fairPrice?.quoteValueInUsd
    val tokenUnits = when (ticket.side) {
        Side.BUY -> outAmount.toUiAmount(ticket.output.decimals)
        Side.SELL -> inAmount.toUiAmount(ticket.input.decimals)
    }
    val fillPrice = if (usdIn == null || tokenUnits.signum() == 0) {
        null
    } else {
        BigDecimal.valueOf(usdIn).divide(tokenUnits, 18, RoundingMode.HALF_UP).toDouble()
    }
    return SwapReceipt(
        id = id,
        paper = paper,
        side = ticket.side,
        token = ticket.token,
        input = ticket.input,
        output = ticket.output,
        inAmount = inAmount.toString(),
        outAmount = outAmount.toString(),
        fillPriceUsd = fillPrice,
        usdValue = usdIn,
        router = ticket.order.router,
        timeMillis = timeMillis,
        signature = signature,
    )
}
