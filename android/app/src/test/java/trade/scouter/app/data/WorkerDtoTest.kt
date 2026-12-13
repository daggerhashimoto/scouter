package trade.scouter.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.scanner.Detected
import trade.scouter.app.sheet.autoPick
import trade.scouter.app.sheet.displaySymbol
import trade.scouter.app.sheet.loadErrorMessage
import trade.scouter.app.swap.SwapErrors
import trade.scouter.app.swap.SwapProblem

/** Decodes real Worker responses captured with curl on 2026-12-10 (analyst mode). */
class WorkerDtoTest {

    private inline fun <reified T> fixture(name: String): T =
        ScouterJson.decodeFromString(checkNotNull(javaClass.getResource("/fixtures/$name")) { name }.readText())

    @Test
    fun `resolve by ticker ranks the canonical token first and counts clones`() {
        val r = fixture<ResolveResponse>("resolve_tslax.json")
        assertEquals("ticker", r.query.kind)
        assertEquals(20, r.candidates.size)
        assertEquals(10, r.clonesFiltered)
        assertEquals(10, r.candidates.count { it.scouterCheck == Verification.COPYCAT })
        val best = checkNotNull(r.best)
        assertEquals(TSLAX, best.mint)
        assertTrue(best.isCanonical && best.isVerified && best.isToken2022)
        assertEquals(8, best.decimals)
        assertEquals(Verification.VERIFIED, best.scouterCheck)
        assertNull(r.candidates.first { it.mint == "hxXvnkVRYsrvcFsVo8wHK1CQZ6UPeMMd8FwJpgVpump" }.priceUsd)
        assertEquals(best, autoPick(r, Detected.Cashtag("TSLAx")))
    }

    @Test
    fun `resolve batch keeps item order, full results and per-item errors`() {
        val r = fixture<ResolveBatchResponse>("resolve_batch.json")
        assertEquals(listOf("\$WIF", FAKE, "bad!"), r.results.map { it.q })
        val (wif, fake, bad) = r.results
        assertEquals("EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm", wif.result?.best?.mint)
        assertNull(wif.error)
        assertEquals(Verification.COPYCAT, fake.result?.best?.scouterCheck)
        assertNull(bad.result)
        assertEquals("BAD_REQUEST", bad.error?.code)
    }

    @Test
    fun `resolve by a clone mint returns it as a copycat`() {
        val r = fixture<ResolveResponse>("resolve_fake_tslax.json")
        assertEquals("mint", r.query.kind)
        assertEquals(0, r.clonesFiltered) // the count is 0 for a mint query, so the UI keys off scouterCheck
        val pick = checkNotNull(autoPick(r, Detected.Mint(FAKE)))
        assertEquals(Verification.COPYCAT, pick.scouterCheck)
        assertEquals("TSLAx", pick.symbol)
    }

    @Test
    fun `token HUD decodes candles, holders and the Scouter check`() {
        val t = fixture<TokenHud>("token_tslax.json")
        assertEquals("TSLAx", t.symbol)
        assertEquals(8, t.decimals)
        assertEquals(60, t.candleList.size)
        val c = t.candleList.first()
        assertEquals(1796720400L, c.time)
        assertTrue(c.high >= c.low)
        assertTrue(t.candleList.zipWithNext().all { (a, b) -> a.time < b.time })
        assertEquals(10, t.topHolders?.size)
        assertEquals("LP", t.topHolders?.first { it.rank == 8 }?.label)
        assertEquals(65.9416, checkNotNull(t.holders?.distribution?.top10), 1e-9)
        assertEquals("raydium-clmm", t.topPool?.dex)
        assertEquals(true, t.mintAuthority)
        assertTrue(t.isTrusted)
        assertEquals(Verdict.SAFE, t.scouterCheck?.verdict)
        assertEquals("Scouter check", t.scouterCheck?.label)
        assertFalse(t.stale)
        assertEquals("Data by CoinGecko API", t.attribution)
    }

    @Test
    fun `timeframes decode when sent and stay null from an older Worker`() {
        assertNull(fixture<TokenHud>("token_tslax.json").timeframes) // captured before 1w/1mo
        val t = ScouterJson.decodeFromString<TokenHud>(
            """{"mint":"$TSLAX","timeframe":"1w","timeframes":["15m","1h","4h","1d","1w","1mo"],"candles":[[1796947200,1,2,0.5,1.5,7]]}""",
        )
        assertEquals(listOf("15m", "1h", "4h", "1d", "1w", "1mo"), t.timeframes)
        assertEquals("1w", t.timeframe)
        assertEquals(1, t.candleList.size)
    }

