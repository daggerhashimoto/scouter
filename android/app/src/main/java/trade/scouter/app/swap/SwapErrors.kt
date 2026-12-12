package trade.scouter.app.swap

import com.solanamobile.seekerconnect.SeekerConnectException
import kotlinx.coroutines.CancellationException
import trade.scouter.app.data.SwapExecution
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.data.WorkerException

/** A rejected order and an unknown outcome after submission need different recovery actions. */
enum class SwapProblem(val message: String) {
    RETRY("Couldn't complete that. Try again in a moment."),
    UNKNOWN_RESULT("Swap status unknown. Check your wallet history before starting another swap."),
    PRICE_MOVED("The price moved. Get a fresh quote."),
    EXPIRED("The quote expired before it was sent. Get a fresh quote."),
    CHECK_WALLET("Check the connected wallet and your approval."),
    INSUFFICIENT_FUNDS("Jupiter reports insufficient funds for this amount in the connected wallet."),
    SOL_FOR_FEES("Jupiter reports too little SOL for this route’s network fees."),
    GASLESS_MINIMUM("This amount is below the minimum for a gasless swap."),
    MISSING_TOKEN_ACCOUNT("This route requires a token account your wallet doesn’t have. Get a new quote."),
}

/** A swap step that failed in a known way. [detail] is for logs, never shown as-is. */
class SwapFailure(val problem: SwapProblem, detail: String) : Exception(detail)

/**
 * Maps Jupiter, Worker and wallet errors to a [SwapProblem]. Unknown errors use [SwapProblem.RETRY].
 */
object SwapErrors {
    fun forExecution(result: SwapExecution): SwapProblem? {
        val code = result.codeInt
        if (code != null && code != 0) {
            if (result.status == "Success") return SwapProblem.UNKNOWN_RESULT
            return forExecuteCode(code)
        }
        if (result.status == "Failed" && code == null) return SwapProblem.RETRY
        return if (result.status == "Success" && !result.signature.isNullOrBlank() &&
            (result.code == null || code == 0)
        ) null else SwapProblem.UNKNOWN_RESULT
    }

    /** Jupiter Swap v2 /order defines different meanings for the same code on JupiterZ. */
    fun forOrderError(order: SwapOrder): SwapProblem = when (order.router?.lowercase()) {
        "metis", "dflow", "okx" -> when (order.errorCodeInt) {
            1 -> SwapProblem.INSUFFICIENT_FUNDS
            2 -> SwapProblem.SOL_FOR_FEES
            3 -> SwapProblem.GASLESS_MINIMUM
            else -> SwapProblem.RETRY
        }
        "jupiterz" -> when (order.errorCodeInt) {
            1 -> SwapProblem.INSUFFICIENT_FUNDS
            2 -> SwapProblem.MISSING_TOKEN_ACCOUNT
            else -> SwapProblem.RETRY
        }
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
