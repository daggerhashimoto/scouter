package trade.scouter.app.lab

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.FairPrice
import trade.scouter.app.data.Holders
import trade.scouter.app.data.PriceChange
import trade.scouter.app.data.ScouterCheck
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.TopHolder
import trade.scouter.app.data.TopPool
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.Verification
import trade.scouter.app.data.WalletToken
import trade.scouter.app.scanner.Detected
import trade.scouter.app.sheet.IntelActions
import trade.scouter.app.sheet.IntelState
import trade.scouter.app.sheet.ReceiptExit
import trade.scouter.app.sheet.ReceiptImage
import trade.scouter.app.sheet.ReceiptStyle
import trade.scouter.app.sheet.SheetHost
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.SwapActions
import trade.scouter.app.sheet.SwapUiState
import trade.scouter.app.sheet.TokenListState
import trade.scouter.app.sheet.TradeSheetContent
import trade.scouter.app.sheet.WalletBag
import trade.scouter.app.sheet.hudTone
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.swap.USDC_MINT
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.TextMuted
import java.math.BigDecimal
import kotlin.math.sin

/**
 * Debug-only trade-sheet states the phone can't reach safely: receipts (paper and on-chain, with
 * an obviously fake signature), the hold CTA, the insufficient-balance line and the holders bar.
 * The real [TradeSheetContent] in the real [SheetHost], fed fabricated state; every action only
 * logs, so nothing here can reach a wallet.
 */
object SheetFixtures {
    val SCREENS = setOf(
        "receipt-paper", "receipt-onchain", "confirm-swap", "confirm-risk", "hold", "insufficient", "holders",
        "receipt-image-paper", "receipt-image-onchain", "receipt-image-batch",
    )

    private const val WALLET = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"
    private const val BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    private const val FAKE_TSLAX = "CDEHLCi6FAKEFAKEFAKEFAKEFAKEFAKEFAKEFAKEpump"

    /** Obviously not a real transaction. */
    const val FAKE_SIGNATURE = "FixtureSig1111111111111111111111111111111111111111111111111111111FAKE"

    private val bonk = Asset(BONK, "BONK", 5)

    private fun candles(seed: Double, base: Double): List<List<Double>> = (0 until 60).map { i ->
        val t = 1_765_400_000.0 + i * 3_600
        val open = base * (1 + 0.04 * sin(i / 5.0 + seed) + 0.01 * sin(i * 1.7))
        val close = base * (1 + 0.04 * sin((i + 1) / 5.0 + seed) + 0.01 * sin((i + 1) * 1.7))
        listOf(t, open, maxOf(open, close) * 1.006, minOf(open, close) * 0.994, close, 1_000.0 + 800 * (1 + sin(i * 0.9)))
    }

    private val bonkHolders = listOf(10.6207, 9.4858, 6.0996, 3.0554, 2.9535, 2.2244, 2.0249, 1.7768, 1.4755, 1.2432).mapIndexed { i, p ->
        TopHolder(rank = i + 1, address = "Holder${i}Fixture", label = if (i == 0) "Exchange hot wallet" else null, percentage = p)
    }

    private val bonkHud = TokenHud(
        mint = BONK, symbol = "BONK", name = "Bonk", decimals = 5, priceUsd = 0.00001872,
        change = PriceChange(h24 = -1.32), volume24hUsd = 1.2e7, liquidityUsd = 182_700.0, fdvUsd = 1.6e9, marketCapUsd = 1.5e9,
        mintAuthority = false, freezeAuthority = false, holders = Holders(1_015_419, 40.96),
        topPool = TopPool("Pool111Fixture", "Orca", "BONK / SOL", "2024-03-01T00:00:00Z"),
        timeframe = "1h", candles = candles(0.0, 0.00001872), topHolders = bonkHolders, isVerified = true,
        scouterCheck = ScouterCheck(Verdict.SAFE, listOf("Verified by Jupiter", "Mint authority revoked")),
    )

