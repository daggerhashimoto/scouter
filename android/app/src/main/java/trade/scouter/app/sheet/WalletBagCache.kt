package trade.scouter.app.sheet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import trade.scouter.app.data.WalletResponse

/**
 * App-scope "Your bag" source, so a sheet doesn't wait for its token before asking for balances
 * and a repeat open within [ttlMillis] needs no network at all.
 *
 * One whole-wallet `/v1/wallet/:addr` answer (no `mints`: up to 100 holdings) is fetched per
 * address and shared for [ttlMillis], the Worker's own cache time. [prefetch] starts it as soon as
 * the connected address is known; [bag] filters it locally for a token, and asks again with
 * `?mints=` only when one of [bagMints] is absent from a truncated answer. A failed fetch is not
 * cached. After a real swap, [onSwapped] drops the answer and, for [swapFloorMillis], only bags
 * CoinGecko updated since the swap count as current (see [bagIsCurrent]), in every sheet.
 * Main thread only. The address is never logged.
 */
class WalletBagCache(
    private val scope: CoroutineScope,
    private val fetch: suspend (wallet: String, mints: List<String>) -> WalletResponse,
    private val now: () -> Long = System::currentTimeMillis,
    private val ttlMillis: Long = TTL_MILLIS,
    private val swapFloorMillis: Long = SWAP_FLOOR_MILLIS,
) {
    private class Entry(val wallet: String, val fetchedAt: Long, val answer: Deferred<WalletResponse>)

    private var entry: Entry? = null
    private var swappedAt: Long? = null

    /** When a real swap landed, for [swapFloorMillis] after it; null otherwise. */
    val swappedAtMillis: Long?
        get() = swappedAt?.takeIf { now() - it in 0 until swapFloorMillis }

    /** Starts the whole-wallet fetch for [wallet] unless a fresh one is cached or in flight. */
    fun prefetch(wallet: String) {
        whole(wallet)
    }

    /**
     * The bag for [mint]: null in public mode. Throws what the fetch threw. A bag that isn't
     * current after a swap is returned as is; the caller polls with [refresh] between attempts.
     */
    suspend fun bag(wallet: String, mint: String, extraMints: List<String> = emptyList()): WalletBag? {
        val source = whole(wallet)
        val answer = source.answer.await()
        val wanted = (bagMints(mint) + extraMints).distinct()
        val response = if (needsMintsFallback(answer, wanted)) fetch(wallet, wanted) else answer
        return walletBag(wallet, mint, response)?.copy(fetchedAtMillis = source.fetchedAt)
    }

    /** A sheet can outlive its cached balance, including when another sheet has since refreshed it. */
    fun needsRefresh(bag: WalletBag): Boolean {
        val cached = freshEntry(bag.wallet) ?: return true
        return bag.stale || bag.fetchedAtMillis != cached.fetchedAt || !bagIsCurrent(bag, swappedAtMillis)
    }

    /** A long-lived sheet can outlast the cached response. Check again when MAX is tapped. */
    suspend fun bagForMax(wallet: String, mint: String): WalletBag? =
        bag(wallet, mint)?.takeIf { !it.stale && bagIsCurrent(it, swappedAtMillis) }

    /** Drops the cached answer, so the next [bag] fetches again. */
    fun refresh() {
        entry = null
    }

    /** A real swap changed the balances. */
    fun onSwapped(atMillis: Long) {
        swappedAt = atMillis
        entry = null
    }

    private fun freshEntry(wallet: String): Entry? =
        entry?.takeIf { it.wallet == wallet && now() - it.fetchedAt in 0 until ttlMillis }

    private fun whole(wallet: String): Entry {
        freshEntry(wallet)?.let { return it }
        // In the app scope: a sheet closing mid-fetch doesn't waste it, and the next sheet shares it.
        lateinit var created: Entry
        val answer = scope.async(start = CoroutineStart.LAZY) {
            try {
                val response = fetch(wallet, emptyList())
                if (response.stale && entry === created) entry = null
                response
            } catch (e: Throwable) {
                if (entry === created) entry = null // never cache a failure
                throw e
            }
        }
        created = Entry(wallet, now(), answer)
        entry = created
        answer.start()
        return created
    }

    companion object {
        /** The Worker caches each wallet for 30 s; an older answer would only be refetched from it. */
        const val TTL_MILLIS = 30_000L

        /** How long after a real swap pre-swap balances are refused: the bag poll's window, with margin. */
        const val SWAP_FLOOR_MILLIS = 5 * 60_000L
    }
}

/**
 * A whole-wallet answer covers at most 100 holdings. When it was cut short ([WalletResponse.truncated])
 * and lacks one of [wanted], that mint may still be held: ask for it with `?mints=`.
 */
fun needsMintsFallback(response: WalletResponse, wanted: List<String>): Boolean {
    if (!response.available || !response.truncated) return false
    val held = response.tokens.mapTo(HashSet()) { it.mint }
    return wanted.any { it !in held }
}
