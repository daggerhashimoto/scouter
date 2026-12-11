package trade.scouter.app.lab

import android.content.Context
import trade.scouter.app.sheet.ReceiptImage
import trade.scouter.app.sheet.ReceiptSnapshot
import trade.scouter.app.sheet.ReceiptStyle
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.ui.components.BadgeKind
import java.io.File
import kotlin.math.sin

/**
 * Debug-only share-image fixtures: every case the image has to survive, rendered in both
 * compositions to `cache/receipt-fixtures/<A|B>-<case>.jpg` (not `receipts/`, which [ReceiptImage.write]
 * prunes). Logos load through the real Coil path. Pull with
 * `adb exec-out run-as trade.scouter.app cat cache/receipt-fixtures/A-paper.jpg > A-paper.jpg`.
 */
object ReceiptFixtures {
    const val DIR = "receipt-fixtures"

    /** Obviously not a real transaction. */
    private const val FAKE_SIGNATURE = SheetFixtures.FAKE_SIGNATURE

    private const val BONK_LOGO = "https://coin-images.coingecko.com/coins/images/28600/large/bonk.jpg"
    private const val JUP_LOGO = "https://coin-images.coingecko.com/coins/images/34188/large/jup.png"

    private val bonk = Asset("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", "BONK", 5)
    private val jup = Asset("JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", "JUP", 6)
    private val fakeTslax = Asset("CDEHLCi6FAKEFAKEFAKEFAKEFAKEFAKEFAKEFAKEpump", "TSLAx", 6)
    private val longTicker = Asset("Long111FixtureFixtureFixtureFixtureFixture1", "PEPEMOONCATS", 6)
    private val pnut = Asset("Pnut111FixtureFixtureFixtureFixtureFixture1", "PNUT", 6)
    private val sol = QuoteAsset.SOL.asset
    private const val TIME = 1_765_421_295_000L

    /** A plausible hourly series: a drift with two waves and some noise, ending at [end]. */
    fun closes(seed: Double, end: Double, count: Int = 48, drift: Double = 0.06): List<Double> = (0 until count).map { i ->
        val t = i.toDouble()
        val wave = 0.035 * sin(t / 5.5 + seed) + 0.012 * sin(t * 1.9 + seed * 3) + 0.006 * sin(t * 4.3)
        end * (1 + drift * (t / (count - 1) - 1) + wave - 0.035 * sin((count - 1) / 5.5 + seed))
    }

    data class Case(val name: String, val receipt: SwapReceipt, val snapshot: ReceiptSnapshot?)

    private fun receipt(id: String, paper: Boolean, side: Side, token: Asset, inAmount: String, outAmount: String, price: Double, usd: Double) = SwapReceipt(
        id = id, paper = paper, side = side, token = token,
        input = if (side == Side.BUY) sol else token,
        output = if (side == Side.BUY) token else sol,
        inAmount = inAmount, outAmount = outAmount, fillPriceUsd = price, usdValue = usd, router = "metis",
        timeMillis = TIME, signature = if (paper) null else FAKE_SIGNATURE,
    )

