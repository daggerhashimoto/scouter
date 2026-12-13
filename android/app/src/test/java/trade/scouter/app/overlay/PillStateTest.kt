package trade.scouter.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens

class PillStateTest {
    private val jup = Detected.Cashtag("JUP")
    private val wif = Detected.Cashtag("WIF")
    private val mint = Detected.Mint(BONK_MINT)

    @Test
    fun `a mismatch only changes the warning and never replaces the supplied mint`() {
        val address = Detected.Mint("3a59bom116KYcvHZgRgNWfa67PhbeH1gr82YvUfX8gEZ")
        val symbol = Detected.Cashtag("SKR")
        val state = PillState()
        state.onSnapshot(snap(listOf(address, symbol)), 0)
        state.onMints(mapOf(address.key to address.key, symbol.key to "SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3"))
        assertTrue(state.onCopycats(mapOf(address.key to "SKR")))
        assertEquals("\$SKR +1", state.label(90_000))
        assertEquals(listOf(address, symbol), (state.target() as PillTarget.Tokens).tokens)
        state.clear()
        assertFalse(state.danger)
        assertEquals(PillTarget.Clipboard, state.target())
    }

    private fun snap(tokens: List<Detected>, new: List<Detected> = tokens) =
        ScreenTokens("org.telegram.messenger", tokens, new, atMillis = 0)

    @Test
    fun `nothing on screen means tucked and a clipboard scout`() {
        val state = PillState()
        assertNull(state.label(now = 0))
        assertEquals(0, state.count)
        assertEquals(PillTarget.Clipboard, state.target())
    }

    @Test
    fun `one token labels as its cashtag, several as the topmost plus a count`() {
        val state = PillState()
        state.onSnapshot(snap(listOf(jup)), now = 0)
        assertEquals("\$JUP", state.label(now = 0))
        state.onSnapshot(snap(listOf(jup, wif, mint), new = listOf(mint)), now = 10)
        assertEquals("\$JUP +2", state.label(now = 10))
        assertEquals(3, state.count)
    }

    @Test
    fun `a leading mint labels as a short address`() {
        assertEquals("DezX…B263", pillLabel(listOf(mint)))
    }

    @Test
    fun `label shows until the tuck, then hides while the count stays`() {
        val state = PillState(labelMs = 8_000)
        assertTrue(state.onSnapshot(snap(listOf(jup)), now = 1_000))
        assertEquals("\$JUP", state.label(now = 8_999))
        assertNull(state.label(now = 9_000))
        assertEquals(1, state.count)
    }

    @Test
    fun `a snapshot with nothing new keeps the tuck and doesn't glow`() {
        val state = PillState(labelMs = 8_000)
        state.onSnapshot(snap(listOf(jup)), now = 0)
        assertFalse(state.onSnapshot(snap(listOf(wif, jup), new = emptyList()), now = 20_000))
        assertNull(state.label(now = 20_000))
    }

    @Test
    fun `a tap opens the current set, which follows the screen`() {
        val state = PillState()
        state.onSnapshot(snap(listOf(jup, wif)), now = 0)
        assertEquals(PillTarget.Tokens(listOf(jup, wif), "org.telegram.messenger"), state.target())
        state.onSnapshot(snap(listOf(wif), new = emptyList()), now = 5_000)
        assertEquals(PillTarget.Tokens(listOf(wif), "org.telegram.messenger"), state.target())
        state.onSnapshot(ScreenTokens.EMPTY, now = 6_000)
        assertEquals(PillTarget.Clipboard, state.target())
        assertNull(state.label(now = 6_000))
    }

    @Test
    fun `clear forgets the set`() {
        val state = PillState()
        state.onSnapshot(snap(listOf(jup)), now = 0)
        state.clear()
        assertNull(state.label(now = 1))
        assertEquals(PillTarget.Clipboard, state.target())
    }

