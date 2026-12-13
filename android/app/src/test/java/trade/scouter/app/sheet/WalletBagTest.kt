package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.data.ScouterJson
import trade.scouter.app.data.WalletResponse
import trade.scouter.app.data.WalletToken
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.Verification
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.USDC_MINT
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import java.math.BigDecimal
import java.math.BigInteger
import java.time.Instant

/** `/v1/wallet` decoding, the "Your bag" row and the MAX gate, from the worker/API.md examples. */
class WalletBagTest {
    @Test
    fun `ownership is exact current optional and independent of PnL`() {
        val posted = Candidate("fake", "JUP", "Unverified")
        val verified = Candidate(JUP, "jup", "Jupiter", isVerified = true, scouterCheck = Verification.VERIFIED)
        val pair = checkNotNull(compareMints(posted, listOf(verified)))
        assertNull(compareMints(posted, listOf(verified, verified.copy(mint = "variant"))))
        assertNull(compareMints(posted, listOf(verified.copy(symbol = "JUPSOL"))))
        assertNull(compareMints(posted, listOf(verified.copy(mint = "fake"))))
        val coin = WalletToken(JUP, "JUP", amount = 1.0)
        val current = bag(JUP, coin).copy(asOfMillis = 100, fetchedAtMillis = 100)
        fun note(b: WalletBag) = holdingNote(pair, WALLET, b, 200, null)
        assertNotNull(note(current))
        assertNull(note(current.copy(holdings = emptyMap())))
        assertNull(note(current.copy(holdings = mapOf(JUP to coin.copy(amount = Double.NaN)))))
        assertNull(note(current.copy(holdings = mapOf("fake" to coin.copy(mint = "fake")))))
        assertNull(note(current.copy(wallet = "different")))
        assertNull(note(current.copy(truncated = true)))
        assertNull(note(current.copy(stale = true)))
        assertNull(note(current.copy(asOfMillis = null)))
        assertNull(holdingNote(pair, WALLET, current, 30_100, null))
        assertNull(holdingNote(pair, WALLET, current, 200, 150))
        assertNull(holdingNote(pair, null, current, 200, null))
        val both = current.copy(holdings = mapOf(JUP to coin, "fake" to coin.copy(mint = "fake")))
        assertTrue(note(both)!!.contains("both"))
    }

    private fun fixture(name: String): WalletResponse =
        ScouterJson.decodeFromString(checkNotNull(javaClass.getResource("/fixtures/$name")) { name }.readText())

    private val jup = Asset(JUP, "JUP", 6)
    private val bonk = Asset(BONK, "Bonk", 5)

    private fun bag(mint: String, vararg tokens: WalletToken, wallet: String = WALLET) =
        WalletBag(wallet, mint, tokens.associateBy { it.mint })

    @Test
    fun `wallet JSON decodes with null P&L`() {
        val r = fixture("wallet_jup_sol.json")
        assertTrue(r.available)
        assertFalse(r.truncated)
        assertEquals(82, r.totalHoldings)
        assertEquals(2, r.tokens.size)
        val j = r.tokens.first { it.mint == JUP }
        assertEquals(6, j.decimals)
        assertEquals(201464325.257765, checkNotNull(j.amount), 0.0)
        assertEquals(39488453.0152985, checkNotNull(j.valueUsd), 1e-6)
        assertNull(j.unrealizedPnlUsd)
        assertNull(j.pnlPct)
        assertNull(j.avgBuyPriceUsd)
        val b = checkNotNull(walletBag(WALLET, JUP, r))
        assertEquals(Instant.parse("2026-12-10T22:39:09Z").toEpochMilli(), b.asOfMillis)
        assertEquals(1.018536793, checkNotNull(b.amountOf(SOL_MINT)), 0.0)
        assertNull(b.amountOf(USDC_MINT)) // not in the answer: not held
    }

    @Test
    fun `wallet JSON decodes a token with P&L`() {
        val r = fixture("wallet_bonk_pnl.json")
        val t = r.tokens.single()
        assertEquals(-93.2719385192557, checkNotNull(t.pnlPct), 1e-12)
        assertEquals(-0.000019892660691244866, checkNotNull(t.unrealizedPnlUsd), 1e-20)
        assertEquals(-238033.54923133267, checkNotNull(t.realizedPnlUsd), 1e-9)
        assertTrue(r.truncated)
        assertTrue(r.stale)
        assertTrue(checkNotNull(walletBag(WALLET, BONK, r)).stale)
    }

