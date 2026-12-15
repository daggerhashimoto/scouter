package trade.scouter.app.sheet

import trade.scouter.app.BuildConfig

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ScouterCheck
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.Verification
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.HudPriceParts
import java.math.BigDecimal

class ReceiptModelTest {

    private val bonk = Asset("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", "BONK", 5)
    private val jup = Asset("JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", "JUP", 6)
    private val sol = QuoteAsset.SOL.asset

    private val paperBuy = SwapReceipt(
        id = "r1", paper = true, side = Side.BUY, token = bonk, input = sol, output = bonk,
        inAmount = "7142857", outAmount = "53856094000", fillPriceUsd = 0.000001857, usdValue = 1.0, timeMillis = 1_765_421_295_000,
    )
    private val sell = SwapReceipt(
        id = "r2", paper = false, side = Side.SELL, token = jup, input = jup, output = sol,
        inAmount = "2557000", outAmount = "21304115", fillPriceUsd = 0.4957, usdValue = 1.27, timeMillis = 1_765_421_295_000,
        signature = "FixtureSig1111111111111111111111111111111111111111111111111111111FAKE",
    )

    private fun candles(n: Int, start: Double = 1.0) = (0 until n).map { i -> listOf(1_765_400_000.0 + i * 3_600, 1.0, 1.0, 1.0, start + i, 10.0) }

    private fun intel(
        hud: TokenHud? = TokenHud(mint = bonk.mint, symbol = "BONK", name = "Bonk", image = "https://cg/bonk.png", timeframe = "1h", candles = candles(60), isVerified = true, scouterCheck = ScouterCheck(Verdict.SAFE)),
        selected: Candidate? = Candidate(bonk.mint, "BONK", "Bonk", icon = "https://jup/bonk.webp", scouterCheck = Verification.VERIFIED),
        mint: String = bonk.mint,
        timeframe: String = "4h",
    ) = IntelState(mint = mint, hud = hud, selected = selected, timeframe = timeframe)

    @Test
    fun `share caption matches the side and only links to a real swap`() {
        assertEquals("Sold \$JUP with Scouter\nhttps://solscan.io/tx/${sell.signature}", receiptShareText(sell))
        assertEquals("Sold \$JUP with Scouter", receiptShareText(sell.copy(signature = null)))
        assertEquals(
            if (BuildConfig.HAS_SCANNER) "Paper buy \$BONK with Scouter\nSimulated paper trade. No funds moved."
            else "Practice buy \$BONK with Scouter\nPractice complete · no funds moved",
            receiptShareText(paperBuy.copy(signature = sell.signature)),
        )
    }

    // --- Snapshot mapping ---

    @Test
    fun `snapshot takes the loaded logo, verdict and the last closes in order`() {
        val snap = receiptSnapshot(intel(), paperBuy)
        assertEquals("r1", snap.receiptId)
        assertEquals("Bonk", snap.name)
        assertEquals("https://cg/bonk.png", snap.logoUrl)
        assertEquals(BadgeKind.VERIFIED, snap.badge)
        assertNull(snap.warning)
        assertEquals(RECEIPT_CHART_POINTS, snap.closes.size)
        assertEquals(60.0, snap.closes.last(), 0.0) // closes are 1..60: the newest is last
        assertEquals(13.0, snap.closes.first(), 0.0)
    }

    @Test
    fun `snapshot uses the candles' own timeframe, not a pending switch`() {
        assertEquals("1h", receiptSnapshot(intel(timeframe = "15m"), paperBuy).timeframe)
    }

    @Test
    fun `snapshot is empty when the sheet shows another token`() {
        val snap = receiptSnapshot(intel(mint = jup.mint), paperBuy)
        assertEquals(ReceiptSnapshot("r1"), snap)
    }

