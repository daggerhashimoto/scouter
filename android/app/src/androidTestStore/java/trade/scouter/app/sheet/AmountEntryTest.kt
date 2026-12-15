package trade.scouter.app.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.data.TokenHud
import trade.scouter.app.scanner.Detected
import trade.scouter.app.swap.parseUsd
import trade.scouter.app.ui.theme.ScouterTheme

class AmountEntryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun quoteKeyKeepsInvalidAmountInView() = exercise(useIme = true, narrow = false)
    @Test fun quoteButtonAndDetailsAtLargeType() = exercise(useIme = false, narrow = true)

    private fun exercise(useIme: Boolean, narrow: Boolean) {
        val error = "Enter an amount from $0.01 to $10,000."
        val hud = TokenHud("test", "SKR", decimals = 6)
        var swap by mutableStateOf(SwapUiState())
        val actions = SwapActions(
            onCustomText = { swap = swap.copy(customText = it, usd = null, unavailable = null) },
            onSubmitCustom = {
                val usd = parseUsd(swap.customText)
                swap = swap.copy(usd = usd, unavailable = if (usd == null) error else "Updated quote")
            },
        )
        compose.setContent {
            ScouterTheme {
                val width = if (narrow) 320.dp else 360.dp
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, if (narrow) 1.4f else 1f)) {
                    Box(Modifier.requiredSize(width, 600.dp)) {
                        TradeSheetContent(SheetRequest(Detected.Mint(hud.mint), SheetRequest.SOURCE_SEARCH),
                            IntelState(mint = hud.mint, hud = hud), TokenListState(), swap, null, IntelActions(), actions, Modifier)
                    }
                }
            }
        }
        compose.onNodeWithText("Custom").performScrollTo().performClick()
        val input = compose.onNode(hasSetTextAction())
        input.assertIsFocused()
        fun submit(value: String) {
            input.performTextReplacement(value)
            if (useIme) input.performImeAction() else compose.onNodeWithText("Quote").assertIsDisplayed().performClick()
        }
        for ((invalid, valid) in listOf("0" to "5", "10001" to "0.01")) {
            input.performScrollTo().performClick()
            submit(invalid)
            input.assertIsDisplayed().assertIsFocused()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, error))
                .assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText("Quote").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            compose.onNodeWithText(error).assertIsDisplayed()
            submit(valid)
            input.assertIsNotFocused()
            compose.onNodeWithText(error).assertDoesNotExist()
            compose.onNodeWithText("Updated quote").assertIsDisplayed()
        }
        compose.onNodeWithText("Details").performScrollTo().performClick()
        compose.onNodeWithText("Safety", ignoreCase = true).assertIsDisplayed()
    }
}