    @Test
    fun `public mode has no bag`() {
        val r = fixture("wallet_public.json")
        assertFalse(r.available)
        assertNull(walletBag(WALLET, JUP, r))
        // A body missing every key decodes to the same thing.
        assertNull(walletBag(WALLET, JUP, ScouterJson.decodeFromString<WalletResponse>("{}")))
    }

    @Test
    fun `one call asks for the token and both pay assets`() {
        assertEquals(listOf(JUP, SOL_MINT, USDC_MINT), bagMints(JUP))
        assertEquals(listOf(SOL_MINT, USDC_MINT), bagMints(SOL_MINT))
    }

    @Test
    fun `bag row shows amount, value and P&L`() {
        val line = checkNotNull(
            bagLine(bag(JUP, WalletToken(JUP, "JUP", amount = 1234.5, valueUsd = 512.4, unrealizedPnlUsd = 42.1, pnlPct = 8.9)), "JUP"),
        )
        assertEquals("1,234 JUP · $512.40", line.holding)
        assertEquals("+$42.10 (+8.9%)", line.pnl)
        assertEquals(Mint, line.pnlColor)
        assertFalse(line.stale)
    }

    @Test
    fun `a loss is red with true minus signs`() {
        val line = checkNotNull(
            bagLine(bag(JUP, WalletToken(JUP, amount = 10.0, valueUsd = 21.93, unrealizedPnlUsd = -3.07, pnlPct = -12.28)), "JUP"),
        )
        assertEquals("−$3.07 (−12.3%)", line.pnl)
        assertEquals(Crimson, line.pnlColor)
    }

    @Test
    fun `null P&L shows amount and value only`() {
        val line = checkNotNull(bagLine(walletBag(WALLET, JUP, fixture("wallet_jup_sol.json")), "JUP"))
        // A whale bag compacts so the row fits the HUD.
        assertEquals("201.46M JUP · $39.49M", line.holding)
        assertNull(line.pnl)
        assertEquals(TextMuted, line.pnlColor)
    }

    @Test
    fun `tiny bags keep their digits`() {
        val line = checkNotNull(bagLine(walletBag(WALLET, BONK, fixture("wallet_bonk_pnl.json")), "Bonk"))
        assertEquals("0.7642 Bonk · <$0.01", line.holding)
        assertEquals("<$0.01 (−93.3%)", line.pnl)
        assertEquals(Crimson, line.pnlColor)
        assertTrue(line.stale)
    }

    @Test
    fun `the Seeker wallet's bag fits without truncation`() {
        // Device test, 2026-12-11: 2.557085 JUP worth $0.494, P&L −$0.007164 (−1.4%).
        val line = checkNotNull(
            bagLine(bag(JUP, WalletToken(JUP, "JUP", amount = 2.557085, valueUsd = 0.494, unrealizedPnlUsd = -0.007164, pnlPct = -1.4)), "JUP"),
        )
        assertEquals("2.557 JUP · $0.49", line.holding)
        assertEquals("−$0.01 (−1.4%)", line.pnl)
    }

    @Test
    fun `bag dollars are cents, under a cent, or compact`() {
        assertEquals("$0.49", formatBagUsd(0.494))
        assertEquals("$0.01", formatBagUsd(0.007164))
        assertEquals("<$0.01", formatBagUsd(0.004))
        assertEquals("<$0.01", formatBagUsd(0.00000143))
        assertEquals("$0.00", formatBagUsd(0.0))
        assertEquals("$1,234.56", formatBagUsd(1234.555))
        assertEquals("$99,999.99", formatBagUsd(99_999.99))
        assertEquals("$39.49M", formatBagUsd(39488453.0))
        assertEquals("−$0.01", signedBagUsd(-0.007164))
        assertEquals("+$42.10", signedBagUsd(42.1))
        assertEquals("<$0.01", signedBagUsd(-0.0000198))
        assertEquals("$0.00", signedBagUsd(0.0))
    }

    @Test
    fun `amounts keep about 4 significant digits`() {
        assertEquals("2.557", formatBagAmount(2.557085))
        assertEquals("0.4957", formatShortAmount(BigDecimal("0.495737")))
        assertEquals("0.00001234", formatShortAmount(BigDecimal("0.0000123456")))
        assertEquals("999.9", formatShortAmount(BigDecimal("999.99")))
        assertEquals("1,234", formatShortAmount(BigDecimal("1234.5")))
        assertEquals("201.46M", formatShortAmount(BigDecimal("201464325.257765")))
        assertEquals("1.20B", formatShortAmount(BigDecimal("1200000000")))
        assertEquals("0", formatShortAmount(BigDecimal.ZERO))
    }

