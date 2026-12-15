package trade.scouter.app.scout

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.R
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.scanner.Detected
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.listHeader
import trade.scouter.app.ui.home.EditionHome
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupState
import trade.scouter.app.ui.settings.SettingsScreen
import trade.scouter.app.ui.theme.ScouterTheme

class ScoutReviewTest {
    @get:Rule val compose = createComposeRule()
    private val address = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"

    @Test fun screenshotWaitsForReviewAndMintsNeedAnExplicitChoice() {
        var opened = 0
        val state = CaptureState.Review(
            Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888),
            listOf(Detected.Cashtag("WIF"), Detected.Mint(address)), 0.5f,
        )
        compose.setContent {
            ScouterTheme {
                var current by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(state) }
                ScreenshotReview(current, { key ->
                    val keys = current.checked
                    current = current.copy(checked = if (key in keys) keys - key else keys + key)
                }, { opened++ }, {}, {})
            }
        }
        compose.onNodeWithText("\$WIF").performScrollTo().assertIsOn().performClick()
        compose.onNodeWithText("Select a token").assertIsNotEnabled()
        compose.onNodeWithText(address).performScrollTo().assertIsOff().performClick()
        compose.runOnIdle { assertEquals(0, opened) }
        compose.onNodeWithText("Scout 1 token").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }

    @Test fun shareSourcesHaveSpecificHeadingsAndRetainCompatibleHistory() {
        assertEquals("2 tokens in your screenshot", listHeader(2, SheetRequest.SOURCE_SCREENSHOT))
        assertEquals("3 tokens in your selection", listHeader(3, SheetRequest.SOURCE_SELECTION))
        assertEquals(SpottedSource.SHARE, SpottedSource.fromRequestSource(SheetRequest.SOURCE_SCREENSHOT))
        assertEquals(SpottedSource.SHARE, SpottedSource.fromRequestSource(SheetRequest.SOURCE_SELECTION))
    }

    @Test fun practiceTextHasAnIdForTheAndroidProcessTextMenu() {
        compose.setContent {
            ScouterTheme { EditionHome(SetupState(hasScanner = false), SetupActions()) {} }
        }
        compose.onNodeWithText("Select to Scout").performClick()
        compose.waitForIdle()
        onView(withText("SKR")).check(matches(withId(R.id.scout_selection_sample)))
    }

    @Test fun standardHasNoOverlaySetupAndNoOverlayPermission() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        assertFalse(info.requestedPermissions.orEmpty().contains(android.Manifest.permission.SYSTEM_ALERT_WINDOW))
        compose.setContent {
            ScouterTheme {
                SettingsScreen(SetupState(hasScanner = false), SetupActions(), onOpenLab = null)
            }
        }
        compose.onNodeWithText("Floating pill").assertDoesNotExist()
        compose.onNodeWithText("Allow display over apps").assertDoesNotExist()
        compose.onNodeWithText("Token detection").assertDoesNotExist()
        compose.onNodeWithText("How to scout").performScrollTo().assertIsDisplayed()
    }
}
