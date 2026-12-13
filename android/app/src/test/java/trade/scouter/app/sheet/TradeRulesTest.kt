package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.data.TopHolder
import trade.scouter.app.data.WalletResponse
import trade.scouter.app.data.WalletToken
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.USDC_MINT
import trade.scouter.app.ui.components.BadgeKind
import java.math.BigDecimal
import java.math.BigInteger

/** Default pay asset, the insufficient-balance state, the hold requirement, the receipt exit and the holders bar. */
class TradeRulesTest {
    @Test
    fun `practice stays locked through picking searching and history while live routes stay independent`() {
        val tokens = trade.scouter.app.scanner.TokenExtractor.extract(trade.scouter.app.ui.sandbox.SAMPLE_MESSAGE)
        assertEquals(2, tokens.size)
        for (source in listOf(SheetRequest.SOURCE_SANDBOX, SheetRequest.SOURCE_SANDBOX_HISTORY)) {
            val request = SheetRequest.of(tokens, source)
            assertTrue(request.practice && request.listing)
            assertTrue(request.copy(token = tokens.first()).practice)
            assertTrue(narrowedRequest(request, listOf(tokens.last())).practice)
            assertTrue(request.searching(tokens.first()).practice)
            assertEquals(ReceiptExit.DONE, receiptExit(source, false))
        }
        assertNull(spottedSighting(BONK, SheetRequest.SOURCE_SANDBOX_HISTORY, trade.scouter.app.data.TokenHud(BONK), null, 0))
        listOf("search", "share", "clipboard", "spotted", "com.twitter.android", "org.telegram.messenger").forEach {
            assertTrue(!SheetRequest.of(tokens, it).practice)
        }
    }

    private val bonk = Asset(BONK, "BONK", 5)
    private val prices = mapOf(SOL_MINT to 140.0, USDC_MINT to 1.0)

    private fun bag(sol: Double? = null, usdc: Double? = null, bonkAmount: Double? = null) = WalletBag(
        WALLET,
        BONK,
        listOfNotNull(
            sol?.let { WalletToken(SOL_MINT, "SOL", amount = it) },
            usdc?.let { WalletToken(USDC_MINT, "USDC", amount = it) },
            bonkAmount?.let { WalletToken(BONK, "BONK", amount = it) },
        ).associateBy { it.mint },
    )

    private fun usd(v: String) = BigDecimal(v)

    // --- default pay asset ---

    @Test
    fun `no wallet pays with SOL`() {
        assertEquals(QuoteAsset.SOL, defaultPayAsset(false, null, BONK, DEFAULT_TRADE_USD, prices))
    }

    @Test
    fun `a wallet whose balances are still loading keeps what is shown`() {
        assertNull(defaultPayAsset(true, null, BONK, DEFAULT_TRADE_USD, prices))
    }

    @Test
    fun `SOL when spendable SOL covers the amount`() {
        // 0.05 SOL less the 0.01 reserve = 0.04 SOL = $5.60
        assertEquals(QuoteAsset.SOL, defaultPayAsset(true, bag(sol = 0.05, usdc = 50.0), BONK, usd("5"), prices))
    }

    @Test
    fun `USDC when SOL can't cover it but USDC can`() {
        assertEquals(QuoteAsset.USDC, defaultPayAsset(true, bag(sol = 0.05, usdc = 50.0), BONK, usd("10"), prices))
    }

    @Test
    fun `the user's wallet - SOL under the reserve, 21 cents of USDC - defaults to USDC`() {
        // 0.0069 SOL is about $0.97 held but nothing spendable; neither covers $1, USDC can spend more.
        assertEquals(QuoteAsset.USDC, defaultPayAsset(true, bag(sol = 0.0069, usdc = 0.21), BONK, DEFAULT_TRADE_USD, prices))
    }

    @Test
    fun `neither covers - the one that can spend more`() {
        assertEquals(QuoteAsset.SOL, defaultPayAsset(true, bag(sol = 0.015, usdc = 0.21), BONK, usd("5"), prices))
        assertEquals(QuoteAsset.USDC, defaultPayAsset(true, bag(sol = 0.011, usdc = 0.50), BONK, usd("5"), prices))
    }

