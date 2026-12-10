package trade.scouter.app.scanner

import com.funkatronics.encoders.Base58

/** A token reference found in on-screen or shared text. */
sealed interface Detected {
    /** Identity for dedupe: cashtags compare case-insensitively, mints exactly. */
    val key: String

    /** `$TICKER` as written (case preserved, e.g. `TSLAx`). */
    data class Cashtag(val symbol: String) : Detected {
        override val key: String get() = "$" + symbol.uppercase()
    }

    /** A base58 string that decodes to exactly 32 bytes (a Solana address). */
    data class Mint(val address: String) : Detected {
        override val key: String get() = address
    }
}

/**
 * Finds `$TICKER` cashtags and Solana mint candidates in text, on-device only.
 * Pure Kotlin so it runs (and is tested) on the JVM.
 */
object TokenExtractor {
    // `$`, a letter, then 1–11 letters or digits; `$100` and `$5k` start with a digit and never match.
    private val cashtag = Regex("""(?<![A-Za-z0-9_$])\$([A-Za-z][A-Za-z0-9]{1,11})(?![A-Za-z0-9_])""")

    // Base58 run of 32–44 chars, not glued to other word characters (so tx signatures and
    // longer words never match), and not adjacent to an ellipsis (truncated `ab12…xy89` forms).
    private val mint = Regex(
        """(?<![A-Za-z0-9_])(?<!…)(?<!\.\.)[1-9A-HJ-NP-Za-km-z]{32,44}(?![A-Za-z0-9_])(?!…)(?!\.\.)""",
    )

    /** Detections in order of first appearance, deduped by [Detected.key]. */
    fun extract(text: CharSequence): List<Detected> {
        val cashtags = cashtag.findAll(text).map { it.range.first to Detected.Cashtag(it.groupValues[1]) }
        val mints = mint.findAll(text)
            .filter { isAddress(it.value) }
            .map { it.range.first to Detected.Mint(it.value) }
        return (cashtags + mints)
            .sortedBy { it.first }
            .map { it.second }
            .distinctBy { it.key }
            .toList()
    }

    /** True when [candidate] is base58 for exactly 32 bytes. */
    fun isAddress(candidate: String): Boolean =
        runCatching { Base58.decode(candidate) }.getOrNull()?.size == 32
}
