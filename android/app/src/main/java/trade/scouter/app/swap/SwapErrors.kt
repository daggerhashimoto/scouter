package trade.scouter.app.swap

import com.solanamobile.seekerconnect.SeekerConnectException
import kotlinx.coroutines.CancellationException
import trade.scouter.app.data.WorkerException

/** Every swap failure collapses to one of three things the user can act on. */
enum class SwapProblem(val message: String) {
    RETRY("Couldn't complete that. Try again in a moment."),
    PRICE_MOVED("The price moved. Get a fresh quote."),
    EXPIRED("The quote expired before it was sent. Get a fresh quote."),
    CHECK_WALLET("Check your wallet: balance, SOL for fees, or the approval."),
}

/** A swap step that failed in a known way. [detail] is for logs, never shown as-is. */
class SwapFailure(val problem: SwapProblem, detail: String) : Exception(detail)

/**
 * Maps Jupiter, Worker and wallet errors to a [SwapProblem]. Codes are from Jupiter's Ultra
 * response docs (order `errorCode` 1–3, execute `code` 0 / -1…-5 / -1000… / -2000…);
 * anything unknown is [SwapProblem.RETRY].
 */
object SwapErrors {

    /** `/order` returned a quote but no transaction. */
    fun forOrderError(errorCode: Int?): SwapProblem = when (errorCode) {
        1, // Insufficient funds
        2, // Top up SOL for gas
        3, // Minimum amount for gasless
        -> SwapProblem.CHECK_WALLET
        else -> SwapProblem.RETRY
    }

    /** `/execute` result `code`; null for success (0). */
    fun forExecuteCode(code: Int): SwapProblem? = when (code) {
        0 -> null
        -1, // cached order missing or expired
        -1004, // invalid block height
        -1005, // "Transaction expired" (seen on device after a slow wallet approval)
        -2003, // RFQ quote expired
        -> SwapProblem.EXPIRED
        -2004, // rejected by the RFQ market maker
        SLIPPAGE_EXCEEDED,
        -> SwapProblem.PRICE_MOVED
        -2, // signed transaction invalid
        -3, // message bytes changed
        -1003, // not fully signed
        -1007, // wallet not supported for gasless
        -> SwapProblem.CHECK_WALLET
        else -> SwapProblem.RETRY // -1000/-1001/-1002/-1006, -2000/-2001/-2002/-2005, other program errors
    }

    /** Any exception thrown on the quote, prepare or execute path. */
    fun forThrowable(error: Throwable): SwapProblem = when (error) {
        is CancellationException -> SwapProblem.RETRY
        is SwapFailure -> error.problem
        is SeekerConnectException -> SwapProblem.CHECK_WALLET // the sheet shows walletMessage() for these instead
        is WorkerException -> SwapProblem.RETRY // rate limit, upstream 5xx/timeout, Jupiter rejecting the route
        else -> SwapProblem.RETRY // network and timeouts
    }

    /** Jupiter aggregator program `SlippageToleranceExceeded`. */
    private const val SLIPPAGE_EXCEEDED = 6001
}
