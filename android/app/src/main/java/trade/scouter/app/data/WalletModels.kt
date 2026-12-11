package trade.scouter.app.data

import kotlinx.serialization.Serializable

// DTOs for `GET /v1/wallet/:addr?mints=` ("Your bag"), coded against worker/API.md. Every field
// is nullable or defaulted, so a missing key never fails decoding; a failed decode hides the row.

/** The wallet's Solana holdings and P&L. `available` is false in public mode: show nothing. */
@Serializable
data class WalletResponse(
    val available: Boolean = false,
    /** Held tokens only, by value. With `mints`, a requested mint that is absent is not held (unless [truncated]). */
    val tokens: List<WalletToken> = emptyList(),
    val totalValueUsd: Double? = null,
    val totalHoldings: Int? = null,
    /** Upstream has more holdings than were scanned, so an absent mint is unknown rather than 0. */
    val truncated: Boolean = false,
    /** False when the P&L call failed: every P&L field is null this time. */
    val pnlAvailable: Boolean = false,
    /** ISO time CoinGecko last updated the balances. */
    val asOf: String? = null,
    val stale: Boolean = false,
    val mode: String? = null,
)

@Serializable
data class WalletToken(
    val mint: String = "",
    val symbol: String? = null,
    val name: String? = null,
    val decimals: Int? = null,
    val image: String? = null,
    /** UI units (already divided by 10^decimals), as a float from the Worker. */
    val amount: Double? = null,
    val priceUsd: Double? = null,
    val valueUsd: Double? = null,
    val change24h: Double? = null,
    /** P&L fields are null when unknown, e.g. a token received by transfer rather than swapped. */
    val avgBuyPriceUsd: Double? = null,
    val realizedPnlUsd: Double? = null,
    /** Scouter-derived from the amount held now, so it agrees with [pnlPct]. */
    val unrealizedPnlUsd: Double? = null,
    val pnlPct: Double? = null,
)

/**
 * Seeker identity from `GET /v1/identity/:addr`: Seeker Genesis Token (Token-2022 SGT) +
 * primary `.skr` domain. Every field is nullable or defaulted so decoding never fails.
 */
@Serializable
data class WalletIdentityResponse(
    /** True when the wallet holds an SGT, false when it does not, null when the RPC check failed. */
    val hasSgt: Boolean? = null,
    /** Primary `.skr` name (e.g. `alice.skr`), or null when absent or unchecked. */
    val skrDomain: String? = null,
    /** True when one of the two Solana RPC checks failed and the answer was not cached. */
    val partial: Boolean = false,
    val stale: Boolean = false,
    val mode: String? = null,
)