    val CASES: List<Case> = buildList {
        val bonkCloses = closes(0.4, 0.000001857)
        val paper = receipt("fx-paper", true, Side.BUY, bonk, "7142857", "53856094000", 0.000001857, 1.0)
        add(Case("paper", paper, ReceiptSnapshot(paper.id, "Bonk", BONK_LOGO, BadgeKind.VERIFIED, null, bonkCloses, "1h")))
        val onchain = paper.copy(id = "fx-onchain", paper = false, signature = FAKE_SIGNATURE)
        add(Case("onchain", onchain, ReceiptSnapshot(onchain.id, "Bonk", BONK_LOGO, BadgeKind.VERIFIED, null, bonkCloses, "1h")))
        val copycat = receipt("fx-copycat", false, Side.BUY, fakeTslax, "7142857", "5636978000000", 0.0000001774, 1.0)
        add(
            Case(
                "copycat", copycat,
                ReceiptSnapshot(copycat.id, "Tesla xStock", null, BadgeKind.COPYCAT_DANGER, "Not the verified \$TSLAx · Top pool liquidity is only \$16", closes(2.0, 0.0000001774, drift = -0.2), "1h"),
            ),
        )
        val sell = receipt("fx-sell", false, Side.SELL, jup, "2557000", "21304115", 0.4957, 1.27)
        add(Case("sell", sell, ReceiptSnapshot(sell.id, "Jupiter", JUP_LOGO, BadgeKind.VERIFIED, null, closes(1.1, 0.4957, drift = -0.03), "15m")))
        val paperSell = sell.copy(id = "fx-paper-sell", paper = true, signature = null)
        add(Case("paper-sell", paperSell, ReceiptSnapshot(paperSell.id, "Jupiter", JUP_LOGO, BadgeKind.VERIFIED, null, closes(1.1, 0.4957, drift = -0.03), "15m")))
        val ticker = receipt("fx-ticker", true, Side.BUY, longTicker, "35714285", "419111483000", 0.00001193, 5.0)
        add(Case("edge-ticker", ticker, ReceiptSnapshot(ticker.id, "Pepe Moon Cats Inu Coin Official", null, BadgeKind.UNVERIFIED, null, closes(3.3, 0.00001193, drift = 0.25), "15m")))
        val big = receipt("fx-amount", true, Side.BUY, bonk, "1792857142", "13516424357123", 0.000001857, 251.0)
        add(Case("edge-amount", big, ReceiptSnapshot(big.id, "Bonk", BONK_LOGO, BadgeKind.VERIFIED, null, bonkCloses, "1h")))
        val sub = receipt("fx-subscript", false, Side.BUY, pnut, "7142857", "5636978000000", 0.0000001774, 1.0)
        add(Case("edge-subscript", sub, ReceiptSnapshot(sub.id, "Peanut the Squirrel", null, BadgeKind.CAUTION, "Top 10 holders own 59.3%", closes(0.9, 0.0000001774), "4h")))
        val noLogo = onchain.copy(id = "fx-nologo")
        add(Case("edge-nologo", noLogo, ReceiptSnapshot(noLogo.id, "Bonk", null, BadgeKind.VERIFIED, null, bonkCloses, "1h")))
        val noCandles = paper.copy(id = "fx-nocandles")
        add(Case("edge-nocandles", noCandles, ReceiptSnapshot(noCandles.id, "Bonk", BONK_LOGO, BadgeKind.VERIFIED, null, emptyList(), null)))
        val fewCandles = copycat.copy(id = "fx-copycat-flat")
        add(
            Case(
                "edge-copycat-nocandles", fewCandles,
                ReceiptSnapshot(fewCandles.id, "Tesla xStock", null, BadgeKind.COPYCAT_DANGER, "Not the verified \$TSLAx · Top pool liquidity is only \$16", closes(2.0, 0.0000001774, count = 5), "1h"),
            ),
        )
        val bare = onchain.copy(id = "fx-bare")
        add(Case("edge-nosnapshot", bare, null))
    }

    /** Renders every case in both compositions. Off the main thread. Returns the files written. */
    suspend fun renderAll(context: Context): List<File> {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val logos = CASES.mapNotNull { it.snapshot?.logoUrl }.distinct().associateWith { url ->
            val started = System.currentTimeMillis()
            ReceiptImage.loadLogo(context, url).also {
                LabLog.log("Fixture logo ${url.substringAfterLast('/')}: ${if (it == null) "FAILED (monogram)" else "${it.width}x${it.height} ${it.config}"} in ${System.currentTimeMillis() - started} ms")
            }
        }
        return CASES.flatMap { case ->
            ReceiptStyle.entries.map { style ->
                val prefix = if (style == ReceiptStyle.HERO) "A" else "B"
                val file = File(dir, "$prefix-${case.name}.jpg")
                val started = System.currentTimeMillis()
                ReceiptImage.renderTo(context, file, case.receipt, case.snapshot, case.snapshot?.logoUrl?.let(logos::get), style, lossless = true)
                LabLog.log("Fixture ${file.name}: ${file.length() / 1024} KB in ${System.currentTimeMillis() - started} ms")
                file
            }
        }
    }
}
