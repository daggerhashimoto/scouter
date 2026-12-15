package trade.scouter.app.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.WalletUiState
import trade.scouter.app.scanner.Detected
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.ui.theme.ScouterTheme

class StandardStartTest {
    @get:Rule val compose = createComposeRule()
    private val standard = SetupState(hasScanner = false)

    @Test fun trySampleStartsPracticeWithoutPromptingForWalletOrPhotos() {
        var samples = 0
        compose.setContent {
            ScouterTheme {
                SetupWalkthroughScreen(standard, SetupActions(), WalletUiState(), { error("Wallet prompt") },
                    onClose = {}, onFinishToSandbox = { samples++ })
            }
        }
        compose.onNodeWithText("Choose my screenshot").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Try a sample").performClick()
        compose.runOnIdle { assertEquals(1, samples) }
    }

    @Test fun keyboardAndArrowKeepInvalidSearchesLocalAndSubmitOnlyExplicitMatches() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val results = mutableListOf<List<Detected>>()
        compose.setContent {
            ScouterTheme {
                HomeScreen(standard, SetupActions(), WalletUiState(), {}, {}, {}, onSearch = { raw ->
                    val intent = SheetActivity.textIntent(context, raw, SheetRequest.SOURCE_SEARCH)
                    results.add(SheetRequest.from(intent).tokens)
                })
            }
        }
        val field = compose.onNodeWithContentDescription("Token ticker or address")
        val arrow = compose.onNodeWithContentDescription("Check token")
        val link = "https://x.com/example/status/123?t=\$BAD"
        field.performTextReplacement(link)
        field.performImeAction()
        compose.onNodeWithText("Only the link came through").assertIsDisplayed()
        field.assertTextContains(link)
        field.performTextReplacement("just an example")
        arrow.performClick()
        compose.onNodeWithText("No ticker or mint found").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, results.size) }
        field.performTextReplacement("Watch \$WIF")
        field.performImeAction()
        field.performTextReplacement("\$SKR and \$BONK $link")
        arrow.performClick()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    listOf(Detected.Cashtag("WIF")),
                    listOf(Detected.Cashtag("SKR"), Detected.Cashtag("BONK")),
                ),
                results,
            )
        }
    }

    @Test fun homeStartsWithActionsAndKeepsWalletOptional() {
        var connects = 0
        compose.setContent {
            ScouterTheme {
                HomeScreen(standard, SetupActions(), WalletUiState(), { connects++ }, {}, {}, {},
                    onOpenSandbox = { error("Use the Sandbox tab") })
            }
        }
        compose.onNodeWithText("Sandbox").assertDoesNotExist()
        compose.onNodeWithText("Choose screenshot").assertIsDisplayed()
        compose.onNodeWithText("Check clipboard").assertIsDisplayed()
        compose.onNodeWithText("Wallet").performClick()
        compose.onNodeWithText("Only needed for live swaps.").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, connects) }
    }
}