    @Test
    fun `snapshot falls back to the candidate and drops bad closes and non-http logos`() {
        val hud = TokenHud(mint = bonk.mint, image = "data:image/png;base64,xx", candles = listOf(listOf(1.0, 1.0, 1.0, 1.0, Double.NaN), listOf(2.0, 1.0, 1.0, 1.0, 0.0), listOf(3.0, 1.0)))
        val snap = receiptSnapshot(intel(hud = hud), paperBuy)
        assertEquals("Bonk", snap.name)
        assertNull(snap.logoUrl)
        assertTrue(snap.closes.isEmpty())
        assertNull(snap.timeframe) // no closes, no timeframe label
    }

    @Test
    fun `snapshot keeps a copycat's red badge and its reason`() {
        val fake = Asset("CDEHLCi6FAKEFAKEFAKEFAKEFAKEFAKEFAKEFAKEpump", "TSLAx", 6)
        val hud = TokenHud(mint = fake.mint, symbol = "TSLAx", scouterCheck = ScouterCheck(Verdict.DANGER, listOf("Top pool liquidity is only \$16")))
        val selected = Candidate(fake.mint, "TSLAx", "Tesla xStock", scouterCheck = Verification.COPYCAT)
        val receipt = paperBuy.copy(token = fake, output = fake)
        val snap = receiptSnapshot(intel(hud = hud, selected = selected, mint = fake.mint), receipt)
        assertEquals(BadgeKind.COPYCAT_DANGER, snap.badge)
        assertEquals("Not the verified \$TSLAx · Top pool liquidity is only \$16", snap.warning)
    }

    @Test
    fun `an xStock shows its xSTOCK tag as the badge`() {
        val hud = TokenHud(mint = bonk.mint, name = "Tesla xStock", isVerified = true, scouterCheck = ScouterCheck(Verdict.SAFE))
        assertEquals(BadgeKind.XSTOCK, receiptSnapshot(intel(hud = hud, selected = null), paperBuy).badge)
    }

    @Test
    fun `no verdict known means no badge`() {
        assertNull(receiptSnapshot(intel(hud = null, selected = null), paperBuy).badge)
    }

    // --- Layout decisions ---

    @Test
    fun `chart only with enough closes`() {
        assertNull(receiptChart(null))
        assertNull(receiptChart(ReceiptSnapshot("r", closes = List(RECEIPT_CHART_MIN_POINTS - 1) { 1.0 })))
        assertEquals(RECEIPT_CHART_MIN_POINTS, receiptChart(ReceiptSnapshot("r", closes = List(RECEIPT_CHART_MIN_POINTS) { 1.0 }))?.size)
    }

    @Test
    fun `alarms are copycat, danger and caution`() {
        assertTrue(BadgeKind.COPYCAT_DANGER.isAlarm())
        assertTrue(BadgeKind.COPYCAT.isAlarm())
        assertTrue(BadgeKind.DANGER.isAlarm())
        assertTrue(BadgeKind.CAUTION.isAlarm())
        assertFalse(BadgeKind.VERIFIED.isAlarm())
        assertFalse(BadgeKind.XSTOCK.isAlarm())
        assertFalse(BadgeKind.UNVERIFIED.isAlarm())
    }

    // --- Copy ---

    @Test
    fun `paper buy says so in the verb and the banner and has no transaction`() {
        val copy = receiptCopy(paperBuy)
        assertEquals(if (BuildConfig.HAS_SCANNER) "Paper buy" else "Practice buy", copy.verb)
        assertEquals(if (BuildConfig.HAS_SCANNER) "PAPER FILL · SIMULATED" else "PRACTICE · SIMULATED", copy.status)
        assertEquals("\$BONK", copy.symbol)
        assertEquals("538,560.94", copy.amount)
        assertEquals("BONK", copy.unit)
        assertEquals("0.007142 SOL · \$1.00", copy.counter)
        assertEquals(HudPriceParts("$0.0", 5, "1857"), copy.price)
        assertNull(copy.tx)
        assertTrue(copy.time.endsWith(" UTC"))
    }

