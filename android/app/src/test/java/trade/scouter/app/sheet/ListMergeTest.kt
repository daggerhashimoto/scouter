package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.Holders
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.ResolveQuery
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected

/** The token list merges rows for the same mint, and the request follows what is left. */
class ListMergeTest {
    @Test
    fun `ownership copy uses the actual number of holders in the group`() {
        fun label(count: Long?, percent: Double?) = holderSummary(TokenHud("mint", holders = Holders(count, percent)))
        assertEquals("Holders unavailable", label(null, null))
        assertEquals("0 holders", label(0, 0.0))
        assertEquals("1 holder · Largest holds 59.3%", label(1, 59.3))
        assertEquals("2 holders · Top 2 hold 100.0%", label(2, 100.0))
        assertEquals("46,251 holders · Top 10 hold 61.6%", label(46_251, 61.6))
    }

    private val jupTag = Detected.Cashtag("JUP")
    private val jupMint = Detected.Mint(JUP_MINT)
    private val tslaTag = Detected.Cashtag("TSLAx")
    private val fakeMint = Detected.Mint(FAKE_TSLAX)
    private val wifTag = Detected.Cashtag("WIF")

    private val jup = Candidate(JUP_MINT, "JUP", "Jupiter", scouterCheck = Verification.VERIFIED)
    private val tsla = Candidate(REAL_TSLAX, "TSLAx", "Tesla xStock", scouterCheck = Verification.VERIFIED)
    private val wif = Candidate(WIF_MINT, "WIF", "dogwifhat", scouterCheck = Verification.VERIFIED)
    private val fake = Candidate(FAKE_TSLAX, "TSLAx", "Tesla xStock", scouterCheck = Verification.COPYCAT)

    private fun resolved(token: Detected, candidate: Candidate) = TokenRow(token, candidate, resolving = false)

    @Test
    fun `a cashtag and the same mint keep their position and preserve the exact address`() {
        val rows = listOf(resolved(jupTag, jup), resolved(wifTag, wif), resolved(jupMint, jup))
        assertEquals(listOf(jupMint, wifTag), distinctRows(rows).map { it.token })
    }

    @Test
    fun `a legacy best cannot auto-select a related symbol or one of two verified mints`() {
        val related = jup.copy(symbol = "JupSOL")
        val response = ResolveResponse(ResolveQuery("ticker", "JUP"), listOf(related), best = related)
        assertNull(autoPick(response, jupTag))
        assertNull(rowCandidate(response, jupTag))
        val mixed = response.copy(candidates = listOf(jup, jup.copy(mint = "other")), best = jup)
        assertNull(autoPick(mixed, jupTag))
        assertNull(rowCandidate(mixed, jupTag))
        assertNull(autoPick(mixed.copy(candidates = listOf(jup), partial = true), jupTag))
    }

    @Test
    fun `a cashtag and a copycat mint with the same symbol stay two rows`() {
        val rows = listOf(resolved(tslaTag, tsla), resolved(fakeMint, fake))
        assertEquals(rows, distinctRows(rows))
    }

    @Test
    fun `an unverified cashtag merged with its own address keeps its place but opens the address`() {
        val foo = Candidate(FOO_MINT, "FOO", "Foo", scouterCheck = Verification.UNVERIFIED)
        val fooTag = Detected.Cashtag("FOO")
        val fooMint = Detected.Mint(FOO_MINT)
        val rows = listOf(resolved(fooTag, foo), resolved(wifTag, wif), resolved(fooMint, foo))
        // A cashtag only opens a verified token without asking; the address opens this exact one.
        assertEquals(listOf(fooMint, wifTag), distinctRows(rows).map { it.token })
        assertEquals(foo, autoPick(ResolveResponse(ResolveQuery("mint", FOO_MINT), listOf(foo), best = foo), fooMint))
        // An unverified cashtag alone stays a cashtag.
        assertEquals(listOf(fooTag, wifTag), distinctRows(rows.take(2)).map { it.token })
    }

    @Test
    fun `rows still resolving or that failed are never merged`() {
        val rows = listOf(
            resolved(jupTag, jup),
            TokenRow(jupMint), // still resolving: its address is known, its candidate isn't
            TokenRow(Detected.Mint(JUP_MINT.reversed()), resolving = false, failed = true),
            TokenRow(Detected.Cashtag("NOPE"), resolving = false), // resolved to nothing
            TokenRow(Detected.Cashtag("NADA"), resolving = false),
        )
        assertEquals(rows, distinctRows(rows))
    }

    @Test
    fun `screen order is kept, mint first as much as cashtag first`() {
        val rows = listOf(resolved(wifTag, wif), resolved(jupMint, jup), resolved(tslaTag, tsla), resolved(jupTag, jup), resolved(fakeMint, fake))
        assertEquals(listOf(wifTag, jupMint, tslaTag, fakeMint), distinctRows(rows).map { it.token })
    }

    @Test
    fun `known mints follow the row candidate and leave out unknown tokens`() {
        val answers = mapOf(
            jupTag.key to ResolveResponse(ResolveQuery("ticker", "JUP"), listOf(jup), best = jup),
            jupMint.key to ResolveResponse(ResolveQuery("mint", JUP_MINT), listOf(jup), best = jup),
            fakeMint.key to ResolveResponse(ResolveQuery("mint", FAKE_TSLAX), listOf(fake), best = fake),
            wifTag.key to ResolveResponse(ResolveQuery("ticker", "WIF")), // no candidates
        )
        val tokens = listOf(jupTag, jupMint, fakeMint, wifTag, tslaTag)
        assertEquals(
            mapOf(jupTag.key to JUP_MINT, jupMint.key to JUP_MINT, fakeMint.key to FAKE_TSLAX),
            knownMints(tokens) { answers[it.key] },
        )
    }

    @Test
    fun `a list that merges to fewer rows narrows the request and keeps listing`() {
        val request = SheetRequest.of(listOf(jupTag, wifTag, jupMint), "com.twitter.android")
        val narrowed = narrowedRequest(request, listOf(jupTag, wifTag))
        assertEquals(listOf(jupTag, wifTag), narrowed.tokens)
        assertNull(narrowed.token)
        assertTrue(narrowed.listing)
        assertEquals("2 tokens on screen", listHeader(narrowed.tokens.size, narrowed.source))
    }

    @Test
    fun `one token left opens it directly, with no list to go back to`() {
        val request = SheetRequest.of(listOf(jupTag, jupMint), "com.twitter.android")
        val narrowed = narrowedRequest(request, listOf(jupTag))
        assertEquals(jupTag, narrowed.token)
        assertEquals(listOf(jupTag), narrowed.tokens)
        assertFalse(narrowed.listing)
    }

    @Test
    fun `a token the user already picked stays when the list merges under it`() {
        val picked = SheetRequest.of(listOf(jupTag, jupMint), "com.twitter.android").copy(token = jupMint)
        val narrowed = narrowedRequest(picked, listOf(jupTag))
        assertEquals(jupMint, narrowed.token)
        assertEquals(listOf(jupMint), narrowed.tokens)
    }

    @Test
    fun `nothing merged leaves the request as it was`() {
        val request = SheetRequest.of(listOf(tslaTag, fakeMint), "com.twitter.android")
        assertSame(request, narrowedRequest(request, listOf(tslaTag, fakeMint)))
    }

    private companion object {
        const val JUP_MINT = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"
        const val FOO_MINT = "FooFooFooFooFooFooFooFooFooFooFooFooFoopump"
        const val WIF_MINT ="EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm"
        const val REAL_TSLAX = "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB"
        const val FAKE_TSLAX = "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump"
    }
}
