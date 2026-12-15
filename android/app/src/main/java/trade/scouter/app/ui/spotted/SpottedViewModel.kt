package trade.scouter.app.ui.spotted

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.ScouterApp
import trade.scouter.app.BuildConfig
import trade.scouter.app.alerts.PriceAlertJobService
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.priceBatches
import trade.scouter.app.lab.LabLog
import java.io.IOException
import kotlin.time.TimeSource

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
    val watchedMints: StateFlow<Set<String>> = app.alerts.alerts
        .map { list -> list.mapTo(HashSet()) { it.mint } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _prices = MutableStateFlow(SpottedPrices())
    val prices: StateFlow<SpottedPrices> = _prices.asStateFlow()

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = app.alerts.load()
            PriceAlertJobService.syncSchedule(app, loaded.size)
        }
    }

    /** Toggles a ±10% CoinGecko price-move push alert for this Spotted token. */
    fun toggleAlert(entry: SpottedEntry, currentPriceUsd: Double?) {
        val anchor = currentPriceUsd?.takeIf { it.isFinite() && it > 0.0 }
            ?: entry.firstPriceUsd?.takeIf { it.isFinite() && it > 0.0 }
            ?: return
        viewModelScope.launch {
            app.alerts.toggle(entry.mint, entry.symbol, anchor)
            PriceAlertJobService.syncSchedule(app, app.alerts.alerts.value.size)
        }
    }

    fun remove(mint: String) {
        viewModelScope.launch {
            store.remove(mint)
            // Standard manages saved watches separately from individual history records.
            if (!BuildConfig.HAS_SCANNER) return@launch
            app.alerts.remove(mint)
            PriceAlertJobService.syncSchedule(app, app.alerts.alerts.value.size)
        }
    }

    /** The tab came on screen: load the log, and refresh prices unless they are fresh and complete. */
    fun onShown() = refresh()

    /** Pull-to-refresh: always shows the spinner for a moment, even with nothing to fetch, so it never sticks. */
    fun pull() = refresh(pulled = true)

    /** Fetches every row's price, in batches of 30. Earlier prices are kept for any batch that fails. */
    private fun refresh(pulled: Boolean = false) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val startedAt = TimeSource.Monotonic.markNow()
            val current = _prices.value
            if (pulled) _prices.update { it.copy(refreshing = true) }
            try {
                val mints = store.load().map { it.mint }
                val fresh = System.currentTimeMillis() - current.fetchedAtMillis in 0 until FRESH_MS
                if (!pulled && !current.failed && fresh && current.usd.keys == mints.toSet()) return@launch
                if (mints.isNotEmpty()) _prices.update { it.copy(refreshing = true) }
                val result = fetchSpottedPrices(mints, current.usd, { LabLog.error("Spotted prices", it) }, api::prices)
                // The indicator only hides after it has seen `refreshing` go true and then false.
                if (pulled) delay(MIN_SPINNER_MS - startedAt.elapsedNow().inWholeMilliseconds)
                _prices.value = result.copy(
                    fetchedAtMillis = if (result.failed) current.fetchedAtMillis else System.currentTimeMillis(),
                )
            } catch (e: IOException) {
                LabLog.error("Spotted history", e)
                _prices.update { it.copy(failed = true) }
            } finally {
                _prices.update { if (it.refreshing) it.copy(refreshing = false) else it }
            }
        }
    }

    private companion object {
        /** The Worker caches prices for 20 s in public mode; refreshing sooner returns the same numbers. */
        const val FRESH_MS = 20_000L
        const val MIN_SPINNER_MS = 400L
    }
}

/** Limit pressure on the shared client. A failed batch keeps only its own still-visible prices. */
internal suspend fun fetchSpottedPrices(
    mints: List<String>,
    previous: Map<String, Double?>,
    onError: (Exception) -> Unit = {},
    fetch: suspend (List<String>) -> PricesResponse,
): SpottedPrices = coroutineScope {
    val usd = mutableMapOf<String, Double?>()
    var stale = false
    var failed = false
    for (group in priceBatches(mints).chunked(3)) {
        val results = group.map { batch ->
            async {
                try {
                    fetch(batch)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onError(e)
                    null
                }
            }
        }.awaitAll()
        group.zip(results).forEach { (batch, response) ->
            if (response?.stale == true) stale = true
            for (mint in batch) {
                val price = response?.prices?.get(mint)
                if (price != null) {
                    usd[mint] = price.usd
                } else {
                    failed = true
                    if (mint in previous) usd[mint] = previous[mint]
                }
            }
        }
    }
    SpottedPrices(usd, stale = stale, failed = failed)
}
