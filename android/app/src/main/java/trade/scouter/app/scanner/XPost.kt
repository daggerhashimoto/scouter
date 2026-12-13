package trade.scouter.app.scanner

internal fun canReadXPost(pkg: String, sdk: Int, readXPosts: Boolean, running: Boolean, enabled: Boolean) =
    readXPosts && running && enabled && sdk >= 34 && pkg == "com.twitter.android"

/** Coordinates are relative to the X window. Never use these for a display capture. */
internal data class PostRegion(
    val windowId: Int,
    val nodeId: Int,
    val width: Int,
    val height: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val screenLeft: Int = 0,
    val screenTop: Int = 0,
)

/**
 * X's PostDetail exposes the author, a wide blank body node, then metadata and reply rows.
 * Require the body directly below the visible author. If X changes the layout, skip the read.
 */
internal class XPostLayout(
    private val windowId: Int,
    private val width: Int,
    private val height: Int,
    private val screenLeft: Int = 0,
    private val screenTop: Int = 0,
) {
    private var headerBottom = 0
    private var limit = height * 9 / 10 // reserve the bottom bar even if X omits its editor
    private var blocked = false
    private var body: PostRegion? = null

    fun header(left: Int, top: Int, right: Int, bottom: Int) {
        if (left - screenLeft in 0..width / 10 && right - left >= width / 3 && top >= screenTop && bottom > top) {
            headerBottom = bottom
        }
    }

    fun body(id: Int, left: Int, top: Int, right: Int, bottom: Int) {
        if (headerBottom <= 0 || top - headerBottom !in 0..width / 16) return
        if (left < screenLeft || right > screenLeft + width || right - left < width * 4 / 5 || bottom <= top) return
        if (body != null) blocked = true
        body = PostRegion(
            windowId, id, width, height,
            left - screenLeft, top - screenTop, right - screenLeft, bottom - screenTop,
            screenLeft, screenTop,
        )
    }

    fun editor(top: Int, focused: Boolean) {
        if (focused) blocked = true
        limit = minOf(limit, top - screenTop - width / 24)
    }

    fun region(): PostRegion? {
        val area = body ?: return null
        if (blocked || limit <= area.top) return null
        return area.copy(bottom = minOf(area.bottom, limit))
    }
}

/** OCR is fallible. Require a literal dollar sign and never accept an address from an image. */
internal fun postCashtags(text: String): List<Detected.Cashtag> =
    TokenExtractor.extract(text).filterIsInstance<Detected.Cashtag>().take(ScreenTokens.MAX_TOKENS)

/** Main thread only. Leaving and reopening even the same region invalidates outstanding callbacks. */
internal class XPostReads {
    class Read(val region: PostRegion, val retried: Boolean = false) {
        var started = false
        var tags: List<Detected.Cashtag>? = null
    }

    // Only the identity is read off the main thread, to skip cancelled image processing.
    @Volatile var current: Read? = null
        private set

    fun observe(region: PostRegion?): Read? {
        if (current?.region != region) current = region?.let(::Read)
        return current
    }

    fun start(read: Read): Boolean {
        if (read !== current || read.started) return false
        read.started = true
        return true
    }

    fun complete(read: Read, tags: List<Detected.Cashtag>, frameInvalidated: Boolean = false): Boolean {
        if (read !== current || !read.started || read.tags != null) return false
        // X can update the window while Android is acquiring the frame. Give that region
        // one fresh, throttled scan. A valid empty result is final. Old callbacks must
        // never publish into the new attempt, even when the bounds are identical.
        if (frameInvalidated && !read.retried) {
            current = Read(read.region, retried = true)
        } else {
            read.tags = if (frameInvalidated) emptyList() else tags
        }
        return true
    }
}
