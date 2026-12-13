package trade.scouter.app.scanner

/** A match and the on-screen position (`getBoundsInScreen`) of the node it came from. */
data class PlacedToken(val top: Int, val left: Int, val detected: Detected)

/** Matches for one tree walk. No node or surrounding text survives the scan. */
internal class ScreenMatches(private val pkg: String) {
    val visible = ArrayList<PlacedToken>()
    var hasPostMatch = false
        private set
    private var detailDepth: Int? = null

    fun visit(depth: Int, viewId: String?, shown: Boolean) {
        if (pkg != "com.twitter.android") return
        detailDepth?.let { if (depth <= it) detailDepth = null }
        if (shown && viewId?.substringAfter(":id/") == "PostDetail") detailDepth = depth
    }

    // X exposes PostDetail > scrolling container > post body. Replies are nested in rows.
    fun isPostRow(depth: Int): Boolean = detailDepth == depth - 2

    fun add(depth: Int, top: Int, left: Int, token: Detected) {
        visible += PlacedToken(top, left, token)
        if (isPostRow(depth)) hasPostMatch = true
    }

    fun applyPostRead(read: XPostReads.Read) {
        // Wait for the main post before alerting on any matches in replies.
        val tags = read.tags ?: return visible.clear()
        if (tags.isEmpty()) return
        val area = read.region
        hasPostMatch = true
        tags.forEach { visible += PlacedToken(area.top + area.screenTop, area.left + area.screenLeft, it) }
    }
}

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
    private var showingXPost = false
    private var missingWindow = false

    fun classify(activePackage: String?): ActiveWindow = when {
        activePackage == null -> ActiveWindow.HOLD
        activePackage in watchedPackages -> ActiveWindow.WATCHED
        activePackage == ownPackage || activePackage == SYSTEM_UI -> ActiveWindow.HOLD
        activePackage == imePackage() -> ActiveWindow.HOLD
        else -> ActiveWindow.ELSEWHERE
    }

    /**
     * A post can open inside the same X window with exactly the same tokens as the feed.
     * Resurface the matches on entry, then suppress duplicate scans as usual.
     */
    fun onScan(
        sourcePackage: String,
        found: List<PlacedToken>,
        atMillis: Long,
        inXPost: Boolean = false,
    ): ScreenTokens? {
        missingWindow = false
        val tokens = order(found)
        if (tokens.isEmpty()) return clear()
        val enteringPost = inXPost && !showingXPost
        showingXPost = inXPost
        if (!enteringPost && tokens == current.tokens && sourcePackage == current.sourcePackage) return null
        val before = if (enteringPost) emptySet() else current.tokens.mapTo(HashSet()) { it.key }
        return ScreenTokens(sourcePackage, tokens, tokens.filter { it.key !in before }, atMillis).also { current = it }
    }

    /** [ScreenTokens.EMPTY] when there was something to clear, else null. */
    fun clear(): ScreenTokens? {
        showingXPost = false
        missingWindow = false
        if (current == ScreenTokens.EMPTY) return null
        current = ScreenTokens.EMPTY
        return ScreenTokens.EMPTY
    }

    /**
     * What to publish after checking the active window without scanning it: [ScreenTokens.EMPTY]
     * when another app is in front and there was something to clear, else null.
     */
    fun onActiveWindow(activePackage: String?): ScreenTokens? {
        // Android can hide the root when the foreground app is outside the allowlist.
        // Tolerate a brief transition, but do not hold a previous app's matches indefinitely.
        if (activePackage == null) {
            if (missingWindow) return clear()
            missingWindow = true
            return null
        }
        missingWindow = false
        return when (classify(activePackage)) {
            ActiveWindow.ELSEWHERE -> clear()
            ActiveWindow.WATCHED -> if (activePackage != current.sourcePackage) clear() else null
            ActiveWindow.HOLD -> null
        }
    }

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