    @Test
    fun `an empty wallet is a tie, and a tie is SOL`() {
        assertEquals(QuoteAsset.SOL, defaultPayAsset(true, bag(), BONK, DEFAULT_TRADE_USD, prices))
    }

    @Test
    fun `an unpriced asset never counts as covering`() {
        assertEquals(QuoteAsset.USDC, defaultPayAsset(true, bag(sol = 5.0, usdc = 2.0), BONK, DEFAULT_TRADE_USD, mapOf(USDC_MINT to 1.0)))
    }

    @Test
    fun `a sheet for SOL or USDC itself pays with the other one`() {
        assertEquals(QuoteAsset.SOL, defaultPayAsset(true, bag(usdc = 100.0), USDC_MINT, DEFAULT_TRADE_USD, prices))
        assertEquals(QuoteAsset.USDC, defaultPayAsset(false, null, SOL_MINT, DEFAULT_TRADE_USD, prices))
    }

    // --- insufficient balance ---

    private fun shortfall(
        bag: WalletBag?,
        spend: Long?,
        side: Side = Side.BUY,
        pay: QuoteAsset = QuoteAsset.SOL,
        amountUsd: String? = "1",
        connected: Boolean = true,
    ) = swapShortfall(connected, bag, side, bonk, pay, spend?.let(BigInteger::valueOf), amountUsd?.let(::usd), prices, 0.0000187)

    @Test
    fun `no wallet, unknown balances or nothing planned is never a shortfall`() {
        assertNull(shortfall(bag(sol = 0.0069), 7_000_000, connected = false))
        assertNull(shortfall(null, 7_000_000))
        assertNull(shortfall(bag(sol = 0.0069), null))
    }

    @Test
    fun `a buy within the spendable balance is fine`() {
        // 0.05 SOL - 0.01 reserve = 40,000,000 lamports spendable
        assertNull(shortfall(bag(sol = 0.05), 40_000_000))
    }

    @Test
    fun `a preset covered by SOL may request a wallet quote even if it would use part of the MAX reserve`() {
        val holdings = bag(sol = 0.015)
        assertNull(shortfall(holdings, 7_142_857))
        assertEquals(BigInteger.valueOf(5_000_000), maxSpend(WALLET, holdings, Side.BUY, bonk, QuoteAsset.SOL))
    }

    @Test
    fun `a small custom amount can be quoted below the MAX reserve without enabling MAX`() {
        val holdings = bag(sol = 0.0069)
        assertNull(shortfall(holdings, 1_000_000, amountUsd = "0.14"))
        assertNull(maxSpend(WALLET, holdings, Side.BUY, bonk, QuoteAsset.SOL))
        assertEquals("SOL", shortfall(holdings, 6_900_001)!!.spend.symbol)
    }

    @Test
    fun `an incomplete scan or missing SOL amount is not evidence of a zero balance`() {
        val partial = WalletResponse(available = true, truncated = true)
        assertNull(shortfall(walletBag(WALLET, BONK, partial), 7_142_857))
        val missingAmount = partial.copy(truncated = false, tokens = listOf(WalletToken(SOL_MINT, "SOL", amount = null)))
        assertNull(shortfall(walletBag(WALLET, BONK, missingAmount), 7_142_857))
    }

    @Test
    fun `a shortfall explains the actual input and the wallet balance`() {
        val shortage = shortfall(bag(sol = 0.0069), 7_142_857)!!
        assertEquals("You have 0.0069 SOL. This trade needs 0.007142857 SOL before fees.", shortfallText(shortage))
    }

    @Test
    fun `the sheet warns when a covered SOL amount leaves little room for fees`() {
        val holdings = bag(sol = 0.015)
        val amount = BigInteger.valueOf(7_142_857)
        assertEquals("0.007857143 SOL left before fees and account rent.", solFeeNote(holdings, QuoteAsset.SOL.asset, amount))
        assertNull(solFeeNote(holdings.copy(stale = true), QuoteAsset.SOL.asset, amount))
        assertNull(solFeeNote(holdings, bonk, amount))
        assertNull(solFeeNote(holdings, QuoteAsset.SOL.asset, BigInteger.valueOf(5_000_000)))
        assertNull(solFeeNote(holdings, QuoteAsset.SOL.asset, BigInteger.valueOf(16_000_000)))
    }

