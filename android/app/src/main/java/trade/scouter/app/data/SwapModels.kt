package trade.scouter.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Jupiter `/swap/v2/order` response as relayed by the Worker, plus its `fairPrice` check.
 * Fields whose wire type isn't pinned down yet are [JsonElement] so a mismatch never
 * breaks decoding of the fields that matter ([transaction], [requestId]).
 */
@Serializable
data class SwapOrder(
    /** Base64 unsigned v0 transaction; null or empty when no route or no taker. */
    val transaction: String? = null,
    val requestId: String? = null,
    val router: String? = null,
    val inAmount: String? = null,
    val outAmount: String? = null,
    val errorCode: JsonElement? = null,
    val errorMessage: String? = null,
    val fairPrice: JsonElement? = null,
)

@Serializable
data class SwapExecuteRequest(val signedTransaction: String, val requestId: String)

/** Jupiter `/swap/v2/execute` result; `code` 0 means success. */
@Serializable
data class SwapExecution(
    val status: String? = null,
    val code: JsonElement? = null,
    val signature: String? = null,
    val error: JsonElement? = null,
)
