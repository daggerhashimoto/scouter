package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ScouterCheck
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.Verification

class SpottedSightingTest {

    private val mint = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    private val hud = TokenHud(
        mint = mint,
        symbol = "Bonk",
        name = "Bonk",
        image = "https://cg/bonk.png",
        priceUsd = 0.00002,
        scouterCheck = ScouterCheck(Verdict.CAUTION),
    )
    private val candidate = Candidate(mint, "\$BONK", "Bonk (Jupiter)", icon = "https://jup/bonk.webp", priceUsd = 0.5, scouterCheck = Verification.VERIFIED)

    @Test
    fun `missing verification cannot turn a cached positive badge into a complete check`() {
        val positive = hud.copy(isVerified = true, scouterCheck = ScouterCheck(Verdict.SAFE))
        val intel = IntelState(selected = candidate, mint = mint, hud = positive, verificationFailed = true)
        assertNull(statusBadge(intel))
        val record = checkNotNull(spottedSighting(mint, "share", positive, candidate, 1, verificationFailed = true))
        assertNull(record.firstIdentity)
        assertEquals(false, record.firstChecksComplete)
        assertNull(intel.copy(hud = positive.copy(stale = true)).priceUsd)
        assertNull(intel.copy(hud = positive.copy(priceUsd = null)).priceUsd)
    }

    @Test
    fun `builds the entry from the CoinGecko payload and the request source`() {
        val e = checkNotNull(spottedSighting(mint, "org.telegram.messenger", hud, candidate, 1_000))
        assertEquals(mint, e.mint)
        assertEquals("Bonk", e.symbol)
        assertEquals("https://cg/bonk.png", e.imageUrl)
        assertEquals(0.00002, e.firstPriceUsd)
        assertEquals(Verdict.CAUTION, e.verdict)
        assertEquals(SpottedSource.TELEGRAM, e.source)
        assertEquals(1_000L, e.firstSeenMillis)
        assertEquals(1_000L, e.lastSeenMillis)
        assertEquals(1, e.count)
    }

    @Test
    fun `never takes the Jupiter price, and drops a zero price`() {
        val noPrice = checkNotNull(spottedSighting(mint, SheetRequest.SOURCE_SEARCH, hud.copy(priceUsd = null), candidate, 1))
        assertNull(noPrice.firstPriceUsd)
        assertNull(checkNotNull(spottedSighting(mint, SheetRequest.SOURCE_SEARCH, hud.copy(priceUsd = 0.0), candidate, 1)).firstPriceUsd)
    }

    @Test
    fun `falls back to the candidate for missing metadata`() {
        val e = checkNotNull(spottedSighting(mint, SheetRequest.SOURCE_SHARE, hud.copy(symbol = null, name = null, image = null), candidate, 1))
        assertEquals("BONK", e.symbol)
        assertEquals("Bonk (Jupiter)", e.name)
        assertEquals("https://jup/bonk.webp", e.imageUrl)
    }

    @Test
    fun `re-opening from Spotted is not a sighting`() {
        assertNull(spottedSighting(mint, SheetRequest.SOURCE_SPOTTED, hud, candidate, 1))
    }
}
