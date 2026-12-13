package trade.scouter.app.sheet

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.MAX_RESOLVE_BATCH
import trade.scouter.app.data.ResolveBatchItem
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.Verification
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
 * - Explicit requests can finish in [scope]. Automatic lookups are cancelled with the pill.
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
    private var verified: Map<String, List<Candidate>> = emptyMap()
    private var indexedUntil = Long.MIN_VALUE
    private var indexedAt = Long.MIN_VALUE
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
        return reconcile(e.resolve)
    }

    /** Derive labels at read time. A later ticker can strengthen a cached mint without
     * rewriting the original response or extending the lifetime of either result. */
    private fun verifiedBySymbol(): Map<String, List<Candidate>> {
        val time = now()
        if (time in indexedAt until indexedUntil) return verified
        indexedAt = time
        entries.values.removeAll { time - it.at !in 0 until ttlMillis }
        indexedUntil = (entries.values.minOfOrNull { it.at } ?: time) + ttlMillis
        verified = entries.values.asSequence().flatMap { it.resolve.candidates }
            .filter { it.scouterCheck == Verification.VERIFIED && it.symbol.isNotBlank() }
            .groupBy { normalizedSymbol(it.symbol) }
            .mapValues { (_, group) -> group.distinctBy { it.mint } }
        return verified
    }

    private fun reconcile(raw: ResolveResponse): ResolveResponse {
        val known = verifiedBySymbol()
        val candidates = raw.candidates.map { candidate ->
            val matches = known[normalizedSymbol(candidate.symbol)].orEmpty()
            when {
                candidate.scouterCheck == Verification.VERIFIED || matches.isEmpty() -> candidate
                else -> matches.firstOrNull { it.mint == candidate.mint } ?: candidate.copy(scouterCheck = Verification.COPYCAT)
            }
        }
        val exact = if (raw.query.kind == "ticker") known[normalizedSymbol(raw.query.value)].orEmpty() else emptyList()
        val choices = if (exact.size > 1) (candidates + exact).distinctBy { it.mint } else candidates
        val best = choices.firstOrNull { it.mint == raw.best?.mint }?.takeIf {
            raw.query.kind == "mint" || (exact.size < 2 && it.scouterCheck != Verification.COPYCAT)
        }
        return raw.copy(candidates = choices, best = best, clonesFiltered = choices.count { it.scouterCheck == Verification.COPYCAT && it != best })
    }

    /** Only a deliberate inspection does an extra symbol check. Shared batches pace
     * simultaneous taps. Absence, ambiguity and a failed provider are distinct outcomes. */
    internal suspend fun inspect(candidate: Candidate): List<Candidate>? {
        val symbol = normalizedSymbol(candidate.symbol)
        if (!CHECKABLE.matches(symbol)) return null
        val ticker = Detected.Cashtag(symbol)
        val known = verifiedBySymbol()[symbol].orEmpty()
        if (known.isNotEmpty()) return known
        val page = withTimeoutOrNull(4_500) { resolve(listOf(ticker))[ticker.key] } ?: return null
        return page.takeUnless { it.partial }?.verifiedFor(symbol)
    }

    /** Check both pieces of evidence again before acting on a long-lived comparison. */
    internal fun isCurrent(pair: MintComparison): Boolean {
        val address = Detected.Mint(pair.supplied.mint)
        val original = cached(address)?.let { autoPick(it, address) } ?: return false
        val matches = verifiedBySymbol()[normalizedSymbol(original.symbol)].orEmpty()
        return compareMints(original, matches)?.verified?.mint == pair.verified.mint
    }

    /** Partial answers are dropped. */
    fun put(token: Detected, resolve: ResolveResponse) {
        if (resolve.partial) return
        indexedUntil = Long.MIN_VALUE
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
    suspend fun resolve(tokens: List<Detected>, keepInFlight: Boolean = true): Map<String, ResolveResponse> {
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
                if (keepInFlight) {
                    val batch = scope.async { runBatch(missing) }
                    inFlight = batch
                    fetched = batch.await()
                    inFlight = null
                } else {
                    fetched = runBatch(missing)
                }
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
        private val CHECKABLE = Regex("[A-Z0-9]{1,12}")
        const val TTL_MILLIS = 10 * 60_000L
        const val MIN_GAP_MILLIS = 1_500L
        private const val MAX_ENTRIES = 300
    }
}
