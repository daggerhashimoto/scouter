package trade.scouter.app.swap

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import trade.scouter.app.data.ScouterJson
import java.io.File
import java.util.UUID

/** Paper fills as a JSON array in one file, newest last. Keeps the last [maxFills]. */
class PaperFillStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val maxFills: Int = 200,
) {
    private val mutex = Mutex()
    private val serializer = ListSerializer(SwapReceipt.serializer())

    suspend fun all(): List<SwapReceipt> = mutex.withLock { withContext(io) { read() } }

    suspend fun add(receipt: SwapReceipt) = mutex.withLock {
        withContext(io) {
            val fills = (read() + receipt).takeLast(maxFills)
            // Write to a sibling and rename, so a crash mid-write never leaves a torn file.
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(ScouterJson.encodeToString(serializer, fills))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    /** A missing or unreadable file reads as empty rather than failing the fill. */
    private fun read(): List<SwapReceipt> =
        if (!file.isFile) emptyList() else runCatching { ScouterJson.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyList())
}

/** The default executor: records the quote as a simulated fill. No wallet, no funds moved. */
class PaperExecutor(
    private val store: PaperFillStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : SwapExecutor {

    override val isPaper: Boolean = true

    override suspend fun prepare(quote: SwapTicket): SwapTicket = quote

    override suspend fun execute(ticket: SwapTicket): SwapReceipt {
        val inAmount = ticket.inAmount
        val outAmount = ticket.outAmount
        if (inAmount == null || outAmount == null || outAmount.signum() <= 0) {
            throw SwapFailure(SwapProblem.RETRY, "Quote has no amounts")
        }
        val receipt = receiptFor(ticket, newId(), paper = true, inAmount, outAmount, clock())
        store.add(receipt)
        return receipt
    }
}
