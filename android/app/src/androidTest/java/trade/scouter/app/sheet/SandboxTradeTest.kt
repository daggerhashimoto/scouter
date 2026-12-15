package trade.scouter.app.sheet

import trade.scouter.app.BuildConfig
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.WalletToken
import trade.scouter.app.scanner.Detected
import trade.scouter.app.swap.*
import trade.scouter.app.ui.theme.ScouterTheme
import java.math.BigDecimal

class SandboxTradeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun noWallet() = exercise(null, null)
    @Test fun emptyWallet() = exercise("fixture", 0.0)
    @Test fun fundedWalletFromHistory() = exercise("fixture", 20.0, history = true)

    @Test fun failedPickerPreservesTheTokenAndRetryWithoutDecorativeText() {
        val tokens = listOf(Detected.Cashtag("SKR"), Detected.Mint("3a59bom116KYcvHZgRgNWfa67PhbeH1gr82YvUfX8gEZ"))
        val request = SheetRequest.of(tokens, SheetRequest.SOURCE_SANDBOX)
        val list = TokenListState(
            rows = tokens.map { TokenRow(it, resolving = false, failed = true) },
            pricesLoaded = true, delayed = true,
        )
        var retries = 0
        compose.setContent {
            ScouterTheme {
                HudContent(request, IntelState(), list, HudActions(onRetry = { retries++ }))
            }
        }
        compose.onNodeWithText("\$SKR").assertIsDisplayed()
        compose.onNodeWithText("CA 3a59", substring = true).assertIsDisplayed()
        compose.onNodeWithText("S").assertDoesNotExist()
        compose.onNodeWithText("\u2014").assertDoesNotExist()
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    private fun exercise(address: String?, balance: Double?, history: Boolean = false) {
        val token = Asset("SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3", "SKR", 6)
        val request = SheetRequest(Detected.Mint(token.mint), if (history) SheetRequest.SOURCE_SANDBOX_HISTORY else SheetRequest.SOURCE_SANDBOX)
        val hud = TokenHud(token.mint, symbol = token.symbol, decimals = token.decimals, priceUsd = 0.01, isVerified = true)
        val bag = address?.let {
            WalletBag(it, token.mint, mapOf(SOL_MINT to WalletToken(SOL_MINT, amount = balance)))
        }
        val ticket = SwapTicket(
            Side.BUY, token, QuoteAsset.SOL.asset, token, BigDecimal.ONE, hud.priceUsd,
            SwapOrder(inputMint = SOL_MINT, outputMint = token.mint, inAmount = "10000000", outAmount = "100000000"),
            practice = true,
        )
        var form by mutableStateOf(SwapUiState(ticket = ticket, usd = BigDecimal.ONE))
        var liveCalls = 0
        val actions = SwapActions(
            onPaperFill = {
                form = form.copy(receipt = SwapReceipt("test", true, Side.BUY, token, ticket.input, token, "10000000", "100000000", timeMillis = 0))
            },
            onSeedVault = { liveCalls++ }, onConfirm = { liveCalls++ }, onMax = { liveCalls++ },
        )
        compose.setContent {
            ScouterTheme {
                TradeSheetContent(request, IntelState(mint = token.mint, hud = hud), TokenListState(), form, address,
                    IntelActions(), actions, Modifier, bag)
            }
        }
        for (label in listOf("Not enough", "MAX", "Paper fill", "Mainnet", "Sign with", "Hold to swap")) {
            compose.onNodeWithText(label, substring = true, ignoreCase = true).assertDoesNotExist()
        }
        compose.onNodeWithText(if (BuildConfig.HAS_SCANNER) "Sandbox · Simulation only" else "Practice mode").assertIsDisplayed()
        compose.onNodeWithText("You pay").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("0.01 SOL").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("100 SKR").performScrollTo().assertIsDisplayed()
        if (BuildConfig.HAS_SCANNER) {
            compose.onNodeWithText("Simulate swap").performScrollTo().performClick()
            compose.onNodeWithText("No funds moved.").performScrollTo().assertIsDisplayed()
        } else {
            compose.onNodeWithText("Simulation · no funds move").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Practice swap").performScrollTo().performClick()
            compose.onNodeWithText("Practice complete · no funds moved").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Check my screenshot").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Done").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText(if (BuildConfig.HAS_SCANNER) "Sandbox · Simulation only" else "Practice mode").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, liveCalls) }
    }
}
