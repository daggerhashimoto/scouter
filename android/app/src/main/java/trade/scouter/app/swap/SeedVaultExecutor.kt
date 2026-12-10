package trade.scouter.app.swap

import trade.scouter.app.data.ScouterApi
import java.util.UUID
import kotlin.io.encoding.Base64

/**
 * Signs one unsigned transaction and returns the signed bytes. The sheet backs it with
 * Seeker Connect `signTransactions` in the host activity's scope. Kept as a seam so the
 * still-unverified wallet path can be swapped without touching the executor.
 */
fun interface TransactionSigner {
    suspend fun signTransaction(unsigned: ByteArray): ByteArray
}

/**
 * Real swap, mirroring the Lab spike: `/v1/swap/order` with [taker] → wallet signs →
 * `/v1/swap/execute`. If `signTransactions` fails on device, replace this class with one that
 * uses `signAndSendTransactions`; the [SwapExecutor] contract stays the same.
 */
class SeedVaultExecutor(
    private val api: ScouterApi,
    private val taker: String,
    private val signer: TransactionSigner,
    private val clock: () -> Long = System::currentTimeMillis,
) : SwapExecutor {

    override val isPaper: Boolean = false

    /** Re-quotes with the wallet as taker, so the confirm step shows the amounts that get signed. */
    override suspend fun prepare(quote: SwapTicket): SwapTicket {
        val amount = quote.inAmount ?: throw SwapFailure(SwapProblem.RETRY, "Quote has no input amount")
        val order = api.swapOrder(quote.input.mint, quote.output.mint, amount, taker)
        if (order.transaction.isNullOrBlank() || order.requestId == null) {
            throw SwapFailure(
                SwapErrors.forOrderError(order.errorCodeInt),
                "No transaction: errorCode=${order.errorCode} ${order.errorMessage}",
            )
        }
        return quote.copy(order = order, preparedAtMillis = clock())
    }

    override suspend fun execute(ticket: SwapTicket): SwapReceipt {
        val transaction = ticket.order.transaction?.takeIf { it.isNotBlank() }
        val requestId = ticket.order.requestId
        if (transaction == null || requestId == null) throw SwapFailure(SwapProblem.RETRY, "Ticket was not prepared")

        val signed = signer.signTransaction(Base64.decode(transaction))
        val result = api.swapExecute(Base64.encode(signed), requestId)
        val code = result.codeInt
        val problem = when {
            code != null -> SwapErrors.forExecuteCode(code)
            result.status == "Success" -> null
            else -> SwapProblem.RETRY
        }
        if (problem != null) throw SwapFailure(problem, "Execute failed: status=${result.status} code=${result.code} error=${result.error}")

        val inAmount = result.inputAmountResult?.toBigIntegerOrNull() ?: ticket.inAmount
        val outAmount = result.outputAmountResult?.toBigIntegerOrNull() ?: ticket.outAmount
        if (inAmount == null || outAmount == null) throw SwapFailure(SwapProblem.RETRY, "Execute returned no amounts")
        return receiptFor(ticket, UUID.randomUUID().toString(), paper = false, inAmount, outAmount, clock(), result.signature)
    }
}
