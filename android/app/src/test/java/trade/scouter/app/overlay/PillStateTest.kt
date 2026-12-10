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

    private companion object {
        const val BONK_MINT = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    }
}
