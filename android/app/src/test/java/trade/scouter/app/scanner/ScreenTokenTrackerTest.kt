package trade.scouter.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import trade.scouter.app.scanner.Detected.Cashtag
import trade.scouter.app.scanner.Detected.Mint

class ScreenTokenTrackerTest {
    private var ime: String? = GBOARD
    private val tracker = ScreenTokenTracker(setOf(TELEGRAM, X), OWN, imePackage = { ime })

    private fun at(top: Int, vararg tokens: Detected, left: Int = 0) = tokens.map { PlacedToken(top, left, it) }

    @Test
    fun `orders by top, then left, keeping text order within a node`() {
        val found = at(900, JUP) + at(100, WIF, BONK, left = 300) + at(100, TSLAX, left = 20) + at(500, MINT)
        assertEquals(listOf(TSLAX, WIF, BONK, MINT, JUP), ScreenTokenTracker.order(found))
    }

    @Test
    fun `dedupes by key keeping the topmost, and caps at MAX_TOKENS`() {
        val found = at(50, Cashtag("wif")) + at(10, WIF) + (1..12).flatMap { at(100 + it, Cashtag("T$it")) }
        val ordered = ScreenTokenTracker.order(found)
        assertEquals(ScreenTokens.MAX_TOKENS, ordered.size)
        assertEquals(WIF, ordered.first())
        assertEquals(1, ordered.count { it.key == "\$WIF" })
        assertEquals(Cashtag("T7"), ordered.last())
    }

    @Test
    fun `the example message yields every token in text order`() {
        val text = "gm \$JUP and \$WIF. new \$TSLAx CA: ${MINT.address}"
        val found = TokenExtractor.extract(text).map { PlacedToken(400, 16, it) }
        val snapshot = tracker.onScan(TELEGRAM, found, 1L)!!
        assertEquals(listOf(JUP, WIF, TSLAX, MINT), snapshot.tokens)
        assertEquals(snapshot.tokens, snapshot.newlySeen)
        assertEquals(TELEGRAM, snapshot.sourcePackage)
        assertEquals(1L, snapshot.atMillis)
    }

    @Test
    fun `newlySeen lists only tokens absent from the previous snapshot`() {
        tracker.onScan(TELEGRAM, at(10, JUP) + at(20, WIF), 1L)
        val next = tracker.onScan(TELEGRAM, at(5, BONK) + at(10, JUP) + at(20, WIF), 2L)!!
        assertEquals(listOf(BONK, JUP, WIF), next.tokens)
        assertEquals(listOf(BONK), next.newlySeen)
    }

    @Test
    fun `no publish when the list is unchanged, even if positions move`() {
        assertEquals(listOf(JUP, WIF), tracker.onScan(TELEGRAM, at(10, JUP) + at(20, WIF), 1L)!!.tokens)
        assertNull(tracker.onScan(TELEGRAM, at(300, JUP) + at(400, WIF), 2L))
        assertEquals(1L, tracker.current.atMillis)
    }

    @Test
    fun `a reorder is a change with nothing newly seen`() {
        tracker.onScan(TELEGRAM, at(10, JUP) + at(20, WIF), 1L)
        val next = tracker.onScan(TELEGRAM, at(10, WIF) + at(20, JUP), 2L)!!
        assertEquals(listOf(WIF, JUP), next.tokens)
        assertEquals(emptyList<Detected>(), next.newlySeen)
    }

    @Test
    fun `the same tokens in another watched app publish again`() {
        tracker.onScan(TELEGRAM, at(10, JUP), 1L)
        val next = tracker.onScan(X, at(10, JUP), 2L)!!
        assertEquals(X, next.sourcePackage)
        assertEquals(emptyList<Detected>(), next.newlySeen)
    }

    @Test
    fun `a screen with no tokens clears once`() {
        assertNull(tracker.onScan(TELEGRAM, emptyList(), 1L))
        tracker.onScan(TELEGRAM, at(10, JUP), 2L)
        assertSame(ScreenTokens.EMPTY, tracker.onScan(TELEGRAM, emptyList(), 3L))
        assertNull(tracker.onScan(TELEGRAM, emptyList(), 4L))
    }

    @Test
    fun `scrolling A,B then B,C then back to A,B`() {
        val ab = tracker.onScan(TELEGRAM, at(100, JUP) + at(600, WIF), 1L)!!
        assertEquals(listOf(JUP, WIF), ab.tokens)
        assertEquals(listOf(JUP, WIF), ab.newlySeen)

        val bc = tracker.onScan(TELEGRAM, at(80, WIF) + at(700, BONK), 2L)!!
        assertEquals(listOf(WIF, BONK), bc.tokens)
        assertEquals(listOf(BONK), bc.newlySeen)

        val back = tracker.onScan(TELEGRAM, at(100, JUP) + at(600, WIF), 3L)!!
        assertEquals(listOf(JUP, WIF), back.tokens)
        assertEquals(listOf(JUP), back.newlySeen)

        assertNull(tracker.onScan(TELEGRAM, at(90, JUP) + at(590, WIF), 4L))
    }

    @Test
    fun `classifies the active window`() {
        assertEquals(ActiveWindow.WATCHED, tracker.classify(TELEGRAM))
        assertEquals(ActiveWindow.WATCHED, tracker.classify(X))
        assertEquals(ActiveWindow.HOLD, tracker.classify(OWN))
        assertEquals(ActiveWindow.HOLD, tracker.classify(GBOARD))
        assertEquals(ActiveWindow.HOLD, tracker.classify(ScreenTokenTracker.SYSTEM_UI))
        assertEquals(ActiveWindow.HOLD, tracker.classify(null))
        assertEquals(ActiveWindow.ELSEWHERE, tracker.classify(LAUNCHER))
        ime = null
        assertEquals(ActiveWindow.ELSEWHERE, tracker.classify(GBOARD))
    }

    @Test
    fun `own windows, the keyboard and SystemUI keep the list`() {
        tracker.onScan(TELEGRAM, at(10, JUP), 1L)
        listOf(OWN, GBOARD, ScreenTokenTracker.SYSTEM_UI, null).forEach { assertNull(tracker.onActiveWindow(it)) }
        assertEquals(listOf(JUP), tracker.current.tokens)
    }

    @Test
    fun `another app in front clears once`() {
        tracker.onScan(TELEGRAM, at(10, JUP), 1L)
        assertSame(ScreenTokens.EMPTY, tracker.onActiveWindow(LAUNCHER))
        assertSame(ScreenTokens.EMPTY, tracker.current)
        assertNull(tracker.onActiveWindow(LAUNCHER))
        assertNull(tracker.clear())
    }

    @Test
    fun `after a clear everything on screen is new again`() {
        tracker.onScan(TELEGRAM, at(10, JUP) + at(20, WIF), 1L)
        tracker.clear()
        val back = tracker.onScan(TELEGRAM, at(10, JUP) + at(20, WIF), 2L)!!
        assertEquals(listOf(JUP, WIF), back.newlySeen)
    }

    private companion object {
        const val TELEGRAM = "org.telegram.messenger"
        const val X = "com.twitter.android"
        const val OWN = "trade.scouter.app"
        const val GBOARD = "com.google.android.inputmethod.latin"
        const val LAUNCHER = "com.android.launcher3"
        val JUP = Cashtag("JUP")
        val WIF = Cashtag("WIF")
        val BONK = Cashtag("BONK")
        val TSLAX = Cashtag("TSLAx")
        val MINT = Mint("CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump")
    }
}
