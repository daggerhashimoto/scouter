package trade.scouter.app.ui.sandbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.scanner.Detected

class SandboxHighlightTest {

    @Test
    fun `spans cover cashtags including the dollar sign and full mints`() {
        val text = "NEW: \$TSLAx pool just opened\nCA: $FAKE_TSLAX_MINT"
        val spans = tokenSpans(text)
        assertEquals(listOf("\$TSLAx", FAKE_TSLAX_MINT), spans.map { text.substring(it.start, it.end) })
        assertEquals(listOf("\$TSLAx", FAKE_TSLAX_MINT), spans.map { it.query })
        assertTrue(spans[0].detected is Detected.Cashtag)
        assertTrue(spans[1].detected is Detected.Mint)
    }

    @Test
    fun `spans keep repeats and skip prices and truncated addresses`() {
        val text = "\$WIF \$BONK \$wif paid \$100, see CDEH…pump"
        assertEquals(listOf("\$WIF", "\$BONK", "\$wif"), tokenSpans(text).map { text.substring(it.start, it.end) })
    }

    @Test
    fun `plain text has no spans`() {
        assertEquals(emptyList<TokenSpan>(), tokenSpans("that CA doesn't look like the real one"))
    }

    @Test
    fun `sandbox mentions every required token`() {
        val keys = (MOCK_CHAT + MOCK_FEED).flatMap { tokenSpans(it.text) }.map { it.detected.key }.toSet()
        listOf("\$NVDAX", "\$TSLAX", "\$BONK", "\$JUP", "\$WIF", "\$FWOG", MICROCAP_MINT, FAKE_TSLAX_MINT).forEach {
            assertTrue("missing $it", it in keys)
        }
    }

    @Test
    fun `the fake TSLAx is planted in both the chat and the feed`() {
        listOf(MOCK_CHAT, MOCK_FEED).forEach { messages ->
            assertTrue(messages.any { m -> tokenSpans(m.text).any { it.detected == Detected.Mint(FAKE_TSLAX_MINT) } })
        }
    }

    @Test
    fun `every highlighted token has a price chip mint`() {
        (MOCK_CHAT + MOCK_FEED).flatMap { tokenSpans(it.text) }.forEach {
            assertNotNull("no mint for ${it.detected.key}", it.detected.sandboxMint())
        }
    }

    @Test
    fun `every tile is priced and the copycat tile is the planted fake`() {
        SANDBOX_TOKENS.forEach { assertTrue("no price for ${it.symbol}", it.mint in SANDBOX_MINTS.values) }
        assertEquals(listOf(FAKE_TSLAX_MINT), SANDBOX_TOKENS.filter { it.group == SandboxGroup.COPYCAT }.map { it.mint })
        assertTrue(SANDBOX_TOKENS.filter { it.group == SandboxGroup.COPYCAT }.all { it.query == FAKE_TSLAX_MINT })
    }
}
