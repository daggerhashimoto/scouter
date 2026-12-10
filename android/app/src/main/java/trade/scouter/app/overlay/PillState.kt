package trade.scouter.app.overlay

import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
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
 * - A tap opens the current set, so it follows the screen as the user scrolls. With nothing on
 *   screen it scouts the clipboard.
 */
class PillState(private val labelMs: Long = LABEL_MS) {
    private var snapshot = ScreenTokens.EMPTY
    private var labelAt = Long.MIN_VALUE

    /** Takes the latest snapshot; true when it brought new tokens (the pill extends and glows). */
    fun onSnapshot(next: ScreenTokens, now: Long): Boolean {
        snapshot = next
        val fresh = next.tokens.isNotEmpty() && next.newlySeen.isNotEmpty()
        if (fresh) labelAt = now
        return fresh
    }

    fun clear() {
        snapshot = ScreenTokens.EMPTY
        labelAt = Long.MIN_VALUE
    }

    /** Tokens on screen now. */
    val count: Int get() = snapshot.tokens.size

    /** The label to show, or null when the pill is tucked. */
    fun label(now: Long): String? {
        if (snapshot.tokens.isEmpty() || labelAt == Long.MIN_VALUE || now - labelAt >= labelMs) return null
        return pillLabel(snapshot.tokens)
    }

    fun target(): PillTarget =
        if (snapshot.tokens.isEmpty()) PillTarget.Clipboard else PillTarget.Tokens(snapshot.tokens, snapshot.sourcePackage)

    companion object {
        const val LABEL_MS = 8_000L
    }
}

/** "$JUP", "$JUP +2", or a short mint for an address. */
fun pillLabel(tokens: List<Detected>): String? {
    val first = tokens.firstOrNull() ?: return null
    val head = when (first) {
        is Detected.Cashtag -> "$" + first.symbol
        is Detected.Mint -> first.address.shortAddress()
    }
    return if (tokens.size > 1) "$head +${tokens.size - 1}" else head
}
