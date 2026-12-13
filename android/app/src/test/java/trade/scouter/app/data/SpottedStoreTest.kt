package trade.scouter.app.data

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import trade.scouter.app.sheet.SheetRequest
import java.io.File

class SpottedStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun sighting(
        mint: String,
        at: Long,
        price: Double? = 1.0,
        source: SpottedSource = SpottedSource.TELEGRAM,
        verdict: Verdict? = Verdict.SAFE,
        symbol: String? = "TOK",
    ) = SpottedEntry(mint, symbol, "Token", "https://img/$mint.png", at, price, verdict, source, at)

    // --- % since spotted ---

    @Test
    fun `percent since spotted`() {
        assertEquals(50.0, checkNotNull(percentSince(2.0, 3.0)), 1e-9)
        assertEquals(-25.0, checkNotNull(percentSince(4.0, 3.0)), 1e-9)
        assertEquals(0.0, checkNotNull(percentSince(0.00002, 0.00002)), 1e-9)
    }

    @Test
    fun `percent since spotted is null without a usable first or current price`() {
        assertNull(percentSince(null, 3.0))
        assertNull(percentSince(0.0, 3.0))
        assertNull(percentSince(-1.0, 3.0))
        assertNull(percentSince(2.0, null))
        assertNull(percentSince(Double.NaN, 3.0))
        assertNull(percentSince(2.0, Double.POSITIVE_INFINITY))
    }

    // --- dedupe and update ---

    @Test
    fun `a new mint goes on top`() {
        val list = recordSighting(listOf(sighting("A", 100)), sighting("B", 200))
        assertEquals(listOf("B", "A"), list.map { it.mint })
    }

    @Test
    fun `re-spotting keeps the first sighting and bumps last seen and count`() {
        val first = sighting("A", 100, price = 2.0, verdict = Verdict.CAUTION, source = SpottedSource.X)
        val list = recordSighting(listOf(first, sighting("B", 150)), sighting("A", 300, price = 5.0, verdict = Verdict.DANGER, source = SpottedSource.SEARCH))
        val a = list.first()
        assertEquals("A", a.mint)
        assertEquals(2, list.size)
        assertEquals(2.0, a.firstPriceUsd)
        assertEquals(100L, a.firstSeenMillis)
        assertEquals(Verdict.CAUTION, a.verdict)
        assertEquals(SpottedSource.X, a.source)
        assertEquals(300L, a.lastSeenMillis)
        assertEquals(2, a.count)

        val again = recordSighting(list, sighting("A", 400))
        assertEquals(3, again.single { it.mint == "A" }.count)
    }

    @Test
    fun `re-spotting fills missing metadata but a missing first price stays missing`() {
        val first = SpottedEntry("A", symbol = null, firstSeenMillis = 100, firstPriceUsd = null)
        val a = recordSighting(listOf(first), sighting("A", 200, price = 9.0, symbol = "TOK")).single()
        assertEquals("TOK", a.symbol)
        assertEquals("https://img/A.png", a.imageUrl)
        assertNull(a.firstPriceUsd)
    }

    @Test
    fun `a sandbox tap never touches a real entry`() {
        val real = listOf(sighting("A", 100))
        assertEquals(real, recordSighting(real, sighting("A", 200, source = SpottedSource.SANDBOX)))
    }

    @Test
    fun `a real sighting replaces a sandbox-only entry`() {
        val demo = recordSighting(emptyList(), sighting("A", 100, price = 1.0, source = SpottedSource.SANDBOX))
        val a = recordSighting(demo, sighting("A", 200, price = 4.0, source = SpottedSource.TELEGRAM)).single()
        assertEquals(SpottedSource.TELEGRAM, a.source)
        assertEquals(4.0, a.firstPriceUsd)
        assertEquals(200L, a.firstSeenMillis)
        assertEquals(1, a.count)
    }

    // --- caps ---

    @Test
    fun `keeps the 200 most recently seen`() {
        var list = emptyList<SpottedEntry>()
        for (i in 0 until 205) list = recordSighting(list, sighting("M$i", i.toLong()))
        assertEquals(MAX_SPOTTED, list.size)
        assertEquals("M204", list.first().mint)
        assertEquals("M5", list.last().mint)

        // Re-spotting the oldest survivor saves it from the next eviction.
        list = recordSighting(list, sighting("M5", 1_000))
        list = recordSighting(list, sighting("NEW", 1_001))
        assertTrue(list.any { it.mint == "M5" })
        assertTrue(list.none { it.mint == "M6" })
    }

    @Test
    fun `sandbox entries are capped and evicted before real ones`() {
        var list = emptyList<SpottedEntry>()
        for (i in 0 until 30) list = recordSighting(list, sighting("S$i", i.toLong(), source = SpottedSource.SANDBOX))
        assertEquals(MAX_SPOTTED_SANDBOX, list.size)
        assertEquals("S29", list.first().mint)

        // A full log of real sightings pushes every sandbox entry out, even newer ones.
        for (i in 0 until MAX_SPOTTED) list = recordSighting(list, sighting("R$i", 100L + i))
        assertEquals(MAX_SPOTTED, list.size)
        assertTrue(list.none { it.isSandbox })

        val sandboxLatest = recordSighting(list, sighting("S99", 10_000, source = SpottedSource.SANDBOX))
        assertTrue(sandboxLatest.none { it.isSandbox })
        assertEquals(MAX_SPOTTED, sandboxLatest.size)
    }

    // --- sources ---

    @Test
    fun `maps request sources`() {
        assertEquals(SpottedSource.TELEGRAM, SpottedSource.fromRequestSource("org.telegram.messenger"))
        assertEquals(SpottedSource.TELEGRAM, SpottedSource.fromRequestSource("org.telegram.messenger.web"))
        assertEquals(SpottedSource.TELEGRAM, SpottedSource.fromRequestSource("org.thunderdog.challegram"))
        assertEquals(SpottedSource.TELEGRAM, SpottedSource.fromRequestSource("org.forkgram.messenger"))
        assertEquals(SpottedSource.X, SpottedSource.fromRequestSource("com.twitter.android"))
        assertEquals(SpottedSource.X, SpottedSource.fromRequestSource("com.twitter.android.lite"))
        assertEquals(SpottedSource.CLIPBOARD, SpottedSource.fromRequestSource(SheetRequest.SOURCE_CLIPBOARD))
        assertEquals(SpottedSource.SEARCH, SpottedSource.fromRequestSource(SheetRequest.SOURCE_SEARCH))
        assertEquals(SpottedSource.SHARE, SpottedSource.fromRequestSource(SheetRequest.SOURCE_SHARE))
        assertEquals(SpottedSource.SANDBOX, SpottedSource.fromRequestSource(SheetRequest.SOURCE_SANDBOX))
        assertEquals(SpottedSource.OTHER, SpottedSource.fromRequestSource("unknown"))
    }

    // --- price batches ---

    @Test
    fun `price batches hold at most 30 distinct mints`() {
        assertEquals(emptyList<List<String>>(), priceBatches(emptyList()))
        val mints = (0 until 65).map { "M$it" } + "M0"
        val batches = priceBatches(mints)
        assertEquals(listOf(30, 30, 5), batches.map { it.size })
        assertEquals(65, batches.flatten().toSet().size)
    }

    // --- store ---

    @Test
    fun `round-trips through the JSON file`() = runTest {
        val file = File(tmp.root, "spotted.json")
        val io = StandardTestDispatcher(testScheduler)
        val store = SpottedStore(file, io)
        store.record(sighting("A", 100, price = 0.00002, verdict = Verdict.DANGER, source = SpottedSource.X))
        store.record(sighting("B", 200, price = null, verdict = null, source = SpottedSource.SANDBOX))
        store.record(sighting("A", 300))
        val expected = store.entries.value
        assertEquals(listOf("A", "B"), expected.map { it.mint })

        val reloaded = SpottedStore(file, io)
        assertEquals(emptyList<SpottedEntry>(), reloaded.entries.value) // not read until load()
        assertEquals(expected, reloaded.load())
        assertEquals(expected, reloaded.entries.value)
        assertTrue(file.readText().contains("\"source\":\"x\""))
        assertTrue(!File(tmp.root, "spotted.json.tmp").exists())
    }

    @Test
    fun `the first record keeps what is already on disk`() = runTest {
        val file = File(tmp.root, "spotted.json")
        val io = StandardTestDispatcher(testScheduler)
        SpottedStore(file, io).record(sighting("A", 100))
        val second = SpottedStore(file, io)
        second.record(sighting("B", 200)) // no load() first
        assertEquals(listOf("B", "A"), SpottedStore(file, io).load().map { it.mint })
    }

    @Test
    fun `a missing or corrupt file reads as empty and unknown values decode leniently`() = runTest {
        val io = StandardTestDispatcher(testScheduler)
        assertEquals(emptyList<SpottedEntry>(), SpottedStore(File(tmp.root, "none.json"), io).load())

        val corrupt = File(tmp.root, "corrupt.json").apply { writeText("{not json") }
        assertEquals(emptyList<SpottedEntry>(), SpottedStore(corrupt, io).load())

        val future = File(tmp.root, "future.json").apply {
            writeText("""[{"mint":"A","firstSeenMillis":5,"source":"discord","verdict":"MAYBE","extra":1}]""")
        }
        val a = SpottedStore(future, io).load().single()
        assertEquals(SpottedSource.OTHER, a.source)
        assertNull(a.verdict)
        assertEquals(5L, a.lastSeenMillis)
        assertEquals(1, a.count)
    }

    @Test
    fun `removes single entry and clears all entries`() = runTest {
        val file = File(tmp.root, "spotted_clear.json")
        val io = StandardTestDispatcher(testScheduler)
        val store = SpottedStore(file, io)
        store.record(sighting("A", 100))
        store.record(sighting("B", 200))
        store.remove("A")
        assertEquals(listOf("B"), SpottedStore(file, io).load().map { it.mint })
        store.clear()
        assertTrue(SpottedStore(file, io).load().isEmpty())
    }
}
