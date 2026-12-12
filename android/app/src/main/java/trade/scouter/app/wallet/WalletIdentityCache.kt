package trade.scouter.app.wallet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import trade.scouter.app.data.WalletIdentityResponse

/**
 * App-scope Seeker identity cache (SGT + `.skr` domain).
 *
 * One `/v1/identity/:addr` answer is kept per address for [ttlMillis] (matching the Worker's
 * 10-minute cache). Failed and partial answers are never cached so the next visit retries.
 * Main thread only. Neither the address nor the resolved domain is logged here.
 */
class WalletIdentityCache(
    private val scope: CoroutineScope,
    private val fetch: suspend (wallet: String) -> WalletIdentityResponse,
    private val now: () -> Long = System::currentTimeMillis,
    private val ttlMillis: Long = TTL_MILLIS,
) {
    private class Entry(val wallet: String, val fetchedAt: Long, val answer: Deferred<WalletIdentityResponse>)

    private var entry: Entry? = null

    /** Returns the cached or newly fetched identity for [wallet]. Throws what [fetch] threw. */
    suspend fun get(wallet: String): WalletIdentityResponse {
        val cached = entry
        if (cached != null && cached.wallet == wallet && now() - cached.fetchedAt in 0 until ttlMillis) {
            return cached.answer.await()
        }
        lateinit var created: Entry
        val answer = scope.async(start = CoroutineStart.LAZY) {
            try {
                val res = fetch(wallet)
                if ((res.partial || res.stale) && entry === created) entry = null // never cache a degraded answer
                res
            } catch (e: Throwable) {
                if (entry === created) entry = null // never cache a failure
                throw e
            }
        }
        created = Entry(wallet, now(), answer)
        entry = created
        answer.start()
        return answer.await()
    }

    /** Drops any cached identity (e.g. on disconnect). */
    fun clear() {
        entry = null
    }

    companion object {
        /** Matches the Worker's 10-minute identity cache. */
        const val TTL_MILLIS = 10 * 60_000L
    }
}
