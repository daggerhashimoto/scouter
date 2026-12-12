package trade.scouter.app.sheet

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.swap.QuoteAsset

/** Sheet-scoped SOL/USDC prices. A superseded quote can stop waiting without cancelling the fetch. */
internal class QuotePrices(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val fetch: suspend (List<String>) -> PricesResponse,
    private val publish: (Map<String, Double?>) -> Unit,
    private val onError: (Exception) -> Unit,
) {
    private val mints = QuoteAsset.entries.map { it.mint }
    private var job: Job? = null
    private var fetchedAt: Long? = null
    private var values: Map<String, Double?> = emptyMap()

    fun price(mint: String): Double? =
        values[mint]?.takeIf { fetchedAt?.let { now() - it in 0 until PRICE_TTL_MS } == true }

    fun prefetch() {
        if (mints.any { price(it) == null }) request()
    }

    suspend fun get(mint: String): Double? {
        if (price(mint) == null) request().join()
        return price(mint)
    }

    private fun request(): Job = job?.takeIf { it.isActive } ?: scope.launch {
        val response = try {
            fetch(mints)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e)
            null
        }
        if (response != null && !response.stale) {
            values = mints.associateWith { response.prices[it]?.usd?.takeIf { p -> p.isFinite() && p > 0 } }
            fetchedAt = now()
        } else {
            values = emptyMap()
            fetchedAt = null
        }
        publish(values)
    }.also { job = it }
}

internal const val PRICE_TTL_MS = 20_000L
