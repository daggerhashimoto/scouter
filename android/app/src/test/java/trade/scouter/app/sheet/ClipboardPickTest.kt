package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import trade.scouter.app.scanner.Detected.Cashtag
import trade.scouter.app.scanner.Detected.Mint

class ClipboardPickTest {

    @Test
    fun `prefers a mint over a ticker that comes first`() {
        assertEquals(Mint(BONK), clipboardPick("\$WIF is pumping, CA: $BONK"))
    }

    @Test
    fun `takes the first mint when there are several`() {
        assertEquals(Mint(BONK), clipboardPick("$BONK\n$USDC"))
    }

    @Test
    fun `falls back to the first ticker`() {
        assertEquals(Cashtag("TSLAx"), clipboardPick("buy \$TSLAx and \$JUP"))
    }

    @Test
    fun `a bare copied mint is picked`() {
        assertEquals(Mint(USDC), clipboardPick("  $USDC\n"))
    }

    @Test
    fun `nothing scoutable gives null`() {
        assertNull(clipboardPick(null))
        assertNull(clipboardPick(""))
        assertNull(clipboardPick("   "))
        assertNull(clipboardPick("lunch at 1? costs \$12"))
        assertNull(clipboardPick("https://example.com/token/abc"))
    }

    @Test
    fun `only the first 10k characters are scanned`() {
        assertNull(clipboardPick("x ".repeat(MAX_SCOUT_TEXT) + BONK))
    }

    @Test
    fun `search input becomes a query`() {
        assertEquals("\$BONK", searchQuery("BONK"))
        assertEquals("\$BONK", searchQuery(" \$BONK "))
        assertEquals(BONK, searchQuery(BONK))
    }

    private companion object {
        const val BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
        const val USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"
    }
}
