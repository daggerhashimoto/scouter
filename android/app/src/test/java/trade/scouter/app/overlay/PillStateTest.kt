package trade.scouter.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.Detection

class PillStateTest {
    private val bonk = Detection(Detected.Cashtag("BONK"), "org.telegram.messenger")

    @Test
    fun `no detection means tucked and a clipboard scout`() {
        val state = PillState()
        assertNull(state.label(now = 0))
        assertEquals(PillTarget.Clipboard, state.target(now = 0))
    }

    @Test
    fun `label shows until the tuck, then hides`() {
        val state = PillState(labelMs = 8_000, freshMs = 60_000)
        state.onDetection(bonk, now = 1_000)
        assertEquals("\$BONK", state.label(now = 1_000))
        assertEquals("\$BONK", state.label(now = 8_999))
        assertNull(state.label(now = 9_000))
    }

    @Test
    fun `a tucked detection stays tappable until it goes stale`() {
        val state = PillState(labelMs = 8_000, freshMs = 60_000)
        state.onDetection(bonk, now = 0)
        assertEquals(PillTarget.Token(bonk), state.target(now = 30_000))
        assertEquals(PillTarget.Clipboard, state.target(now = 60_000))
    }

    @Test
    fun `a newer detection replaces the older one and restarts the clock`() {
        val state = PillState(labelMs = 8_000, freshMs = 60_000)
        val mint = Detection(Detected.Mint(BONK_MINT), "com.twitter.android")
        state.onDetection(bonk, now = 0)
        state.onDetection(mint, now = 50_000)
        assertEquals(PillTarget.Token(mint), state.target(now = 100_000))
        assertEquals(BONK_MINT, state.label(now = 50_001))
    }

    @Test
    fun `clear forgets the detection`() {
        val state = PillState()
        state.onDetection(bonk, now = 0)
        state.clear()
        assertNull(state.label(now = 1))
        assertEquals(PillTarget.Clipboard, state.target(now = 1))
    }

    private companion object {
        const val BONK_MINT = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    }
}
