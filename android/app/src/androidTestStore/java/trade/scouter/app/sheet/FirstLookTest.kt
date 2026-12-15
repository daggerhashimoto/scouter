package trade.scouter.app.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.alerts.LocalWatches
import trade.scouter.app.alerts.WatchControls
import trade.scouter.app.data.*
import trade.scouter.app.scanner.Detected
import trade.scouter.app.ui.theme.ScouterTheme

class FirstLookTest {
    @get:Rule val compose = createComposeRule()
    private val mint = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    private var saved = ""
    private var expanded = false

    private fun render(practice: Boolean = false, partial: Boolean = false) {
        val candidate = Candidate(mint, "BONK", "Bonk", isCanonical = partial, isVerified = !partial,
            scouterCheck = Verification.VERIFIED)
        val hud = TokenHud(mint, "BONK", "Bonk", priceUsd = 0.000025, decimals = 5, topPool = TopPool("pool"),
            isCanonical = partial, isVerified = true.takeUnless { partial }, stale = partial)
        val intel = IntelState(
            selected = candidate, mint = mint, hud = hud, verificationFailed = partial,
            resolve = ResolveResponse(ResolveQuery("ticker", "BONK"), listOf(candidate), candidate, clonesFiltered = 2, partial = partial),
        )
        val source = if (practice) SheetRequest.SOURCE_SANDBOX else SheetRequest.SOURCE_SEARCH
        compose.setContent {
            ScouterTheme {
                val controls = WatchControls(emptyList(), false, { saved = it.mint }, {})
                CompositionLocalProvider(LocalWatches provides controls,
                    LocalDensity provides Density(LocalDensity.current.density, 1.35f)) {
                    Box(Modifier.width(292.dp)) {
                        HudContent(SheetRequest(Detected.Cashtag("BONK"), source), intel,
                            TokenListState(), HudActions(onExpand = { expanded = true }))
                    }
                }
            }
        }
    }

    @Test fun watchAndInspectBeforeOpeningAQuote() {
        render()
        compose.onNodeWithText("2 possible copycats filtered").assertIsDisplayed()
        compose.onNodeWithText("Copy mint").assertIsDisplayed()
        compose.onNodeWithText("Mint DezX…B263").performClick()
        compose.onNodeWithText(mint).assertIsDisplayed()
        compose.onNodeWithText("See checks").performScrollTo().performClick()
        compose.onNodeWithText("Verified by Jupiter").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Risk check unavailable", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Watch ±10%").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(mint, saved) }
        compose.onNodeWithText("View chart & quote").performScrollTo().performClick()
        compose.waitUntil(3_000) { expanded }
    }

    @Test fun partialDataAndPracticeNeverOfferANewWatch() {
        render(practice = true, partial = true)
        compose.onNodeWithText("2 possible copycats filtered").assertDoesNotExist()
        compose.onNodeWithText("Retry verification").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Watch ±10%").assertDoesNotExist()
        compose.onNodeWithText("See checks").performScrollTo().performClick()
        compose.onNodeWithText("Scouter reference mint").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Jupiter unavailable", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Practice swap").performScrollTo().assertIsDisplayed()
    }
}