    private val fakeHud = TokenHud(
        mint = FAKE_TSLAX, symbol = "TSLAx", name = "Tesla xStock", decimals = 6, priceUsd = 0.0000001774,
        change = PriceChange(h24 = 0.0), liquidityUsd = 16.0, mintAuthority = true, freezeAuthority = false,
        holders = Holders(212, 59.3), topPool = TopPool("Pool222Fixture", "Pump", "TSLAx / SOL", "2026-12-09T00:00:00Z"),
        timeframe = "1h", candles = candles(2.0, 0.0000001774), isVerified = false,
        topHolders = listOf(31.2, 9.1, 5.4, 4.0, 3.3, 2.1, 1.6, 1.2, 0.8, 0.6).map { TopHolder(address = "x", percentage = it) },
        scouterCheck = ScouterCheck(Verdict.DANGER, listOf("Top pool liquidity is only \$16", "Top 10 holders own 59.3%", "GT score 25")),
    )

    private val fakeCandidate = Candidate(FAKE_TSLAX, "TSLAx", "Tesla xStock", decimals = 6, scouterCheck = Verification.COPYCAT, liquidityUsd = 16.0)

    private fun ticket(token: Asset, input: Asset, inAmount: String, outAmount: String, price: Double?) = SwapTicket(
        side = Side.BUY, token = token, input = input, output = token, usd = BigDecimal.ONE, tokenPriceUsd = price,
        order = SwapOrder(inAmount = inAmount, outAmount = outAmount, otherAmountThreshold = outAmount, priceImpact = -0.12, router = "metis", inUsdValue = 1.0, fairPrice = FairPrice(spreadBps = -82.0)),
    )

    private fun receipt(paper: Boolean) = SwapReceipt(
        id = if (paper) "fixture-paper" else "fixture-onchain",
        paper = paper, side = Side.BUY, token = bonk, input = QuoteAsset.SOL.asset, output = bonk,
        inAmount = "7142857", outAmount = "53856094000", fillPriceUsd = 0.000001857, usdValue = 1.0, router = "metis",
        timeMillis = 1_765_421_295_000, signature = if (paper) null else FAKE_SIGNATURE,
    )

    /** The user's real situation: SOL under the 0.01 reserve and 21 cents of USDC. */
    private fun thinBag(mint: String) = WalletBag(
        WALLET, mint,
        listOf(WalletToken(SOL_MINT, "SOL", amount = 0.0069), WalletToken(USDC_MINT, "USDC", amount = 0.21)).associateBy { it.mint },
    )

    @Composable
    fun Screen(screen: String, onClose: () -> Unit, style: ReceiptStyle = ReceiptStyle.HERO) {
        if (screen == "receipt-image-batch") {
            ReceiptBatchScreen()
            return
        }
        if (screen.startsWith("receipt-image")) {
            val case = ReceiptFixtures.CASES.first { it.name == if (screen.endsWith("paper")) "paper" else "onchain" }
            ReceiptImageScreen(case, style)
            return
        }
        val log: (String) -> Unit = { LabLog.log("Fixture $screen: $it") }
        val prices = mapOf(SOL_MINT to 140.0, USDC_MINT to 1.0)
        val bonkIntel = IntelState(mint = BONK, hud = bonkHud, selected = Candidate(BONK, "BONK", "Bonk", decimals = 5, scouterCheck = Verification.VERIFIED))
        val (intel, swap, wallet, bag) = when (screen) {
            "receipt-paper" -> Quad(bonkIntel, SwapUiState(usd = BigDecimal.ONE, receipt = receipt(true), quotePrices = prices), null, null)
            "receipt-onchain" -> Quad(bonkIntel, SwapUiState(usd = BigDecimal.ONE, receipt = receipt(false), quotePrices = prices), WALLET, null)
            "confirm-swap" -> {
                val quote = ticket(bonk, QuoteAsset.SOL.asset, "7142857", "5341880342", bonkHud.priceUsd)
                val prepared = quote.copy(order = quote.order.copy(otherAmountThreshold = "5315170941"))
                Quad(bonkIntel, SwapUiState(usd = quote.usd, quotePrices = prices, ticket = quote, confirming = prepared), WALLET, null)
            }
            "hold", "confirm-risk" -> {
                val token = Asset(FAKE_TSLAX, "TSLAx", 6)
                val quote = ticket(token, QuoteAsset.SOL.asset, "7142857", "5637000000", 0.0000001774)
                Quad(
                    IntelState(mint = FAKE_TSLAX, hud = fakeHud, selected = fakeCandidate),
                    SwapUiState(usd = quote.usd, quotePrices = prices, ticket = quote, confirming = quote.takeIf { screen == "confirm-risk" }),
                    WALLET,
                    WalletBag(WALLET, FAKE_TSLAX, mapOf(SOL_MINT to WalletToken(SOL_MINT, "SOL", amount = 0.5))),
                )
            }
            "insufficient" -> Quad(
                bonkIntel,
                SwapUiState(quoteAsset = QuoteAsset.SOL, usd = BigDecimal.ONE, quotePrices = prices, ticket = ticket(bonk, QuoteAsset.SOL.asset, "7142857", "53856094000", 0.00001872)),
                WALLET,
                thinBag(BONK),
            )
            else -> Quad(bonkIntel, SwapUiState(usd = BigDecimal.ONE, quotePrices = prices, ticket = ticket(bonk, QuoteAsset.SOL.asset, "7142857", "53856094000", 0.00001872)), null, null) // holders
        }
        val request = SheetRequest(Detected.Mint(intel.mint!!), SheetRequest.SOURCE_SANDBOX)
        val swapActions = SwapActions(
            onSeedVault = { log("Seed Vault CTA completed (fixture: nothing signed)") },
            onConfirm = {
                log("Confirmed (fixture: nothing signed)")
                onClose()
            },
            onCancelConfirm = {
                log("Cancelled")
                onClose()
            },
            onPaperFill = { log("Paper fill") },
            onShare = { log("Share ${if (it.paper) "paper" else "on-chain"} receipt") },
            onExit = { log("Exit") },
            onSolscan = { log("Solscan ${it.take(10)}…") },
            onQuoteAsset = { log("Pay with ${it.asset.symbol}") },
            onMax = { log("MAX") },
            onDismissReceipt = { log("New trade") },
        )
        SheetHost(
            expanded = true,
            anchorY = null,
            tone = hudTone(request, intel),
            onDismissed = onClose,
            hud = {},
            sheet = { drag ->
                TradeSheetContent(
                    request, intel, TokenListState(), swap, wallet, IntelActions(), swapActions, drag, bag,
                    exit = if (screen == "receipt-onchain") ReceiptExit.BACK_TO_CHAT else ReceiptExit.DONE,
                    initialDetails = screen == "holders",
                )
            },
        )
    }

