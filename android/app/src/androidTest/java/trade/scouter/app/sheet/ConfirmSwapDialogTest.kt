package trade.scouter.app.sheet

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.pressBack
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.data.Candidate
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

    private val token = Asset("fixture", "BONK", 5)
    private val ticket = SwapTicket(
        side = Side.SELL, token = token, input = token, output = QuoteAsset.SOL.asset,
        usd = BigDecimal.ONE, tokenPriceUsd = null,
        order = SwapOrder(inAmount = "5341880342", outAmount = "7142857", otherAmountThreshold = "7107142", router = "metis"),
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
    fun backOnlyCancels() {
        show(WalletKind.SEED_VAULT)
        compose.onNodeWithText("Confirm swap").assertIsDisplayed()
        pressBack()
        compose.runOnIdle { assertEquals(listOf("cancel"), actions) }
    }
}