    @Test
    fun `MAX distinguishes an unknown refreshed balance from SOL below its reserve`() {
        val asset = QuoteAsset.SOL.asset
        val incomplete = bag().copy(truncated = true)
        assertEquals("Couldn’t refresh your balance. Try MAX again.", maxUnavailableText(incomplete, asset))
        assertEquals(maxUnavailableText(null, asset), maxUnavailableText(bag(sol = 0.5).copy(stale = true), asset))
        assertEquals("Your 0.0069 SOL balance is within the MAX reserve.", maxUnavailableText(bag(sol = 0.0069), asset))
        assertEquals("This wallet has no SOL available for MAX.", maxUnavailableText(bag(), asset))
    }

    @Test
    fun `selling SOL uses the same input rule and retains the MAX reserve`() {
        val sol = QuoteAsset.SOL.asset
        val holdings = bag(sol = 0.015).copy(mint = SOL_MINT)
        assertNull(swapShortfall(true, holdings, Side.SELL, sol, QuoteAsset.USDC, BigInteger.valueOf(7_142_857), usd("1"), prices, 140.0))
        assertEquals(BigInteger.valueOf(5_000_000), maxSpend(WALLET, holdings, Side.SELL, sol, QuoteAsset.USDC))
    }

    @Test
    fun `if neither MAX covers the requested dollars prefer the asset that can still fund the input`() {
        val holdings = bag(sol = 0.012, usdc = 0.65)
        assertEquals(QuoteAsset.SOL, defaultPayAsset(true, holdings, BONK, usd("1"), prices))
        assertEquals(ShortfallFix.PayWith(QuoteAsset.SOL), shortfall(holdings, 1_000_000, pay = QuoteAsset.USDC)!!.fix)
        assertEquals(QuoteAsset.USDC, defaultPayAsset(true, bag(sol = 0.012, usdc = 2.0), BONK, usd("1"), prices))
    }

    @Test
    fun `SOL under the reserve with enough USDC offers Pay with USDC`() {
        val s = shortfall(bag(sol = 0.0069, usdc = 3.0), 7_142_857)!!
        assertEquals("SOL", s.spend.symbol)
        assertEquals(ShortfallFix.PayWith(QuoteAsset.USDC), s.fix)
    }

    @Test
    fun `the user's wallet paying 1 dollar in USDC offers Use max 21 cents`() {
        val s = shortfall(bag(sol = 0.0069, usdc = 0.21), 1_000_000, pay = QuoteAsset.USDC)!!
        assertEquals("USDC", s.spend.symbol)
        assertEquals(ShortfallFix.UseMax(usd("0.21")), s.fix)
    }

    @Test
    fun `the user's wallet paying 1 dollar in SOL offers its 21 cents of USDC at max`() {
        val s = shortfall(bag(sol = 0.0069, usdc = 0.21), 7_142_857)!!
        assertEquals("SOL", s.spend.symbol)
        assertEquals(ShortfallFix.UseMax(usd("0.21"), QuoteAsset.USDC), s.fix)
    }

    @Test
    fun `max of the larger spendable side`() {
        // 0.0115 SOL spendable 0.0015 = $0.21; USDC $0.50 is more
        assertEquals(ShortfallFix.UseMax(usd("0.50"), QuoteAsset.USDC), shortfall(bag(sol = 0.0115, usdc = 0.5), 40_000_000)!!.fix)
        // SOL $1.40 spendable beats USDC $0.50 for a $5 buy
        assertEquals(ShortfallFix.UseMax(usd("1.40")), shortfall(bag(sol = 0.02, usdc = 0.5), 40_000_000, amountUsd = "5")!!.fix)
    }

    @Test
    fun `a pay asset missing from a loaded bag is held at zero`() {
        val s = shortfall(bag(usdc = 0.0), 7_000_000)!!
        assertNull(s.fix) // nothing spendable anywhere: no one-tap fix
    }

    @Test
    fun `a sell beyond the holding offers MAX of the token`() {
        val s = shortfall(bag(bonkAmount = 1_000.0), 500_000_000, side = Side.SELL, amountUsd = "1")!!
        assertEquals("BONK", s.spend.symbol)
        assertTrue(s.fix is ShortfallFix.UseMax)
        assertEquals(usd("0.01"), (s.fix as ShortfallFix.UseMax).usd) // 1,000 BONK at $0.0000187
    }

