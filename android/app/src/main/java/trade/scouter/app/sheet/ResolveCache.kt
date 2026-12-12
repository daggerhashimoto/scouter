package trade.scouter.app.sheet

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import trade.scouter.app.data.MAX_RESOLVE_BATCH
import trade.scouter.app.data.ResolveBatchItem
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.query

/**
 * App-scope `/v1/resolve` answers, keyed by [Detected.key] (cashtags case-insensitive, mints
 * exact), shared by the pill's copycat warning and the sheet's token list.
 *
 * - An answer is kept for [ttlMillis]. Errors, timeouts and `partial` answers (Jupiter down) are
 *   never kept: the caller treats those tokens as unknown, and a later lookup asks again.
 * - [resolve] sends only the tokens without a fresh answer, as one `/v1/resolve/batch` call.
 * - At most one batch is in flight, and batches start at least [minGapMillis] apart (Jupiter's
 *   window is tight): a caller waits for the running batch, then for the gap.
 * - The batch runs in [scope], so a caller cancelled mid-batch (the screen moved on) doesn't waste it.
 *
 * Main thread only. Queries are never logged; [onError] gets the failure only.
 */
class ResolveCache(
    private val scope: CoroutineScope,
    private val fetch: suspend (queries: List<String>) -> List<ResolveBatchItem>,
    private val now: () -> Long,
    private val ttlMillis: Long = TTL_MILLIS,
    private val minGapMillis: Long = MIN_GAP_MILLIS,
    private val onError: (Throwable) -> Unit = {},
) {
    private class Entry(val resolve: ResolveResponse, val at: Long)

    private val entries = LinkedHashMap<String, Entry>()
    private val mutex = Mutex()
    private var inFlight: Deferred<Map<String, ResolveResponse>>? = null
    private var lastBatchAt: Long? = null

    /** The fresh answer for [token], or null. Never fetches. */
    fun cached(token: Detected): ResolveResponse? {
        val e = entries[token.key] ?: return null
        if (now() - e.at !in 0 until ttlMillis) {
            entries.remove(token.key)
            return null
        }
        return e.resolve
    }

    /** Keeps an answer fetched elsewhere (the sheet's single resolve). Partial answers are dropped. */
    fun put(token: Detected, resolve: ResolveResponse) {
        if (resolve.partial) return
        entries.remove(token.key)
        entries[token.key] = Entry(resolve, now())
        if (entries.size > MAX_ENTRIES) {
            val t = now()
            entries.values.removeAll { t - it.at >= ttlMillis }
            while (entries.size > MAX_ENTRIES) entries.remove(entries.keys.first())
        }
    }

    /**
     * Answers for [tokens] by [Detected.key]: cached ones, plus one batch for the first
     * [MAX_RESOLVE_BATCH] distinct tokens without one. A token missing from the map is unknown.
     */
    suspend fun resolve(tokens: List<Detected>): Map<String, ResolveResponse> {
        var fetched: Map<String, ResolveResponse> = emptyMap()
        mutex.withLock {
            inFlight?.join() // a batch a cancelled caller left running; its answers land in the cache
            if (tokens.any { cached(it) == null }) {
                lastBatchAt?.let { last ->
                    val elapsed = now() - last
                    if (elapsed in 0 until minGapMillis) delay(minGapMillis - elapsed)
                }
                // A single-token sheet can populate the cache during the rate-limit wait.
                val missing = unseen(tokens)
                if (missing.isEmpty()) return@withLock
                lastBatchAt = now()
                val batch = scope.async { runBatch(missing) }
                inFlight = batch
                fetched = batch.await()
                inFlight = null
            }
        }
        return tokens.mapNotNull { t -> (cached(t) ?: fetched[t.key])?.let { t.key to it } }.toMap()
    }

    /** The distinct tokens a batch would send now. */
    fun unseen(tokens: List<Detected>): List<Detected> =
        tokens.distinctBy { it.key }.filter { cached(it) == null }.take(MAX_RESOLVE_BATCH)

    private suspend fun runBatch(tokens: List<Detected>): Map<String, ResolveResponse> {
        val items = try {
            fetch(tokens.map { it.query })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e)
            return emptyMap()
        }
        val out = HashMap<String, ResolveResponse>()
        tokens.zip(items).forEach { (token, item) ->
            val matches = when (token) {
                is Detected.Cashtag -> item.q.removePrefix("$").equals(token.symbol, ignoreCase = true)
                is Detected.Mint -> item.q == token.address
            }
            if (!matches) return@forEach
            val r = item.result ?: return@forEach
            out[token.key] = r
            put(token, r)
        }
        return out
    }

    companion object {
        const val TTL_MILLIS = 10 * 60_000L
        const val MIN_GAP_MILLIS = 1_500L
        private const val MAX_ENTRIES = 300
    }
}
