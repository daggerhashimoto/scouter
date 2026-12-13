package trade.scouter.app.sheet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.data.ApiErrorDetail
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ResolveBatchItem
import trade.scouter.app.data.ResolveQuery
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected

/** The shared resolve cache: only unseen tokens are sent, failures are never kept, and batches are spaced. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ResolveCacheTest {

    private val jup = Detected.Cashtag("JUP")
    private val wif = Detected.Cashtag("WIF")
    private val fake = Detected.Mint(FAKE_TSLAX)

    private val skr = Detected.Cashtag("SKR")
    private val supplied = Candidate("3a59bom116KYcvHZgRgNWfa67PhbeH1gr82YvUfX8gEZ", "\$skr", "SEEKER COIN")
    private val seeker = Candidate("SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3", "SKR", "Seeker", isVerified = true, scouterCheck = Verification.VERIFIED)
    private val posted = Detected.Mint(supplied.mint)
    private val addressPage = ResolveResponse(ResolveQuery("mint", supplied.mint), listOf(supplied), supplied)
    private val symbolPage = ResolveResponse(ResolveQuery("ticker", "SKR"), listOf(seeker, supplied), seeker)

    @Test
    fun `old Worker labels reconcile across sequential cached pages and both batch orders`() = runTest {
        for (order in listOf(listOf(posted, skr), listOf(skr, posted))) {
            val h = Harness(this) { qs -> qs.map { ResolveBatchItem(it, if (it == posted.key) addressPage else symbolPage) } }
            val result = h.cache.resolve(order)
            assertEquals(Verification.COPYCAT, result[posted.key]?.best?.scouterCheck)
            assertEquals(Verification.COPYCAT, result[skr.key]?.candidates?.last()?.scouterCheck)
            assertEquals(supplied.mint, result[posted.key]?.best?.mint)
            assertEquals(listOf(seeker), h.cache.inspect(supplied))
            repeat(50) { h.cache.resolve(order) }
            assertEquals(1, h.calls.size)
        }
        val h = Harness(this)
        h.cache.put(skr, symbolPage)
        delay(200)
        h.cache.put(posted, addressPage)
        assertEquals(Verification.COPYCAT, h.cache.cached(posted)?.best?.scouterCheck)
        val pair = requireNotNull(compareMints(supplied, listOf(seeker)))
        assertTrue(h.cache.isCurrent(pair))
        delay(ResolveCache.TTL_MILLIS - 200)
        assertTrue(!h.cache.isCurrent(pair))
        assertEquals(Verification.UNVERIFIED, h.cache.cached(posted)?.best?.scouterCheck)
    }

    @Test
    fun `a new verified variant invalidates an open comparison without replacing either mint`() = runTest {
        val h = Harness(this)
        val pair = requireNotNull(compareMints(supplied, listOf(seeker)))
        h.cache.put(posted, addressPage)
        h.cache.put(skr, symbolPage)
        assertTrue(h.cache.isCurrent(pair))
        h.cache.put(skr, symbolPage.copy(candidates = listOf(seeker, seeker.copy(mint = "other"))))
        assertTrue(!h.cache.isCurrent(pair))
        assertNull(h.cache.cached(skr)?.best)
        assertEquals(posted.address, h.cache.cached(posted)?.best?.mint)
    }

    @Test
    fun `inspection deduplicates exact symbol checks and ignores partial verification`() = runTest {
        val h = Harness(this) { listOf(ResolveBatchItem(skr.key, symbolPage)) }
        h.cache.put(posted, addressPage)
        repeat(3) { launch { assertEquals(listOf(seeker), h.cache.inspect(supplied)) } }
        advanceUntilIdle()
        assertEquals(listOf(skr.key), h.calls.single().second)
        assertEquals(Verification.COPYCAT, h.cache.cached(posted)?.best?.scouterCheck)
        val unavailable = Harness(this) { listOf(ResolveBatchItem(skr.key, symbolPage.copy(partial = true))) }
        unavailable.cache.put(posted, addressPage)
        assertNull(unavailable.cache.inspect(supplied))
        assertEquals(Verification.UNVERIFIED, unavailable.cache.cached(posted)?.best?.scouterCheck)
        assertNull(unavailable.cache.inspect(supplied.copy(symbol = "SKR,OTHER")))
        assertEquals(1, unavailable.calls.size)
    }

    private class Harness(test: TestScope, var answer: (List<String>) -> List<ResolveBatchItem> = { qs -> qs.map(::ok) }) {
        val calls = mutableListOf<Pair<Long, List<String>>>()
        val errors = mutableListOf<Throwable>()
        val cache = ResolveCache(
            scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(test.testScheduler)),
            fetch = { qs ->
                calls += test.testScheduler.currentTime to qs
                delay(100) // the network
                answer(qs)
            },
            now = { test.testScheduler.currentTime },
            onError = { errors += it },
        )
    }

    @Test
    fun `only tokens without a fresh answer are sent, once each`() = runTest {
        val h = Harness(this)
        h.cache.resolve(listOf(jup, fake))
        val found = h.cache.resolve(listOf(Detected.Cashtag("jup"), jup, wif, fake, wif))
        assertEquals(listOf(listOf("\$JUP", FAKE_TSLAX), listOf("\$WIF")), h.calls.map { it.second })
        assertEquals(setOf(jup.key, wif.key, fake.key), found.keys)
        // A token the pill already looked up is there for the sheet without a call.
        assertNotNull(h.cache.cached(fake))
        h.cache.resolve(listOf(jup, wif, fake))
        assertEquals(2, h.calls.size)
    }

    @Test
    fun `single resolve during the gap prevents another batch`() = runTest {
        val h = Harness(this)
        h.cache.resolve(listOf(jup))
        val waiting = launch { h.cache.resolve(listOf(wif)) }
        delay(200)
        h.cache.put(wif, ok("WIF").result!!)
        waiting.join()
        assertEquals(1, h.calls.size)
        assertNotNull(h.cache.cached(wif))
    }

    @Test
    fun `shifted batch answers cannot assign another token's verdict`() = runTest {
        val h = Harness(this) { listOf(ok("WIF")) }
        assertTrue(h.cache.resolve(listOf(jup, wif)).isEmpty())
        assertNull(h.cache.cached(jup))
    }

    @Test
    fun `answers expire after the ttl`() = runTest {
        val h = Harness(this)
        h.cache.resolve(listOf(jup))
        delay(ResolveCache.TTL_MILLIS)
        assertNull(h.cache.cached(jup))
        h.cache.resolve(listOf(jup))
        assertEquals(2, h.calls.size)
    }

    @Test
    fun `item errors, failed calls and partial answers are not cached`() = runTest {
        val h = Harness(this)
        h.answer = { qs -> qs.map { q -> if (q == "\$WIF") ResolveBatchItem(q, error = ApiErrorDetail("UPSTREAM_JUPITER")) else ok(q) } }
        val first = h.cache.resolve(listOf(jup, wif))
        assertEquals(setOf(jup.key), first.keys) // WIF is unknown, not an error verdict
        assertNull(h.cache.cached(wif))

        h.answer = { error("offline") }
        assertTrue(h.cache.resolve(listOf(wif)).isEmpty())
        assertEquals(1, h.errors.size)
        assertNull(h.cache.cached(wif))

        h.answer = { qs -> qs.map { ok(it, partial = true) } }
        assertEquals(setOf(wif.key), h.cache.resolve(listOf(wif)).keys) // usable now
        assertNull(h.cache.cached(wif)) // but asked again next time
        assertEquals(listOf(listOf("\$JUP", "\$WIF"), listOf("\$WIF"), listOf("\$WIF")), h.calls.map { it.second })
    }

    @Test
    fun `batches start at least the min gap apart, one in flight at a time`() = runTest {
        val h = Harness(this)
        h.cache.resolve(listOf(jup)) // starts at 0, lands at 100
        h.cache.resolve(listOf(wif)) // must wait until 1 500
        assertEquals(listOf(0L, ResolveCache.MIN_GAP_MILLIS), h.calls.map { it.first })

        // Two callers at once: the second waits for the first batch, then sends only what is still unseen.
        val a = launch { h.cache.resolve(listOf(fake, Detected.Cashtag("BONK"))) }
        val b = launch { h.cache.resolve(listOf(fake, Detected.Cashtag("SOL"))) }
        advanceUntilIdle()
        a.join()
        b.join()
        val starts = h.calls.map { it.first }
        assertEquals(4, h.calls.size)
        assertEquals(listOf(FAKE_TSLAX, "\$BONK"), h.calls[2].second)
        assertEquals(listOf("\$SOL"), h.calls[3].second)
        for (i in 1 until starts.size) assertTrue("gap $i", starts[i] - starts[i - 1] >= ResolveCache.MIN_GAP_MILLIS)
    }

    @Test
    fun `a caller cancelled mid-batch doesn't waste it`() = runTest {
        val h = Harness(this)
        val job = launch { h.cache.resolve(listOf(jup)) }
        delay(50)
        job.cancel()
        advanceUntilIdle()
        assertNotNull(h.cache.cached(jup))
        h.cache.resolve(listOf(jup))
        assertEquals(1, h.calls.size)
    }

    @Test
    fun `stopping the pill cancels its batch without blocking an explicit lookup`() = runTest {
        val h = Harness(this)
        val job = launch { h.cache.resolve(listOf(jup), keepInFlight = false) }
        delay(50)
        job.cancel()
        advanceUntilIdle()
        assertNull(h.cache.cached(jup))
        h.cache.resolve(listOf(jup))
        assertNotNull(h.cache.cached(jup))
        assertEquals(2, h.calls.size)
    }

    @Test
    fun `at most eight tokens per batch`() = runTest {
        val h = Harness(this)
        val tokens = (1..10).map { Detected.Cashtag("T$it") }
        h.cache.resolve(tokens)
        assertEquals(8, h.calls.single().second.size)
    }

    @Test
    fun `copycats on screen follow the list badge`() {
        val fakeCandidate = Candidate(FAKE_TSLAX, "TSLAx", "Tesla xStock", scouterCheck = Verification.COPYCAT)
        val answers = mapOf(
            fake.key to ResolveResponse(ResolveQuery("mint", FAKE_TSLAX), listOf(fakeCandidate), best = fakeCandidate),
            // $TSLAx resolves to the verified token, so a cashtag alone is never the copycat.
            Detected.Cashtag("TSLAx").key to ResolveResponse(
                ResolveQuery("ticker", "TSLAx"),
                listOf(Candidate(TSLAX, "TSLAx", "Tesla xStock", scouterCheck = Verification.VERIFIED), fakeCandidate),
                best = Candidate(TSLAX, "TSLAx", "Tesla xStock", scouterCheck = Verification.VERIFIED),
            ),
        )
        val tokens = listOf(jup, Detected.Cashtag("TSLAx"), fake)
        assertEquals(mapOf(fake.key to "TSLAx"), copycatsOnScreen(tokens) { answers[it.key] })
    }

    private companion object {
        const val FAKE_TSLAX = "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump"
        const val TSLAX = "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB"

        fun ok(q: String, partial: Boolean = false) =
            ResolveBatchItem(q, result = ResolveResponse(ResolveQuery(if (q.startsWith("$")) "ticker" else "mint", q.removePrefix("$")), partial = partial))
    }
}