    @Test
    fun `a sell within the holding is fine`() {
        assertNull(shortfall(bag(bonkAmount = 1_000.0), 100_000_000, side = Side.SELL))
    }

    // --- hold, exit, holders ---

    @Test
    fun `only DANGER and COPYCAT need the hold`() {
        assertTrue(requiresHold(BadgeKind.DANGER))
        assertTrue(requiresHold(BadgeKind.COPYCAT))
        assertTrue(requiresHold(BadgeKind.COPYCAT_DANGER))
        listOf(BadgeKind.CAUTION, BadgeKind.VERIFIED, BadgeKind.XSTOCK, BadgeKind.UNVERIFIED, null).forEach {
            assertEquals(false, requiresHold(it))
        }
    }

    @Test
    fun `receipt exit says Done inside Scouter and Back when the host is unknown`() {
        assertEquals(ReceiptExit.DONE, receiptExit(SheetRequest.SOURCE_SANDBOX, ownTask = false))
        assertEquals(ReceiptExit.DONE, receiptExit(SheetRequest.SOURCE_SPOTTED, ownTask = false))
        assertEquals(ReceiptExit.DONE, receiptExit(SheetRequest.SOURCE_SEARCH, ownTask = false))
        assertEquals(ReceiptExit.BACK, receiptExit(SheetRequest.SOURCE_SHARE, ownTask = false))
        assertEquals(ReceiptExit.BACK, receiptExit(SheetRequest.SOURCE_CLIPBOARD, ownTask = true))
        assertEquals(ReceiptExit.BACK, receiptExit("unknown", ownTask = true))
        // The pill over the design backdrop uses a sandbox source but opens in its own task.
        assertEquals(ReceiptExit.BACK, receiptExit(SheetRequest.SOURCE_SANDBOX, ownTask = true))
    }

    @Test
    fun `receipt labels distinguish an X post from a Telegram chat`() {
        for (ownTask in listOf(true, false)) {
            assertEquals("Back to X", receiptExit("com.twitter.android", ownTask).label)
            assertEquals("Back to chat", receiptExit("org.telegram.messenger", ownTask).label)
            assertEquals("Back to chat", receiptExit("org.telegram.messenger.web", ownTask).label)
        }
    }

    @Test
    fun `holder bar sorts, caps at ten and keeps the rest`() {
        val holders = (1..12).map { TopHolder(rank = it, address = "a$it", percentage = it.toDouble(), label = if (it == 12) "Raydium" else null) }
        val bar = holderBar(holders)!!
        assertEquals((12 downTo 3).map { it.toDouble() }, bar.shares)
        assertEquals(12.0, bar.largest, 0.0)
        assertEquals("Raydium", bar.largestLabel)
        assertEquals(75.0, bar.top, 1e-9)
        assertEquals(25.0, bar.rest, 1e-9)
        assertEquals(Concentration.HIGH, bar.concentration)
    }

    @Test
    fun `holder bar concentration levels and bad payloads`() {
        fun level(vararg p: Double) = holderBar(p.mapIndexed { i, v -> TopHolder(address = "a$i", percentage = v) })!!.concentration
        assertEquals(Concentration.LOW, level(10.6, 9.5, 6.1, 3.1, 3.0, 2.2, 2.0, 1.8, 1.5, 1.2)) // BONK, 41 %
        assertEquals(Concentration.MEDIUM, level(16.0, 5.0))
        assertEquals(Concentration.MEDIUM, level(12.0, 10.0, 10.0, 10.0, 10.0))
        assertEquals(Concentration.HIGH, level(31.0))
        assertNull(holderBar(null))
        assertNull(holderBar(emptyList()))
        assertNull(holderBar(listOf(TopHolder(address = "x", percentage = null), TopHolder(address = "y", percentage = Double.NaN))))
        val over = holderBar(listOf(TopHolder(address = "a", percentage = 80.0), TopHolder(address = "b", percentage = 80.0)))!!
        assertEquals(100.0, over.top, 1e-9)
        assertEquals(0.0, over.rest, 1e-9)
    }

    private companion object {
        const val WALLET = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"
        const val BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    }
}
