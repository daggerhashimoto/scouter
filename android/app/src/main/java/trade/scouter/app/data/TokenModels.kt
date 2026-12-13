package trade.scouter.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// DTOs for the Worker's read routes, coded against worker/API.md. Every `| null` field there is
// nullable here with a default, so a missing key never fails decoding.

/** `GET /v1/resolve?q=`: ranked candidates with the copycat filter. */
@Serializable
data class ResolveResponse(
    val query: ResolveQuery,
    val candidates: List<Candidate> = emptyList(),
    val best: Candidate? = null,
    /** Number of COPYCAT candidates, computed live by the Worker. */
    val clonesFiltered: Int = 0,
    /** True when Jupiter was down and only the built-in canonical list answered. */
    val partial: Boolean = false,
    val mode: String? = null,
)

@Serializable
data class ResolveQuery(val kind: String, val value: String)

/**
 * `GET /v1/resolve/batch?q=`: one entry per item sent, in the same order. Exactly one of
 * [ResolveBatchItem.result] (the `/v1/resolve` body) and [ResolveBatchItem.error] is set.
 */
@Serializable
data class ResolveBatchResponse(val results: List<ResolveBatchItem> = emptyList(), val mode: String? = null)

@Serializable
data class ResolveBatchItem(val q: String, val result: ResolveResponse? = null, val error: ApiErrorDetail? = null)

@Serializable
data class Candidate(
    val mint: String,
    val symbol: String,
    val name: String,
    val icon: String? = null,
    val decimals: Int? = null,
    val isVerified: Boolean = false,
    val isCanonical: Boolean = false,
    val isToken2022: Boolean = false,
    val liquidityUsd: Double? = null,
    val priceUsd: Double? = null,
    val scouterCheck: Verification = Verification.UNVERIFIED,
)

@Serializable
enum class Verification { VERIFIED, UNVERIFIED, COPYCAT }

/** `GET /v1/token/:mint`: the HUD payload for one token. */
@Serializable
data class TokenHud(
    val mint: String,
    val symbol: String? = null,
    val name: String? = null,
    val image: String? = null,
    val decimals: Int? = null,
    val coingeckoCoinId: String? = null,
    val priceUsd: Double? = null,
    val change: PriceChange = PriceChange(),
    val volume24hUsd: Double? = null,
    val liquidityUsd: Double? = null,
    val fdvUsd: Double? = null,
    val marketCapUsd: Double? = null,
    val gtScore: Double? = null,
    /** true = still active, false = revoked, null = unknown. */
    val mintAuthority: Boolean? = null,
    val freezeAuthority: Boolean? = null,
    val isToken2022: Boolean? = null,
    val extensions: MintExtensions? = null,
    val txns24h: TopPoolTxns? = null,
    val holders: Holders? = null,
    val topPool: TopPool? = null,
    /** A pool reference could not be read. A confirmed empty list is different. */
    val poolUnavailable: Boolean = false,
    val timeframe: String? = null,
    /** tf codes worth offering for this token, in display order; null from a Worker before 1w/1mo. */
    val timeframes: List<String>? = null,
    /** `[t, o, h, l, c, v]` rows ascending by t (unix seconds). Use [candleList]. */
    val candles: List<List<Double>> = emptyList(),
    /** Analyst mode only. */
    val topHolders: List<TopHolder>? = null,
    /** Analyst mode only. */
    val topTraders: List<TopTrader>? = null,
    val isCanonical: Boolean = false,
    /** null = Jupiter unavailable. */
    val isVerified: Boolean? = null,
    val scouterCheck: ScouterCheck? = null,
    /** Some CoinGecko part is a cached copy served after an upstream error. */
    val stale: Boolean = false,
    val mode: String? = null,
    val attribution: String? = null,
) {
    /** Trusted tokens (canonical or Jupiter-verified) legitimately keep mint/freeze authority. */
    val isTrusted: Boolean get() = isCanonical || isVerified == true

    /** Well-formed, finite candles only; malformed or NaN rows are dropped. */
    val candleList: List<Candle> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        candles.mapNotNull { row ->
            if (row.size < 5) return@mapNotNull null
            val v = row.getOrElse(5) { 0.0 }
            if (!row[0].isFinite() || !row[1].isFinite() || !row[2].isFinite() || !row[3].isFinite() || !row[4].isFinite() || !v.isFinite()) {
                return@mapNotNull null
            }
            Candle(row[0].toLong(), row[1], row[2], row[3], row[4], v.coerceAtLeast(0.0))
        }
    }
}

data class Candle(val time: Long, val open: Double, val high: Double, val low: Double, val close: Double, val volume: Double)

@Serializable
data class PriceChange(
    val m5: Double? = null,
    val h1: Double? = null,
    val h6: Double? = null,
    val h24: Double? = null,
    val w1: Double? = null,
    val mo1: Double? = null,
)

@Serializable
data class Holders(
    val count: Long? = null,
    val top10Pct: Double? = null,
    val distribution: HolderDistribution? = null,
)

@Serializable
data class HolderDistribution(
    @SerialName("top_10") val top10: Double? = null,
    @SerialName("11_20") val from11To20: Double? = null,
    @SerialName("21_40") val from21To40: Double? = null,
    val rest: Double? = null,
)

@Serializable
data class TopPool(
    val address: String,
    val dex: String? = null,
    val name: String? = null,
    /** ISO-8601, e.g. `2026-02-11T11:43:11Z`. */
    val createdAt: String? = null,
)

@Serializable
data class TopHolder(
    val rank: Int? = null,
    val address: String,
    val label: String? = null,
    val amount: Double? = null,
    val percentage: Double? = null,
    val valueUsd: Double? = null,
)

@Serializable
data class TopTrader(
    val address: String,
    val label: String? = null,
    val realizedPnlUsd: Double? = null,
    val unrealizedPnlUsd: Double? = null,
    val totalBuyUsd: Double? = null,
    val totalSellUsd: Double? = null,
    val buyCount: Int? = null,
    val sellCount: Int? = null,
)

@Serializable
data class TopPoolTxns(
    val buys: Int = 0,
    val sells: Int = 0,
    val buyers: Int? = null,
    val sellers: Int? = null,
    val uniqueTraders: Int? = null,
)

@Serializable
data class MintExtensions(
    val transferFeeBps: Int? = null,
    val permanentDelegate: Boolean = false,
    val transferHook: Boolean = false,
    val defaultFrozen: Boolean = false,
)

/** Scouter's own verdict, built from CoinGecko and Jupiter inputs. Always shown as "Scouter check". */
@Serializable
data class ScouterCheck(
    val verdict: Verdict = Verdict.CAUTION,
    val reasons: List<String> = emptyList(),
    val label: String = "Scouter check",
)

@Serializable
enum class Verdict { SAFE, CAUTION, DANGER }

/** `GET /v1/prices?mints=`. Every requested mint is present, possibly with null values. */
@Serializable
data class PricesResponse(
    val prices: Map<String, TokenPrice> = emptyMap(),
    val stale: Boolean = false,
    val mode: String? = null,
    val attribution: String? = null,
)

@Serializable
data class TokenPrice(val usd: Double? = null, val change24h: Double? = null)

/** Body of every non-2xx Worker response. */
@Serializable
data class ApiErrorBody(val error: ApiErrorDetail)

@Serializable
data class ApiErrorDetail(val code: String, val message: String = "")
