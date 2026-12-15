package trade.scouter.app.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.WalletUiState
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
