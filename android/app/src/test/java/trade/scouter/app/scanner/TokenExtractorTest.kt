package trade.scouter.app.scanner

import com.funkatronics.encoders.Base58
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.scanner.Detected.Cashtag
import trade.scouter.app.scanner.Detected.Mint

class TokenExtractorTest {

    private fun extract(text: String) = TokenExtractor.extract(text)

    // --- mints ---

    @Test
    fun `known mints decode to 32 bytes`() {
        listOf(SOL, USDC, BONK, JUP, SYSTEM_PROGRAM).forEach {
            assertEquals(it, 32, Base58.decode(it).size)
            assertTrue(it, TokenExtractor.isAddress(it))
        }
    }

    @Test
    fun `finds a bare mint`() {
        assertEquals(listOf(Mint(BONK)), extract("ape into $BONK now"))
    }

    @Test
    fun `rejects base58 of the wrong decoded length`() {
        val tooShort = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQ" // 40 chars, decodes to < 32 bytes
        val tooLong = "z".repeat(44) // decodes to 33 bytes
        assertFalse(TokenExtractor.isAddress(tooShort))
        assertFalse(TokenExtractor.isAddress(tooLong))
        assertEquals(emptyList<Detected>(), extract("$tooShort and $tooLong"))
    }

    @Test
    fun `rejects non-base58 and over-long runs`() {
        val withZero = "0" + USDC.drop(1) // 0 is not base58
        val signature = Base58.encodeToString(ByteArray(64) { (it * 3 + 1).toByte() })
        assertTrue(signature.length > 44)
        assertEquals(emptyList<Detected>(), extract("$withZero $signature ${USDC}x9"))
    }

    @Test
    fun `finds mints inside explorer and launchpad urls`() {
        val generated = Base58.encodeToString(ByteArray(32) { (it * 7 + 3).toByte() })
        val text = """
            https://pump.fun/coin/$generated
            https://dexscreener.com/solana/$BONK
            https://solscan.io/token/$JUP#holders
            https://birdeye.so/token/$USDC?chain=solana
            https://jup.ag/swap/SOL-$SOL
        """.trimIndent()
        assertEquals(listOf(Mint(generated), Mint(BONK), Mint(JUP), Mint(USDC), Mint(SOL)), extract(text))
    }

    @Test
    fun `ignores a transaction signature url`() {
        val signature = Base58.encodeToString(ByteArray(64) { (it * 5 + 2).toByte() })
        assertEquals(emptyList<Detected>(), extract("https://solscan.io/tx/$signature"))
    }

    @Test
    fun `handles surrounding punctuation`() {
        val text = "($BONK), \"$JUP\". [$USDC]; mint:$SOL!"
        assertEquals(listOf(Mint(BONK), Mint(JUP), Mint(USDC), Mint(SOL)), extract(text))
    }

    @Test
    fun `ignores truncated addresses`() {
        val prefix43 = BONK.dropLast(1)
        val text = "DezX…B263 DezX...B263 $prefix43… $prefix43... …${BONK.drop(1)} ...${BONK.drop(1)}"
        assertEquals(emptyList<Detected>(), extract(text))
    }

    // --- cashtags ---

    @Test
    fun `finds cashtags with case preserved`() {
        assertEquals(listOf(Cashtag("TSLAx"), Cashtag("bonk"), Cashtag("WIF")), extract("\$TSLAx and \$bonk, \$WIF."))
    }

    @Test
    fun `cashtag key is case-insensitive and dedupes to first spelling`() {
        assertEquals("\$BONK", Cashtag("bonk").key)
        assertEquals(listOf(Cashtag("Bonk")), extract("\$Bonk \$BONK \$bonk"))
    }

    @Test
    fun `ignores dollar amounts`() {
        assertEquals(emptyList<Detected>(), extract("paid \$100, now \$5k, maybe \$1.5m or \$0.002"))
    }

    @Test
    fun `cashtag needs 2 to 12 characters`() {
        assertEquals(listOf(Cashtag("AB"), Cashtag("ABCDEFGHIJKL")), extract("\$A \$AB \$ABCDEFGHIJKL \$ABCDEFGHIJKLM"))
    }

    @Test
    fun `cashtag must not be glued to a word`() {
        assertEquals(emptyList<Detected>(), extract("US\$BONK \$\$JUP \$JUP_X \$BONK\$"))
    }

    @Test
    fun `ignores non-token fiat and shell cashtags`() {
        assertEquals(listOf(Cashtag("JUP")), extract("paid in \$USD and \$EUR, check \$HOME and \$PATH then buy \$JUP"))
    }

    @Test
    fun `finds mints in telegram bot deep links`() {
        val text = "https://t.me/trojan_bot?start=r_ca_$BONK and https://t.me/maestro?start=c_$JUP"
        assertEquals(listOf(Mint(BONK), Mint(JUP)), extract(text))
    }

    // --- mixed ---

    @Test
    fun `orders mixed results by position and dedupes`() {
        val text = "\$JUP is $JUP, also \$BONK $BONK and \$jup again $JUP"
        assertEquals(listOf(Cashtag("JUP"), Mint(JUP), Cashtag("BONK"), Mint(BONK)), extract(text))
    }

    @Test
    fun `empty text yields nothing`() {
        assertEquals(emptyList<Detected>(), extract(""))
    }

    private companion object {
        const val SOL = "So11111111111111111111111111111111111111112"
        const val USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"
        const val BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
        const val JUP = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"
        const val SYSTEM_PROGRAM = "11111111111111111111111111111111"
    }
}