    @Test
    fun `the topmost copycat leads, else screen order`() {
        val fake = Detected.Mint(FAKE_TSLAX)
        val other = Detected.Mint(BONK_MINT)
        assertEquals(jup, leadToken(listOf(jup, wif, fake)))
        assertEquals(fake, leadToken(listOf(jup, fake, other), mapOf(fake.key to "TSLAx", other.key to "BONK")))
        assertEquals("\$TSLAx +2", pillLabel(listOf(jup, wif, fake), mapOf(fake.key to "TSLAx")))
        assertEquals("\$JUP +2", pillLabel(listOf(jup, wif, fake), mapOf(Detected.Mint(USDC_MINT).key to "USDC"))) // not on screen
        assertNull(leadToken(emptyList(), mapOf(fake.key to "TSLAx")))
    }

    @Test
    fun `a copycat holds the label out in red, pulses once, and the pill returns to normal when it scrolls away`() {
        val fake = Detected.Mint(FAKE_TSLAX)
        val state = PillState(labelMs = 8_000)
        state.onSnapshot(snap(listOf(jup, fake)), now = 0)
        assertFalse(state.danger)
        assertEquals("\$JUP +1", state.label(now = 0))

        assertTrue(state.onCopycats(mapOf(fake.key to "TSLAx")))
        assertTrue(state.danger)
        assertEquals("\$TSLAx +1", state.label(now = 60_000)) // no tuck while it's on screen
        assertFalse(state.onCopycats(mapOf(fake.key to "TSLAx"))) // one pulse per copycat

        state.onSnapshot(snap(listOf(jup), new = emptyList()), now = 61_000)
        assertFalse(state.danger)
        assertNull(state.label(now = 61_000)) // back to the tucked handle
        assertEquals(1, state.count)

        state.onSnapshot(snap(listOf(fake, jup), new = listOf(fake)), now = 70_000)
        assertFalse(state.onCopycats(mapOf(fake.key to "TSLAx"))) // seen before: red again, no second pulse
        assertEquals("\$TSLAx +1", state.label(now = 70_000))
    }

    @Test
    fun `a cashtag and its own mint count once once the verdicts say so`() {
        val jupMint = Detected.Mint(JUP_MINT)
        val state = PillState()
        state.onSnapshot(snap(listOf(jup, wif, jupMint)), now = 0)
        assertEquals("\$JUP +2", state.label(now = 0)) // nothing resolved yet: all distinct
        assertEquals(3, state.count)

        state.onMints(mapOf(jup.key to JUP_MINT, jupMint.key to JUP_MINT))
        assertEquals("\$JUP +1", state.label(now = 0))
        assertEquals(2, state.count) // the tucked handle too

        state.onSnapshot(snap(listOf(jupMint, jup), new = emptyList()), now = 1)
        assertEquals(1, state.count)
        assertEquals(PillTarget.Tokens(listOf(jupMint, jup), "org.telegram.messenger"), state.target()) // the sheet still gets both
    }

    @Test
    fun `a copycat mint never merges with the real cashtag`() {
        val tsla = Detected.Cashtag("TSLAx")
        val fake = Detected.Mint(FAKE_TSLAX)
        val state = PillState()
        state.onSnapshot(snap(listOf(tsla, fake)), now = 0)
        state.onMints(mapOf(tsla.key to REAL_TSLAX, fake.key to FAKE_TSLAX))
        state.onCopycats(mapOf(fake.key to "TSLAx"))
        assertEquals("\$TSLAx +1", state.label(now = 0))
        assertEquals(2, state.count)
    }

    @Test
    fun `clear forgets the known mints`() {
        val jupMint = Detected.Mint(JUP_MINT)
        val state = PillState()
        state.onMints(mapOf(jup.key to JUP_MINT, jupMint.key to JUP_MINT))
        state.clear()
        state.onSnapshot(snap(listOf(jup, jupMint)), now = 0)
        assertEquals("\$JUP +1", state.label(now = 0))
    }

    private companion object {
        const val JUP_MINT = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"
        const val REAL_TSLAX = "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB"
        const val BONK_MINT = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
        const val USDC_MINT = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"
        const val FAKE_TSLAX = "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump"
    }
}
