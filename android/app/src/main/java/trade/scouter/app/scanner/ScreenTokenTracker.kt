package trade.scouter.app.scanner

/** A match and the on-screen position (`getBoundsInScreen`) of the node it came from. */
data class PlacedToken(val top: Int, val left: Int, val detected: Detected)

/** What the active window means for the published [ScreenTokens]. */
enum class ActiveWindow {
    /** A watched app (Telegram, X): scan it. */
    WATCHED,

    /** Scouter's own HUD or sheet, the keyboard, SystemUI, or no window yet: keep the list as is. */
    HOLD,

    /** Any other app is in front: clear the list. */
    ELSEWHERE,
}

/**
 * Turns each scan's matches into the [ScreenTokens] snapshot the pill shows, and decides when it
 * changes. Pure Kotlin, so it runs on the JVM. Not thread-safe: the accessibility service calls
 * it from its main thread.
 *
 * @param watchedPackages apps the scanner reads (the accessibility config's `packageNames`).
 * @param ownPackage Scouter itself: its windows open over the chat and must not clear it.
 * @param imePackage the current keyboard's package, read only when needed.
 */
class ScreenTokenTracker(
    private val watchedPackages: Set<String>,
    private val ownPackage: String,
    private val imePackage: () -> String? = { null },
) {
    /** The last snapshot returned (what the hub holds). */
    var current: ScreenTokens = ScreenTokens.EMPTY
        private set

    fun classify(activePackage: String?): ActiveWindow = when {
        activePackage == null -> ActiveWindow.HOLD
        activePackage in watchedPackages -> ActiveWindow.WATCHED
        activePackage == ownPackage || activePackage == SYSTEM_UI -> ActiveWindow.HOLD
        activePackage == imePackage() -> ActiveWindow.HOLD
        else -> ActiveWindow.ELSEWHERE
    }

    /**
     * The new snapshot after a scan of [sourcePackage], or null when the token list (and source)
     * did not change, so nothing should be published. No tokens on screen gives [ScreenTokens.EMPTY].
     */
    fun onScan(sourcePackage: String, found: List<PlacedToken>, atMillis: Long): ScreenTokens? {
        val tokens = order(found)
        if (tokens.isEmpty()) return clear()
        if (tokens == current.tokens && sourcePackage == current.sourcePackage) return null
        val before = current.tokens.mapTo(HashSet()) { it.key }
        return ScreenTokens(sourcePackage, tokens, tokens.filter { it.key !in before }, atMillis)
            .also { current = it }
    }

    /** [ScreenTokens.EMPTY] when there was something to clear, else null. */
    fun clear(): ScreenTokens? {
        if (current == ScreenTokens.EMPTY) return null
        current = ScreenTokens.EMPTY
        return ScreenTokens.EMPTY
    }

    /**
     * What to publish after checking the active window without scanning it: [ScreenTokens.EMPTY]
     * when another app is in front and there was something to clear, else null.
     */
    fun onActiveWindow(activePackage: String?): ScreenTokens? =
        if (classify(activePackage) == ActiveWindow.ELSEWHERE) clear() else null

    companion object {
        const val SYSTEM_UI = "com.android.systemui"

        /**
         * Screen order: by node top, then left. The sort is stable, so matches from one node keep
         * their text order and ties keep walk order. Deduped by [Detected.key] (first kept), capped
         * at [ScreenTokens.MAX_TOKENS].
         */
        fun order(found: List<PlacedToken>): List<Detected> =
            found.sortedWith(compareBy<PlacedToken>({ it.top }, { it.left }))
                .asSequence()
                .map { it.detected }
                .distinctBy { it.key }
                .take(ScreenTokens.MAX_TOKENS)
                .toList()
    }
}
