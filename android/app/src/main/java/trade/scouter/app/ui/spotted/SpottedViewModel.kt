package trade.scouter.app.ui.spotted

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.ScouterApp
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.priceBatches
import trade.scouter.app.lab.LabLog

/** Current prices for the Spotted rows, from `/v1/prices`. */
data class SpottedPrices(
    /** CoinGecko USD price by mint; a mint can map to null when CoinGecko has none. */
    val usd: Map<String, Double?> = emptyMap(),
    val refreshing: Boolean = false,
    /** Some CoinGecko price is a cached copy served after an upstream error. */
    val stale: Boolean = false,
    /** The last refresh failed for at least one batch; earlier prices are kept. */
    val failed: Boolean = false,
    val fetchedAtMillis: Long = 0,
)

/** Prices refresh when the tab is shown (if older than the Worker's cache) and on pull. Never polled. */
class SpottedViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScouterApp
    private val api = app.api
    private val store = app.spotted

    val entries: StateFlow<List<SpottedEntry>> = store.entries

    private val _prices = MutableStateFlow(SpottedPrices())
    val prices: StateFlow<SpottedPrices> = _prices.asStateFlow()

    private var refreshJob: Job? = null

    /** The tab came on screen: load the log, and refresh prices unless they are fresh and complete. */
    fun onShown() {
        viewModelScope.launch {
            val mints = store.load().map { it.mint }
            val current = _prices.value
            val fresh = System.currentTimeMillis() - current.fetchedAtMillis < FRESH_MS
            if (!fresh || mints.any { it !in current.usd }) refresh()
        }
    }

    /** Pull-to-refresh: always shows the spinner for a moment, even with nothing to fetch, so it never sticks. */
    fun pull() = refresh(pulled = true)

    /** Fetches every row's price, in batches of 30. Earlier prices are kept for any batch that fails. */
    private fun refresh(pulled: Boolean = false) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            if (pulled) _prices.update { it.copy(refreshing = true) }
            var result: PriceFetch? = null
            try {
                val batches = priceBatches(store.load().map { it.mint })
                if (batches.isNotEmpty()) {
                    _prices.update { it.copy(refreshing = true) }
                    result = fetch(batches)
                }
                // The indicator only hides after it has seen `refreshing` go true and then false.
                if (pulled) delay(MIN_SPINNER_MS - (System.currentTimeMillis() - startedAt))
            } finally {
                _prices.update { old ->
                    val r = result ?: return@update old.copy(refreshing = false)
                    old.copy(
                        usd = old.usd + r.usd,
                        refreshing = false,
                        stale = r.stale,
                        failed = r.failed,
                        fetchedAtMillis = if (r.failed) old.fetchedAtMillis else System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    private class PriceFetch(val usd: Map<String, Double?>, val stale: Boolean, val failed: Boolean)

    private suspend fun fetch(batches: List<List<String>>): PriceFetch {
        val usd = mutableMapOf<String, Double?>()
        var stale = false
        var failed = false
        for (batch in batches) {
            try {
                val response = api.prices(batch)
                response.prices.forEach { (mint, price) -> usd[mint] = price.usd }
                stale = stale || response.stale
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LabLog.error("Spotted prices", e)
                failed = true
            }
        }
        return PriceFetch(usd, stale, failed)
    }

    private companion object {
        /** The Worker caches prices for 20 s in public mode; refreshing sooner returns the same numbers. */
        const val FRESH_MS = 20_000L
        const val MIN_SPINNER_MS = 400L
    }
}