    @Test
    fun `quote strip figures are short and whole`() {
        // Device test: "MAX 2.5571 JUP → ~0.495737 USDC · Impact −0.17…".
        assertEquals("0.4957 USDC", shortAmountText(BigInteger.valueOf(495_737), QuoteAsset.USDC.asset))
        assertEquals("—", shortAmountText(null, QuoteAsset.USDC.asset))
        assertEquals("−0.17%", impactText(-0.1712))
        assertEquals("0.04%", impactText(0.04))
        assertEquals("—", impactText(null))
    }

    @Test
    fun `no value hides the value, not the row`() {
        val line = checkNotNull(bagLine(bag(JUP, WalletToken(JUP, amount = 3.0)), "\$JUP"))
        assertEquals("3 JUP", line.holding)
    }

    @Test
    fun `a token that isn't held has no row`() {
        assertNull(bagLine(bag(JUP, WalletToken(JUP, amount = 0.0, valueUsd = 0.0)), "JUP"))
        assertNull(bagLine(bag(JUP, WalletToken(JUP, amount = null, valueUsd = 5.0)), "JUP"))
        assertNull(bagLine(bag(JUP, WalletToken(SOL_MINT, amount = 1.0)), "JUP"))
        // Truncated scan and the mint absent: unknown, so hidden too.
        assertNull(bagLine(walletBag(WALLET, JUP, fixture("wallet_bonk_pnl.json")), "JUP"))
        assertNull(bagLine(null, "JUP"))
    }

    @Test
    fun `no wallet means no row and no MAX`() {
        val loaded = checkNotNull(walletBag(WALLET, JUP, fixture("wallet_jup_sol.json")))
        // With the wallet connected, both show.
        assertNotNull(bagLine(visibleBag(WALLET, JUP, loaded), "JUP"))
        assertNotNull(maxSpend(WALLET, loaded, Side.SELL, jup, QuoteAsset.SOL))
        // Without it, neither does, even with a bag still loaded.
        assertNull(visibleBag(null, JUP, loaded))
        assertNull(bagLine(visibleBag(null, JUP, loaded), "JUP"))
        assertNull(maxSpend(null, loaded, Side.SELL, jup, QuoteAsset.SOL))
        assertNull(maxSpend(null, loaded, Side.BUY, jup, QuoteAsset.SOL))
        assertNull(maxSpend(WALLET, null, Side.BUY, jup, QuoteAsset.SOL))
    }

    @Test
    fun `a bag for another wallet or token is never shown`() {
        val loaded = checkNotNull(walletBag(WALLET, JUP, fixture("wallet_jup_sol.json")))
        assertNull(visibleBag("OtherWallet1111111111111111111111111111111", JUP, loaded))
        assertNull(visibleBag(WALLET, BONK, loaded))
        assertNull(visibleBag(WALLET, null, loaded))
        assertNull(maxSpend(WALLET, loaded, Side.SELL, bonk, QuoteAsset.SOL))
    }

    @Test
    fun `MAX amounts follow the side and pay asset`() {
        val loaded = checkNotNull(walletBag(WALLET, JUP, fixture("wallet_jup_sol.json")))
        assertNull(maxSpend(WALLET, loaded.copy(stale = true), Side.BUY, jup, QuoteAsset.SOL))
        assertEquals(BigInteger.valueOf(1_008_536_793), maxSpend(WALLET, loaded, Side.BUY, jup, QuoteAsset.SOL))
        assertNull(maxSpend(WALLET, loaded, Side.BUY, jup, QuoteAsset.USDC)) // no USDC held
        assertEquals(BigInteger.valueOf(201_464_325_257_765), maxSpend(WALLET, loaded, Side.SELL, jup, QuoteAsset.USDC))
    }

    @Test
    fun `after a real swap only balances updated since then are current`() {
        val swapped = Instant.parse("2026-12-10T22:39:00Z").toEpochMilli()
        val loaded = checkNotNull(walletBag(WALLET, JUP, fixture("wallet_jup_sol.json"))) // asOf 22:39:09
        assertTrue(bagIsCurrent(loaded, null))
        assertTrue(bagIsCurrent(loaded, swapped))
        assertFalse(bagIsCurrent(loaded, swapped + 60_000))
        assertFalse(bagIsCurrent(loaded.copy(asOfMillis = null), swapped))
    }

    private companion object {
        const val WALLET = "6tZT9AUcQn4iHMH79YZEXSy55kDLQ4VbA3PMtfLVNsFX"
        const val JUP = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"
        const val BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    }
}
