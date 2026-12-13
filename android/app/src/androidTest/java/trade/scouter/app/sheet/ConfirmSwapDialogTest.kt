package trade.scouter.app.sheet

import android.view.KeyEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.FairPrice
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.data.Verification
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.wallet.LocalWalletKind
import trade.scouter.app.wallet.WalletKind
import java.math.BigDecimal

class ConfirmSwapDialogTest {
    @get:Rule val compose = createComposeRule()

    private val token = Asset("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", "BONK", 5)
    private val ticket = SwapTicket(
        side = Side.SELL, token = token, input = token, output = QuoteAsset.SOL.asset,
        usd = BigDecimal.ONE, tokenPriceUsd = null,
        order = SwapOrder(inAmount = "5341880342", outAmount = "7142857", otherAmountThreshold = "7107142", router = "metis",
            fairPrice = FairPrice(spreadBps = 420.0, warning = true)),
        preparedFor = "testWalletAddressOnly",
    )
    private val actions = mutableListOf<String>()

    private fun show(wallet: WalletKind, intel: IntelState = IntelState()) {
        compose.setContent {
            CompositionLocalProvider(LocalWalletKind provides wallet) {
                ConfirmSwapDialog(ticket, intel, onConfirm = { actions.add("sign") }, onCancel = { actions.add("cancel") })
            }
        }
    }

    @Test
    fun sellShowsPreparedAmountsAndOnlyTheWalletActionConfirms() {
        show(WalletKind.SEED_VAULT)
        for (text in listOf("MAINNET", "53,418.80342 BONK", "0.007142857 SOL", "0.007107142 SOL", "metis")) {
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("real funds", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sign with Seed Vault").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("sign"), actions) }
    }

    @Test
    fun copycatWarningSurvivesToApprovalAndCancelDoesNotSign() {
        val copycat = Candidate(token.mint, token.symbol, "Fake Bonk", scouterCheck = Verification.COPYCAT)
        show(WalletKind.OTHER, IntelState(mint = token.mint, selected = copycat))
        compose.onNodeWithText("COPYCAT", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sign with wallet").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("cancel"), actions) }
    }

    @Test
    fun preparedMintWalletAndWarningAreVisibleBeforeAnySignature() {
        show(WalletKind.SEED_VAULT)
        compose.onNodeWithText("Mint DezX…B263").performScrollTo().performClick()
        compose.onNodeWithText(token.mint).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("test…Only").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Value received. 4.20% below CoinGecko spot. Review this quote.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("4.20% below", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Review this quote.", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("cancel"), actions) }
    }

    @Test
    fun refreshingAQuoteClearsItsAmountsAndNeverReusesAFavorableComparison() {
        val better = FairPrice(spreadBps = -24.0)
        val quote = ticket.copy(order = ticket.order.copy(fairPrice = better), preparedFor = null)
        val current = mutableStateOf<SwapTicket?>(quote)
        compose.setContent { QuoteSummary(current.value, max = true) }
        compose.onNodeWithText("You pay · MAX").assertIsDisplayed()
        compose.onNodeWithContentDescription("Value received. 0.24% above CoinGecko spot").assertIsDisplayed()
        compose.onNodeWithText("0.24% above", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { current.value = null }
        compose.onNodeWithText("Getting a Jupiter quote…").assertIsDisplayed()
        compose.onNodeWithText("53,418.80342 BONK").assertDoesNotExist()
        compose.onNodeWithText("0.24% above", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { current.value = quote.copy(order = quote.order.copy(fairPrice = better.copy(stale = true))) }
        compose.onNodeWithContentDescription("Value received. Reference price unavailable").assertIsDisplayed()
        compose.onNodeWithText("0.24% above", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun backOnlyCancels() {
        show(WalletKind.SEED_VAULT)
        compose.onNodeWithText("Confirm swap").assertIsDisplayed()
        // The dialog owns focus. Espresso can wait for the obscured activity on API 34.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.runOnIdle { assertEquals(listOf("cancel"), actions) }
    }
}
