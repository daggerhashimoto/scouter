package trade.scouter.app.sheet

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import trade.scouter.app.data.FairPrice
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.ui.theme.ScouterTheme
import java.math.BigDecimal

class QuoteProtectionUiTest {
    @get:Rule val compose = createComposeRule()
    private val token = Asset("copycat", "SKR", 6)
    private val ticket = SwapTicket(
        Side.BUY, token, QuoteAsset.SOL.asset, token, BigDecimal("5"), null,
        SwapOrder(inAmount = "90233954", outAmount = "2272776129488", priceImpact = -100.0),
    )
    private val intel = IntelState(
        mint = token.mint, selected = Candidate(token.mint, "SKR", "Seeker Coin", scouterCheck = Verification.COPYCAT),
        hud = TokenHud(token.mint, "SKR", decimals = 6),
    )

    @Test fun unpricedCopycatShowsPauseInsteadOfWalletAndRefreshDropsOldEstimate() {
        var refreshed = 0
        var state by mutableStateOf(SwapUiState(ticket = ticket, usd = ticket.usd))
        compose.setContent {
            ScouterTheme {
                TradeSheetContent(
                    SheetRequest(Detected.Mint(token.mint), SheetRequest.SOURCE_SEARCH),
                    intel, TokenListState(), state, null, IntelActions(),
                    SwapActions(onRequote = { refreshed++; state = state.copy(quoting = true, ticket = null) }), Modifier,
                )
            }
        }
        compose.onNodeWithText("Quote paused").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Connect Seed Vault").assertDoesNotExist()
        compose.onNodeWithText("Connect wallet").assertDoesNotExist()
        compose.onNodeWithText("Refresh quote").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, refreshed) }
        compose.onNodeWithText("−100.00%").assertDoesNotExist()
    }

    @Test fun tinyDifferencesUseNeutralLanguageAndKeepTheProvider() {
        val fair = FairPrice(quoteValueInUsd = 5.0, quoteValueOutUsd = 5.004, spreadBps = -8.0)
        val quote = ticket.copy(order = ticket.order.copy(priceImpact = -.001, fairPrice = fair, router = "Iris"))
        compose.setContent { ScouterTheme { QuoteSummary(quote) } }
        compose.onNodeWithText("Jupiter quote · Iris").assertIsDisplayed()
        compose.onNodeWithContentDescription("Under $0.01 apart", substring = true).assertIsDisplayed()
        compose.onNodeWithText("0.00%").assertIsDisplayed()
        compose.onNodeWithText("Quote paused").assertDoesNotExist()
    }

    @Test fun aBlockedPreparedOrderOnlyAllowsCancellation() {
        compose.setContent {
            ScouterTheme { ConfirmSwapDialog(ticket, intel, onConfirm = { error("Signing must be unavailable") }, onCancel = {}) }
        }
        compose.onNodeWithText("Quote paused").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sign with wallet").assertDoesNotExist()
        compose.onNodeWithText("Sign with Seed Vault").assertDoesNotExist()
        compose.onNodeWithText("Cancel").performScrollTo().assertIsDisplayed()
    }
}
