package trade.scouter.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.scanner.Detected.Cashtag
import trade.scouter.app.ui.home.SetupState

class XPostTest {
    private val target = PostRegion(774, 23, 1200, 2670, 24, 506, 1164, 822)

    private fun post() = XPostLayout(774, 1200, 2670).apply {
        header(24, 338, 866, 482)
    }

    @Test fun `the fallback needs a running pill, detection, X reading, modern Android and X`() {
        assertFalse(SetupState(hasScanner = true).xPostsOn)
        fun allowed(
            pkg: String = "com.twitter.android", sdk: Int = 36, readXPosts: Boolean = true,
            running: Boolean = true, enabled: Boolean = true,
        ) = canReadXPost(pkg, sdk, readXPosts, running, enabled)
        assertTrue(allowed())
        assertFalse(allowed("org.telegram.messenger"))
        assertFalse(allowed("com.twitter.android.fake"))
        assertFalse(allowed(sdk = 33))
        assertFalse(allowed(readXPosts = false))
        assertFalse(allowed(running = false))
        assertFalse(allowed(enabled = false))
    }

    @Test fun `the Seeker layout restricts reading to the body and clips the reply field`() {
        val post = post()
        post.body(23, 24, 506, 1164, 822)
        post.editor(2368, focused = false)
        assertEquals(target, post.region())
        val long = post()
        long.body(23, 24, 506, 1164, 2670)
        long.editor(2368, focused = false)
        val clipped = checkNotNull(long.region())
        assertTrue(clipped.bottom in 1900..2367)
        long.editor(1150, focused = true)
        assertNull(long.region())
    }

    @Test fun `reject ambiguous, missing and out of window body bounds`() {
        val noHeader = XPostLayout(774, 1200, 2670)
        noHeader.body(23, 24, 506, 1164, 822)
        assertNull(noHeader.region())
        assertNull(post().region())
        assertNull(post().apply { body(23, 24, 506, 700, 822) }.region())
        assertNull(post().apply { body(23, 24, 506, 1210, 822) }.region())
        assertNull(post().apply { body(23, 24, 1500, 1164, 1800) }.region())
        assertNull(post().apply { body(23, 24, 506, 1164, 822); editor(505, false) }.region())
        assertNull(post().apply { body(23, 24, 506, 1164, 822); body(24, 24, 506, 1164, 830) }.region())
    }

    @Test fun `Compose gives display bounds so subtract the window origin before cropping`() {
        val layout = XPostLayout(774, 1200, 2670, screenLeft = 20, screenTop = 100)
        layout.header(44, 438, 886, 582)
        layout.body(23, 44, 606, 1184, 922)
        layout.editor(2468, focused = false)
        val area = checkNotNull(layout.region())
        assertEquals(target.copy(screenLeft = 20, screenTop = 100), area)
        val screen = ScreenMatches("com.twitter.android")
        screen.applyPostRead(XPostReads.Read(area).apply { tags = listOf(Cashtag("JUP")) })
        assertEquals(PlacedToken(606, 44, Cashtag("JUP")), screen.visible.single())
        assertTrue(screen.hasPostMatch)
    }

    @Test fun `an OCR typo must never turn into a mint or an inferred cashtag`() {
        val result = postCashtags("Buy \$JUP \$BONK and \$jup. SOL SABC \$500 \$ TSLA\nCDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump")
        assertEquals(listOf(Cashtag("JUP"), Cashtag("BONK")), result)
    }

    @Test fun `a reply is never the initial alert while the post is still being read`() {
        fun scan() = ScreenMatches("com.twitter.android").apply {
            add(17, 900, 192, Cashtag("REPLY"))
        }
        val read = XPostReads.Read(target)
        val pending = scan().apply { applyPostRead(read) }
        assertTrue(pending.visible.isEmpty())
        read.tags = listOf(Cashtag("JUP"))
        val resolved = scan().apply { applyPostRead(read) }
        val tokens = ScreenTokenTracker.order(resolved.visible)
        assertEquals(listOf(Cashtag("JUP"), Cashtag("REPLY")), tokens)
        assertTrue(resolved.hasPostMatch)
        read.tags = emptyList()
        val failed = scan().apply { applyPostRead(read) }
        assertEquals(listOf(Cashtag("REPLY")), ScreenTokenTracker.order(failed.visible))
        assertFalse(failed.hasPostMatch)
    }

    @Test fun `one capture after settling and no results after navigation even at identical bounds`() {
        val reads = XPostReads()
        val first = checkNotNull(reads.observe(target))
        assertFalse(first.started)
        assertTrue(first === reads.observe(target))
        assertTrue(reads.start(first))
        assertFalse(reads.start(first))
        val second = checkNotNull(reads.observe(target.copy(nodeId = 24)))
        assertFalse(reads.complete(first, listOf(Cashtag("OLD"))))
        assertTrue(reads.start(second))
        assertTrue(reads.complete(second, listOf(Cashtag("JUP"))))
        assertEquals(listOf(Cashtag("JUP")), reads.observe(second.region)?.tags)
        assertFalse(reads.start(second))
        reads.observe(null)
        assertFalse(reads.complete(second, listOf(Cashtag("OLD"))))
        assertNull(reads.observe(target)?.tags)
    }

    @Test fun `a window update during capture retries the same region once without trusting the discarded frame`() {
        val reads = XPostReads()
        val first = checkNotNull(reads.observe(target))
        assertTrue(reads.start(first))
        assertTrue(reads.complete(first, emptyList(), frameInvalidated = true))
        val retry = checkNotNull(reads.observe(target))
        assertFalse(first === retry)
        assertNull(retry.tags)
        assertFalse(reads.complete(first, listOf(Cashtag("OLD"))))
        assertTrue(reads.start(retry))
        assertTrue(reads.complete(retry, listOf(Cashtag("SKR"))))
        assertEquals(listOf(Cashtag("SKR")), reads.observe(target)?.tags)
        assertFalse(reads.start(retry))
    }

    @Test fun `continuous updates have a fixed capture budget and legitimate empty results never retry`() {
        val reads = XPostReads()
        repeat(2) {
            val read = checkNotNull(reads.observe(target))
            assertTrue(reads.start(read))
            assertTrue(reads.complete(read, emptyList(), frameInvalidated = true))
        }
        val last = checkNotNull(reads.observe(target))
        assertEquals(emptyList<Cashtag>(), last.tags)
        assertFalse(reads.start(last))
        reads.observe(null)
        val fresh = checkNotNull(reads.observe(target))
        assertTrue(reads.start(fresh))
        assertTrue(reads.complete(fresh, emptyList()))
        assertFalse(reads.start(checkNotNull(reads.observe(target))))
    }

    @Test fun `leaving the post invalidates a retry even when the next post shares its bounds`() {
        val reads = XPostReads()
        val first = checkNotNull(reads.observe(target))
        assertTrue(reads.start(first))
        assertTrue(reads.complete(first, emptyList(), frameInvalidated = true))
        val retry = checkNotNull(reads.observe(target))
        assertTrue(reads.start(retry))
        reads.observe(null)
        val next = checkNotNull(reads.observe(target))
        assertFalse(reads.complete(retry, listOf(Cashtag("OLD")), frameInvalidated = true))
        assertTrue(next === reads.current)
        assertNull(next.tags)
    }
}