    @Test
    fun `price change decodes w1 and mo1 and defaults to null from an older Worker`() {
        val legacy = fixture<TokenHud>("token_tslax.json").change
        assertNull(legacy.w1)
        assertNull(legacy.mo1)
        val modern = ScouterJson.decodeFromString<TokenHud>(
            """{"mint":"$TSLAX","change":{"m5":0.1,"h1":-0.5,"h6":1.2,"h24":3.4,"w1":9.75,"mo1":-12.2}}""",
        ).change
        assertEquals(9.75, checkNotNull(modern.w1), 1e-9)
        assertEquals(-12.2, checkNotNull(modern.mo1), 1e-9)
    }

    @Test
    fun `fake TSLAx is DANGER with thin liquidity`() {
        val t = fixture<TokenHud>("token_fake_tslax.json")
        assertEquals(Verdict.DANGER, t.scouterCheck?.verdict)
        assertFalse(t.isTrusted)
        assertEquals(false, t.isVerified)
        assertEquals(2, t.candleList.size)
        assertTrue(t.scouterCheck!!.reasons.any { "liquidity" in it })
    }

    @Test
    fun `token without a pool keeps nulls`() {
        val t = fixture<TokenHud>("token_no_pool.json")
        assertNull(t.priceUsd)
        assertNull(t.liquidityUsd)
        assertNull(t.topPool)
        assertTrue(t.candleList.isEmpty())
        assertEquals(Verdict.DANGER, t.scouterCheck?.verdict)
    }

    @Test
    fun `prices decode per mint`() {
        val p = fixture<PricesResponse>("prices.json")
        assertEquals(59.165088206783494, checkNotNull(p.prices[SOL]?.usd), 1e-12)
        assertNotNull(p.prices[USDC]?.change24h)
        assertFalse(p.stale)
    }

    @Test
    fun `quote without taker has no transaction and a fair-price check`() {
        val o = fixture<SwapOrder>("order_quote.json")
        assertNull(o.transaction)
        assertEquals("12000000", o.inAmount)
        assertEquals("711624", o.outAmount)
        assertEquals("metis", o.router)
        assertNull(o.errorCodeInt)
        val fair = checkNotNull(o.fairPrice)
        assertEquals(-28.95, checkNotNull(fair.spreadBps), 1e-9)
        assertFalse(fair.warning)
        assertEquals("Scouter fair-price check", fair.label)
        assertEquals(-0.0072969979839314055, checkNotNull(o.priceImpact), 1e-15)
    }

    @Test
    fun `order for an empty wallet carries errorCode 1`() {
        val o = fixture<SwapOrder>("order_insufficient_funds.json")
        assertEquals("", o.transaction)
        assertEquals(1, o.errorCodeInt)
        assertEquals("Insufficient funds", o.errorMessage)
        assertEquals(SwapProblem.INSUFFICIENT_FUNDS, SwapErrors.forOrderError(o))
    }

    @Test
    fun `error envelope decodes to a WorkerException`() {
        val text = checkNotNull(javaClass.getResource("/fixtures/error_bad_request.json")).readText()
        val e = parseWorkerError(400, text)
        assertEquals("BAD_REQUEST", e.code)
        assertEquals(400, e.status)
        assertEquals("That doesn't look like a token.", loadErrorMessage(e))
        assertEquals("HTTP_502", parseWorkerError(502, "<html>bad gateway</html>").code)
    }

    @Test
    fun `dollar-prefixed symbols display bare`() {
        assertEquals("WIF", displaySymbol("\$WIF"))
        assertNull(displaySymbol(" "))
    }

    @Test
    fun `wallet identity decodes SGT, skr domain and partial flags`() {
        val full = ScouterJson.decodeFromString<WalletIdentityResponse>(
            """{"hasSgt":true,"skrDomain":"alice.skr","partial":false,"stale":false,"mode":"analyst"}""",
        )
        assertEquals(true, full.hasSgt)
        assertEquals("alice.skr", full.skrDomain)
        assertFalse(full.partial)
        assertFalse(full.stale)

        val plain = ScouterJson.decodeFromString<WalletIdentityResponse>(
            """{"hasSgt":false,"skrDomain":null,"partial":false,"stale":false,"mode":"public"}""",
        )
        assertEquals(false, plain.hasSgt)
        assertNull(plain.skrDomain)

        val partial = ScouterJson.decodeFromString<WalletIdentityResponse>(
            """{"hasSgt":null,"skrDomain":"alice.skr","partial":true}""",
        )
        assertNull(partial.hasSgt)
        assertEquals("alice.skr", partial.skrDomain)
        assertTrue(partial.partial)
    }

    private companion object {
        const val TSLAX = "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB"
        const val FAKE = "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump"
        const val SOL = "So11111111111111111111111111111111111111112"
        const val USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"
    }
}
