package trade.scouter.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Jupiter `/swap/v2/order` response as relayed by the Worker, plus its `fairPrice` check.
 * Every field is defaulted: the Lab compares against `SwapOrder()` to spot a shape mismatch.
 * [errorCode] stays a [JsonElement] so an unexpected wire type never breaks decoding.
 * Jupiter also sends an undocumented top-level `error` string; it isn't modeled.
 */
@Serializable
data class SwapOrder(
    /** Base64 unsigned v0 transaction; null without a taker, empty when Jupiter couldn't build it. */
    val transaction: String? = null,
    val requestId: String? = null,
    val router: String? = null,
    val swapType: String? = null,
    val inputMint: String? = null,
    val outputMint: String? = null,
    /** Integer strings in base units. */
    val inAmount: String? = null,
    val outAmount: String? = null,
    val otherAmountThreshold: String? = null,
    val slippageBps: Int? = null,
    /** Already a percent (0.088 = 0.088 %). `priceImpactPct` is the same as a fraction and isn't used. */
    val priceImpact: Double? = null,
    val inUsdValue: Double? = null,
    val outUsdValue: Double? = null,
    val gasless: Boolean? = null,
    val errorCode: JsonElement? = null,
    val errorMessage: String? = null,
    val fairPrice: FairPrice? = null,
) {
    /** Jupiter's numeric `errorCode`, when present. */
    val errorCodeInt: Int? get() = (errorCode as? JsonPrimitive)?.intOrNull
}

/** Scouter's fair-price check: the quote valued at CoinGecko spot on both sides. */
@Serializable
data class FairPrice(
    val cgInputUsd: Double? = null,
    val cgOutputUsd: Double? = null,
    val quoteValueInUsd: Double? = null,
    val quoteValueOutUsd: Double? = null,
    /** Positive = quote worse than CoinGecko spot; negative = better. */
    val spreadBps: Double? = null,
    /** spreadBps > 300 (the Worker decides). */
    val warning: Boolean = false,
    val label: String = "Scouter fair-price check",
    val stale: Boolean = false,
    val mode: String? = null,
    val attribution: String? = null,
)

@Serializable
data class SwapExecuteRequest(val signedTransaction: String, val requestId: String)

/** Jupiter `/swap/v2/execute` result; `code` 0 means success, and failures also arrive as HTTP 200. */
@Serializable
data class SwapExecution(
    val status: String? = null,
    val code: JsonElement? = null,
    val signature: String? = null,
    val error: JsonElement? = null,
    val inputAmountResult: String? = null,
    val outputAmountResult: String? = null,
) {
    val codeInt: Int? get() = (code as? JsonPrimitive)?.intOrNull
}
