package trade.scouter.app.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupState
import trade.scouter.app.ui.theme.ScouterTheme

class LegalLinksTest {
    @get:Rule val compose = createComposeRule()

    @Test fun settingsOpensBothLocalDocumentsAndReturnsToTheSamePosition() {
        compose.setContent {
            ScouterTheme {
                SettingsScreen(SetupState(hasScanner = true), SetupActions(), onOpenLab = null)
            }
        }
        compose.onNodeWithText("Privacy").performScrollTo().performClick()
        compose.onNodeWithText("Privacy policy").assertIsDisplayed()
        compose.onNodeWithText("View on scouter.trade").assertIsDisplayed()
        compose.onNodeWithText("automatic scanning requires both", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("For privacy questions", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Terms").assertIsDisplayed().performClick()
        compose.onNodeWithText("Terms of use").assertIsDisplayed()
        compose.onNodeWithText("View on scouter.trade").assertIsDisplayed()
        compose.onNodeWithText("are not parties to this agreement", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Warranties and liability").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("For questions about these terms", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Terms").assertIsDisplayed()
    }
}
