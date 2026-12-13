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

/** A detection and where it sits in the scanned text. */
data class TokenMatch(val range: IntRange, val detected: Detected)

/**
 * Finds `$TICKER` cashtags and Solana mint candidates in text, on-device only.
 * Pure Kotlin so it runs (and is tested) on the JVM.
 */
object TokenExtractor {
    // `$`, a letter, then 1–11 letters or digits; `$100` and `$5k` start with a digit and never match.
    // Trailing `$` is excluded too so LaTeX `$alpha$` is not treated as a cashtag.
    private val cashtag = Regex("""(?<![A-Za-z0-9_$])\$([A-Za-z][A-Za-z0-9]{1,11})(?![A-Za-z0-9_$])""")

    // Common fiat/shell symbols that are never Solana tickers in chat/code snippets.
    private val ignoredCashtags = setOf(
        "USD", "EUR", "GBP", "CAD", "AUD", "JPY", "CHF", "CNY", "INR", "TRY",
        "HOME", "PATH", "USER", "TERM", "SHELL", "PWD", "LANG", "TMPDIR",
    )

    // Base58 run of 32–44 chars, not glued to other alphanumerics (so tx signatures and
    // longer words never match), and not adjacent to an ellipsis (truncated `ab12…xy89` forms).
    // Underscores are allowed as separators so Telegram trading-bot deep links (`_ca_<MINT>`, `c_<MINT>`) match.
    private val mint = Regex(
        """(?<![A-Za-z0-9])(?<!…)(?<!\.\.)[1-9A-HJ-NP-Za-km-z]{32,44}(?![A-Za-z0-9])(?!…)(?!\.\.)""",
    )

    /** Detections in order of first appearance, deduped by [Detected.key]. */
    fun extract(text: CharSequence): List<Detected> = find(text).map { it.detected }.distinctBy { it.key }

    /** Every match with its range in [text] (cashtag ranges include the `$`), in order, not deduped. */
    fun find(text: CharSequence): List<TokenMatch> {
        val hasTag = text.length >= 3 && '$' in text
        if (!hasTag && text.length < 32) return emptyList()
        val cashtags = if (!hasTag) emptySequence() else cashtag.findAll(text)
            .filter { it.groupValues[1].uppercase() !in ignoredCashtags }
            .map { TokenMatch(it.range, Detected.Cashtag(it.groupValues[1])) }
        if (text.length < 32) return cashtags.toList()
        val mints = mint.findAll(text)
            .filter { isAddress(it.value) }
            .map { TokenMatch(it.range, Detected.Mint(it.value)) }
        if (!hasTag) return mints.toList()
        return (cashtags + mints).sortedBy { it.range.first }.toList()
    }

    /** True when [candidate] is base58 for exactly 32 bytes. */
    fun isAddress(candidate: String): Boolean =
        candidate.length in 32..44 && runCatching { Base58.decode(candidate) }.getOrNull()?.size == 32
}
