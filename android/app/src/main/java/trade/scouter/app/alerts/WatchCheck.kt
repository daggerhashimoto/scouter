package trade.scouter.app.alerts

import kotlinx.coroutines.CancellationException
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.data.priceBatches

/** A successful post is a submission to Android, not confirmation that it was read. */
internal data class WatchCheck(
    val total: Int,
    val checked: Int = 0,
    val posted: Int = 0,
    val paused: Boolean = false,
    val unposted: Int = 0,
) {
    val unavailable: Int get() = total - checked
    val complete: Boolean get() = total > 0 && !paused && unavailable == 0 && unposted == 0

    val message: String get() = when {
        total == 0 -> "No saved watches"
        paused -> "Notifications paused. Enable them to receive alerts."
        checked == 0 -> "Prices unavailable. Try again later."
        unposted > 0 -> "$checked checked · $posted sent · $unposted skipped"
        unavailable > 0 -> "$checked checked · $posted sent · $unavailable unavailable"
        posted > 0 -> "$checked checked · $posted sent"
        else -> "$checked checked · No new alerts"
    }
}

internal suspend fun checkWatches(
    store: PriceAlertStore,
    allowed: () -> Boolean,
    prices: suspend (List<String>) -> PricesResponse,
    post: (TriggeredAlert) -> Boolean,
): WatchCheck {
    val watches = store.load()
    if (watches.isEmpty()) return WatchCheck(0)
    if (!allowed()) return WatchCheck(watches.size, paused = true)
    val current = mutableMapOf<String, Double>()
    for (batch in priceBatches(watches.map { it.mint })) {
        val response = try {
            prices(batch)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            continue
        }
        if (!response.stale) for (mint in batch) {
            val price = response.prices[mint]?.usd ?: continue
            if (price.isFinite() && price > 0) current[mint] = price
        }
    }
    val now = System.currentTimeMillis()
    val hits = evaluateAlerts(watches, current, now)
    val posted = store.deliver(hits, now) { allowed() && post(it) }
    return WatchCheck(watches.size, current.size, posted, paused = !allowed(), unposted = hits.size - posted)
}
