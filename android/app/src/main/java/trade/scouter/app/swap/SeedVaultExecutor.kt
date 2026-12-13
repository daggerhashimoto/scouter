package trade.scouter.app.swap

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import trade.scouter.app.data.ScouterApi
import trade.scouter.app.data.WorkerException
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

/** The caller went away after signing and while waiting for the network. Preserve cancellation. */
internal class SubmissionInterrupted(cause: CancellationException) :
    CancellationException("Execution interrupted") {
    init { initCause(cause) }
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
    private val activeWallet: () -> String? = { taker },
) : SwapExecutor {

    override val isPaper: Boolean = false

    /** Re-quotes with the wallet as taker, so the confirm step shows the amounts that get signed. */
    override suspend fun prepare(quote: SwapTicket): SwapTicket {
        if (quote.practice || activeWallet() != taker || (quote.maxWallet != null && quote.maxWallet != taker) ||
            (quote.preparedFor != null && quote.preparedFor != taker)
        ) {
            throw SwapFailure(SwapProblem.CHECK_WALLET, "Account changed")
        }
        val amount = quote.inAmount ?: throw SwapFailure(SwapProblem.RETRY, "Quote has no input amount")
        val order = api.swapOrder(quote.input.mint, quote.output.mint, amount, taker)
        currentCoroutineContext().ensureActive()
        if (activeWallet() != taker) throw SwapFailure(SwapProblem.CHECK_WALLET, "Account changed")
        val prepared = quote.copy(order = order, preparedAtMillis = clock(), preparedFor = taker)
        if (order.transaction.isNullOrBlank() || order.requestId.isNullOrBlank() || !prepared.matchesOrder(amount)) {
            throw SwapFailure(
                SwapErrors.forOrderError(order),
                "No transaction: errorCode=${order.errorCode} ${order.errorMessage}",
            )
        }
        return prepared
    }

    override suspend fun execute(ticket: SwapTicket): SwapReceipt {
        val transaction = ticket.order.transaction?.takeIf { it.isNotBlank() }
        val requestId = ticket.order.requestId
        if (ticket.practice || transaction == null || requestId.isNullOrBlank() ||
            ticket.preparedFor != taker || activeWallet() != taker
        ) {
            throw SwapFailure(SwapProblem.CHECK_WALLET, "Order was not prepared for this account")
        }

        currentCoroutineContext().ensureActive()
        val unsignedBytes = runCatching { Base64.decode(transaction) }.getOrNull()
            ?: throw SwapFailure(SwapProblem.RETRY, "Order transaction was not valid base64")
        if (!TxInspector.verifyUnsignedSwap(unsignedBytes, taker, gasless = ticket.order.gasless == true)) {
            throw SwapFailure(SwapProblem.CHECK_WALLET, "Transaction header failed client-side verification")
        }
        val signed = signer.signTransaction(unsignedBytes)
        currentCoroutineContext().ensureActive()
        if (activeWallet() != taker || signed.isEmpty()) {
            throw SwapFailure(SwapProblem.CHECK_WALLET, "Account changed or signature missing")
        }
        val result = try {
            api.swapExecute(Base64.encode(signed), requestId)
        } catch (e: CancellationException) {
            throw SubmissionInterrupted(e)
        } catch (e: Exception) {
            // A lost response can mean the trade already landed. Never resubmit here.
            if (e is WorkerException && e.status in 400..499 && e.code in REJECTIONS) throw e
            throw SwapFailure(SwapProblem.UNKNOWN_RESULT, "No definitive execution response")
        }
        val problem = SwapErrors.forExecution(result)
        if (problem != null) throw SwapFailure(problem, "Execute failed: status=${result.status} code=${result.code} error=${result.error}")

        val inAmount = (result.inputAmountResult ?: ticket.order.inAmount)?.toBigIntegerOrNull()
        val outAmount = (result.outputAmountResult ?: ticket.order.outAmount)?.toBigIntegerOrNull()
        if (inAmount == null || outAmount == null || inAmount.signum() <= 0 || outAmount.signum() <= 0) {
            throw SwapFailure(SwapProblem.UNKNOWN_RESULT, "Execution returned invalid amounts")
        }
        return receiptFor(ticket, UUID.randomUUID().toString(), paper = false, inAmount, outAmount, clock(), result.signature)
    }

    private companion object {
        val REJECTIONS = setOf("UPSTREAM_JUPITER_REJECTED", "BAD_REQUEST", "RATE_LIMITED", "PAYLOAD_TOO_LARGE")
    }
}
