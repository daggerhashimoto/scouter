package trade.scouter.app.overlay

import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
import trade.scouter.app.sheet.distinctByMint
import trade.scouter.app.ui.components.shortAddress

/** What a pill tap opens. */
sealed interface PillTarget {
    /** The tokens on screen right now, topmost first. */
    data class Tokens(val tokens: List<Detected>, val sourcePackage: String?) : PillTarget

    /** Nothing on screen: the sheet reads the clipboard once it has focus. */
    data object Clipboard : PillTarget
}

/**
 * The pill's view of [ScreenTokens]. Pure, so the timing rules are unit-tested.
 * - The label ("$JUP", "$JUP +2") shows for [labelMs] after a snapshot with newly seen tokens,
 *   then the pill tucks to the bare handle, which still shows how many tokens are on screen.
 * - While a token on screen is a known copycat ([onCopycats]), the pill is in [danger]: it stays
 *   extended and leads with that copycat ("$TSLAx +1"). It returns to normal once it scrolls away.
 * - Tokens the cached verdicts ([onMints]) show to be one mint count once (`$JUP` beside JUP's
 *   own address is one token), in the label and in the tucked count. Unresolved tokens count apart.
 * - A tap opens the current set, so it follows the screen as the user scrolls. With nothing on
 *   screen it scouts the clipboard.
 */
class PillState(private val labelMs: Long = LABEL_MS) {
    private var snapshot = ScreenTokens.EMPTY
    private var labelAt = Long.MIN_VALUE
    private var copycats: Map<String, String> = emptyMap()
    private var mints: Map<String, String> = emptyMap()
    private val alarmed = mutableSetOf<String>()

    /** Takes the latest snapshot; true when it brought new tokens (the pill extends and glows). */
    fun onSnapshot(next: ScreenTokens, now: Long): Boolean {
        snapshot = next
        val fresh = next.tokens.isNotEmpty() && next.newlySeen.isNotEmpty()
        if (fresh) labelAt = now
        return fresh
    }

    /**
     * Takes the copycats known among the tokens on screen ([Detected.key] to the symbol to show,
     * see `copycatsOnScreen`). True when one is on screen for the first time this session: the
     * pill pulses red once for it.
     */
    fun onCopycats(next: Map<String, String>): Boolean {
        copycats = next
        if (alarmed.size > MAX_ALARMED) alarmed.clear()
        return distinct.filter { it.key in next }.map { alarmed.add(it.key) }.any { it }
    }

    /** Takes the mints known for the tokens on screen ([Detected.key] to mint, see `knownMints`). */
    fun onMints(next: Map<String, String>) {
        mints = next
    }

    fun clear() {
        snapshot = ScreenTokens.EMPTY
        labelAt = Long.MIN_VALUE
        copycats = emptyMap()
        mints = emptyMap()
        alarmed.clear()
    }

    /** The tokens on screen, one per known mint, topmost first. */
    private val distinct: List<Detected> get() = distinctByMint(snapshot.tokens) { mints[it.key] }

    /** Distinct tokens on screen now. */
    val count: Int get() = distinct.size

    /** A copycat is on screen: the pill is red and leads with it. */
    val danger: Boolean get() = distinct.any { it.key in copycats }

    /** Remaining ms before the current label tucks, or 0 when tucked/held by danger. */
    fun remainingLabelMs(now: Long): Long {
        if (snapshot.tokens.isEmpty() || danger || labelAt == Long.MIN_VALUE) return 0L
        return (labelMs - (now - labelAt)).coerceAtLeast(0L)
    }

    /** The label to show, or null when the pill is tucked. A copycat on screen keeps it shown. */
    fun label(now: Long): String? {
        if (snapshot.tokens.isEmpty()) return null
        if (danger) return pillLabel(distinct, copycats)
        if (labelAt == Long.MIN_VALUE || now - labelAt >= labelMs) return null
        return pillLabel(distinct)
    }

    fun target(): PillTarget =
        if (snapshot.tokens.isEmpty()) PillTarget.Clipboard else PillTarget.Tokens(snapshot.tokens, snapshot.sourcePackage)

    companion object {
        const val LABEL_MS = 8_000L
        private const val MAX_ALARMED = 200
    }
}

/** The token the pill leads with: the topmost copycat, else the topmost token. */
fun leadToken(tokens: List<Detected>, copycats: Map<String, String> = emptyMap()): Detected? =
    tokens.firstOrNull { it.key in copycats } ?: tokens.firstOrNull()

/** "$JUP", "$JUP +2", or a short mint for an address; a copycat leads with its own symbol ("$TSLAx +1"). */
fun pillLabel(tokens: List<Detected>, copycats: Map<String, String> = emptyMap()): String? {
    val lead = leadToken(tokens, copycats) ?: return null
    val head = copycats[lead.key]?.let { "$$it" } ?: when (lead) {
        is Detected.Cashtag -> "$" + lead.symbol
        is Detected.Mint -> lead.address.shortAddress()
    }
    return if (tokens.size > 1) "$head +${tokens.size - 1}" else head
}