    private data class Quad(val intel: IntelState, val swap: SwapUiState, val wallet: String?, val bag: WalletBag?)

    /** The share image as it would be sent (logo through Coil), plus a FileProvider round trip (logged) to prove the path is shareable. */
    @Composable
    private fun ReceiptImageScreen(case: ReceiptFixtures.Case, style: ReceiptStyle) {
        val context = LocalContext.current
        var bitmap by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(case.name, style) {
            bitmap = withContext(Dispatchers.IO) {
                val logo = ReceiptImage.loadLogo(context, case.snapshot?.logoUrl)
                writeAndLog(context, case, logo, style)
                ReceiptImage.render(context, case.receipt, case.snapshot, logo, style)
            }
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), contentAlignment = Alignment.Center) {
            val b = bitmap
            if (b == null) {
                Text("Rendering…", style = HudType.Body, color = TextMuted)
            } else {
                Image(b.asImageBitmap(), "Receipt image", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            }
        }
    }

    /** Renders every [ReceiptFixtures] case in A and B to files, then says so. */
    @Composable
    private fun ReceiptBatchScreen() {
        val context = LocalContext.current
        var status by remember { mutableStateOf("Rendering share-image fixtures…") }
        LaunchedEffect(Unit) {
            status = try {
                val files = withContext(Dispatchers.IO) { ReceiptFixtures.renderAll(context) }
                LabLog.log("Receipt fixtures done: ${files.size} files in cache/${ReceiptFixtures.DIR}")
                "Done: ${files.size} files in cache/${ReceiptFixtures.DIR}"
            } catch (e: Exception) {
                LabLog.error("Receipt fixtures", e)
                "Failed: ${e.message}"
            }
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(status, style = HudType.Body, color = TextMuted)
        }
    }

    private fun writeAndLog(context: Context, case: ReceiptFixtures.Case, logo: Bitmap?, style: ReceiptStyle) {
        try {
            val file = ReceiptImage.write(context, case.receipt, case.snapshot, logo, style)
            val uri = ReceiptImage.uri(context, file)
            LabLog.log("Fixture receipt image: ${file.length()} bytes, uri=$uri, files in receipts/: ${file.parentFile?.list()?.size}")
        } catch (e: Exception) {
            LabLog.error("Fixture receipt image", e)
        }
    }
}