    @Test
    fun `a sell's hero is the token sold, for what it returned`() {
        val copy = receiptCopy(sell)
        assertEquals("Sold", copy.verb)
        assertEquals("SWAPPED ON SOLANA", copy.status)
        assertEquals("2.557", copy.amount)
        assertEquals("JUP", copy.unit)
        assertEquals("0.0213 SOL · \$1.27", copy.counter)
        assertEquals("Fixt…FAKE", copy.tx)
    }

    @Test
    fun `direction words and marker labels tell buy from sell, and paper from on chain`() {
        val onchainBuy = paperBuy.copy(paper = false, signature = "sig")
        val paperSell = sell.copy(paper = true, signature = null)
        assertEquals(listOf(true, "BOUGHT", "Bought here"), receiptCopy(onchainBuy).let { listOf(it.buy, it.direction, it.markerLabel) })
        assertEquals(listOf(false, "SOLD", "Sold here"), receiptCopy(sell).let { listOf(it.buy, it.direction, it.markerLabel) })
        assertEquals(if (BuildConfig.HAS_SCANNER) listOf(true, "PAPER BUY", "Paper buy here") else listOf(true, "PRACTICE BUY", "Practice buy here"), receiptCopy(paperBuy).let { listOf(it.buy, it.direction, it.markerLabel) })
        assertEquals(if (BuildConfig.HAS_SCANNER) listOf(false, "PAPER SELL", "Paper sell here") else listOf(false, "PRACTICE SELL", "Practice sell here"), receiptCopy(paperSell).let { listOf(it.buy, it.direction, it.markerLabel) })
    }

    @Test
    fun `the copy never carries a percentage`() {
        listOf(receiptCopy(paperBuy), receiptCopy(sell)).forEach { copy ->
            listOf(copy.verb, copy.amount, copy.counter, copy.status, copy.time).forEach { assertFalse(it, '%' in it) }
        }
    }

    @Test
    fun `hero amounts round down and shorten with size`() {
        assertEquals("135,164,243", heroAmount(BigDecimal("135164243.57123")))
        assertEquals("538,560.94", heroAmount(BigDecimal("538560.94999")))
        assertEquals("1,000", heroAmount(BigDecimal("1000.001")))
        assertEquals("2.557", heroAmount(BigDecimal("2.557")))
        assertEquals("0.000123456", heroAmount(BigDecimal("0.0001234569")))
        assertEquals("0", heroAmount(BigDecimal.ZERO))
    }

    // --- Text fitting ---

    @Test
    fun `fit keeps a run that fits and scales one that doesn't, down to the floor`() {
        assertEquals(80f, fitTextSize(80f, 500f, 600f, 40f), 0f)
        assertEquals(60f, fitTextSize(80f, 800f, 600f, 40f), 0.001f) // linear: 600 / 800 of 80
        assertEquals(40f, fitTextSize(80f, 4_000f, 600f, 40f), 0f)
        assertEquals(80f, fitTextSize(80f, 0f, 600f, 40f), 0f)
    }

    @Test
    fun `ellipsize cuts to the widest prefix that fits with the ellipsis`() {
        val measure = { s: String -> s.length * 10f }
        assertEquals("PEPEMOON", ellipsize("PEPEMOON", 80f, measure))
        assertEquals("PEPEMO…", ellipsize("PEPEMOONCATS", 70f, measure))
        assertEquals("…", ellipsize("PEPEMOONCATS", 5f, measure))
    }

    @Test
    fun `a subscript price measures its zero count at the subscript size`() {
        val measure = { s: String, size: Float -> s.length * size / 2 }
        val plain = HudPriceParts("$0.4957")
        assertEquals(7 * 20f, priceWidth(plain, measure, 40f), 0.001f)
        val tiny = HudPriceParts("$0.0", 7, "1774")
        // "$0.0" and "1774" at 40 (20 px per char) and "7" at 40 × 0.58.
        assertEquals(4 * 20f + 40f * SUBSCRIPT_SCALE / 2 + 4 * 20f, priceWidth(tiny, measure, 40f), 0.001f)
    }
}
