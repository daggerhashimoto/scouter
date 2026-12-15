package trade.scouter.app.alerts

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import trade.scouter.app.data.ScouterJson
import trade.scouter.app.data.percentSince
import trade.scouter.app.data.readHistory
import trade.scouter.app.data.replaceAtomically
import java.io.File
import kotlin.math.abs

/**
 * One price-move watch alert on a Solana token (default ±10% move from [anchorPriceUsd]).
 * Persisted locally in `price_alerts.json` (excluded from Android cloud backup).
 */
@Serializable
data class PriceAlert(
    val mint: String,
    val symbol: String? = null,
    val anchorPriceUsd: Double,
    val thresholdPct: Double = DEFAULT_THRESHOLD_PCT,
    val createdAtMillis: Long,
    val lastNotifiedMillis: Long = 0L,
)

data class TriggeredAlert(
    val alert: PriceAlert,
    val currentPriceUsd: Double,
    val movePct: Double,
)

const val DEFAULT_THRESHOLD_PCT = 10.0
const val ALERT_COOLDOWN_MS = 60 * 60 * 1000L // 1 hour between alerts for the same mint
const val MAX_ALERTS = 30

/**
 * Evaluates all active [alerts] against fresh CoinGecko spot [prices].
 * Pure function so it is unit-tested on the JVM without Android framework classes.
 */
fun evaluateAlerts(
    alerts: List<PriceAlert>,
    prices: Map<String, Double?>,
    nowMillis: Long,
    cooldownMs: Long = ALERT_COOLDOWN_MS,
): List<TriggeredAlert> = alerts.mapNotNull { alert ->
    if (!alert.anchorPriceUsd.isFinite() || alert.anchorPriceUsd <= 0.0) return@mapNotNull null
    if (alert.lastNotifiedMillis > 0L && nowMillis - alert.lastNotifiedMillis in 0 until cooldownMs) return@mapNotNull null
    val current = prices[alert.mint]?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
    val move = percentSince(alert.anchorPriceUsd, current) ?: return@mapNotNull null
    if (abs(move) >= alert.thresholdPct) TriggeredAlert(alert, current, move) else null
}

/** Local store of active price alerts. */
class PriceAlertStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val serializer = ListSerializer(PriceAlert.serializer())
    private var loaded = false

    private val _alerts = MutableStateFlow<List<PriceAlert>>(emptyList())
    val alerts: StateFlow<List<PriceAlert>> = _alerts.asStateFlow()

    suspend fun load(): List<PriceAlert> = mutex.withLock { ensureLoaded() }

    /** Standard asks before adding a watch. Never toggle an existing watch off or silently evict one. */
    internal suspend fun save(alert: PriceAlert): Boolean = mutex.withLock {
        val current = ensureLoaded()
        if (current.any { it.mint == alert.mint }) return@withLock true
        if (current.size >= MAX_ALERTS) return@withLock false
        require(alert.anchorPriceUsd.isFinite() && alert.anchorPriceUsd > 0 && alert.mint.isNotBlank())
        write(listOf(alert) + current)
        true
    }

    internal suspend fun clear() = mutex.withLock {
        ensureLoaded()
        write(emptyList())
    }

    // Revalidate under the same lock as save/remove. A concurrent job, a stopped watch or a
    // changed reference must not consume a move twice. No network work happens under this lock.
    internal suspend fun deliver(
        hits: List<TriggeredAlert>,
        now: Long,
        post: (TriggeredAlert) -> Boolean,
    ): Int = mutex.withLock {
        if (hits.isEmpty()) return@withLock 0
        val current = ensureLoaded()
        val relevant = hits.associateBy { it.alert }
        var posted = 0
        withContext(io + NonCancellable) {
            val next = current.map { alert ->
                val hit = relevant[alert] ?: return@map alert
                if (!post(hit)) return@map alert
                posted++
                alert.copy(anchorPriceUsd = hit.currentPriceUsd, lastNotifiedMillis = now)
            }
            if (posted > 0) write(next)
        }
        posted
    }

    /** Toggles a watch alert for [mint]. Returns true when an alert is now active, false when removed. */
    suspend fun toggle(
        mint: String,
        symbol: String?,
        priceUsd: Double,
        thresholdPct: Double = DEFAULT_THRESHOLD_PCT,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = mutex.withLock {
        val current = ensureLoaded()
        val exists = current.any { it.mint == mint }
        val next = if (exists) {
            current.filterNot { it.mint == mint }
        } else {
            val fresh = PriceAlert(mint, symbol, priceUsd, thresholdPct, nowMillis)
            (listOf(fresh) + current.filterNot { it.mint == mint }).take(MAX_ALERTS)
        }
        write(next)
        !exists
    }

    suspend fun remove(mint: String) = mutex.withLock {
        val current = ensureLoaded()
        val next = current.filterNot { it.mint == mint }
        if (next.size == current.size) return@withLock
        write(next)
    }

    /** Updates anchor price and cooldown timestamp after notifying so the next move is measured cleanly. */
    suspend fun markNotified(triggered: List<TriggeredAlert>, nowMillis: Long = System.currentTimeMillis()) = mutex.withLock {
        if (triggered.isEmpty()) return@withLock
        val byMint = triggered.associateBy { it.alert.mint }
        val current = ensureLoaded()
        val next = current.map { alert ->
            val hit = byMint[alert.mint] ?: return@map alert
            alert.copy(anchorPriceUsd = hit.currentPriceUsd, lastNotifiedMillis = nowMillis)
        }
        write(next)
    }

    private suspend fun ensureLoaded(): List<PriceAlert> {
        if (!loaded) {
            _alerts.value = withContext(io) {
                file.readHistory(serializer).filter { it.mint.isNotBlank() && it.anchorPriceUsd > 0.0 }.distinctBy { it.mint }
            }
            loaded = true
        }
        return _alerts.value
    }

    private suspend fun write(next: List<PriceAlert>) {
        withContext(io) {
            file.replaceAtomically { it.writeText(ScouterJson.encodeToString(serializer, next)) }
            _alerts.value = next
        }
    }
}
