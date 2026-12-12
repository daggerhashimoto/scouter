package trade.scouter.app.ui.settings

import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.ui.home.Grants
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupState
import trade.scouter.app.ui.theme.ScouterTheme

class ScannerSettingsUiTest {
    @get:Rule val compose = createComposeRule()

    private fun show() {
        var state by mutableStateOf(
            SetupState(hasScanner = true, grants = Grants(overlay = true, scanner = true), pillRunning = true, scanEnabled = false),
        )
        val actions = SetupActions(
            onScanChange = { state = state.copy(scanEnabled = it) },
            onReadXPostsChange = { state = state.copy(readXPosts = it) },
        )
        compose.setContent { ScouterTheme { SettingsScreen(state, actions, onOpenLab = null) } }
    }

    @Test fun childFollowsDetectionUntilDisabledByTheUser() {
        assumeTrue(Build.VERSION.SDK_INT >= 34)
        show()
        val detection = compose.onNodeWithContentDescription("Token detection")
        val posts = compose.onNodeWithText("Read open X posts")
        posts.performScrollTo().assertIsNotEnabled().assertIsOff()
        detection.performClick()
        posts.assertIsEnabled().assertIsOn().performClick()
        posts.assertIsOff()
        detection.performClick()
        posts.assertIsNotEnabled().assertIsOff()
        detection.performClick()
        posts.assertIsEnabled().assertIsOff()
    }

    @Test fun privacyDetailsCanBeReadOnDemand() {
        show()
        val details = compose.onNodeWithText("Scouter sends matched tickers", substring = true)
        details.assertDoesNotExist()
        compose.onNodeWithText("Scanner privacy").performScrollTo().performClick()
        details.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Hide privacy details").performClick()
        details.assertDoesNotExist()
    }
}
