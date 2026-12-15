package trade.scouter.app.scout

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.hasSetTextAction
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
            listOf(Detected.Cashtag("WIF"), Detected.Mint(address), Detected.Cashtag("BONK")),
        )
        var current by androidx.compose.runtime.mutableStateOf(state)
        compose.setContent {
            ScouterTheme {
                ScreenshotReview(current, { current = current.toggle(it) }, { opened++ }, {}, {},
                    { current = current.focus(it) }, { current = current.switchMode() }, {}, { current = current.swapReading(it) })
            }
        }
        compose.onNodeWithText("Check \$WIF").assertIsDisplayed()
        compose.onNodeWithText(address).performScrollTo().performClick()
        compose.onNodeWithText("Confirm the address").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Include $address").assertIsOff()
        compose.onNodeWithText("\$BONK").performScrollTo().performClick()
        compose.onNodeWithText("Check \$BONK").assertIsDisplayed()
        compose.onNodeWithText("Choose several").performClick()
        compose.onNodeWithText("\$WIF").performClick()
        compose.onNodeWithContentDescription("Include \$BONK").assertIsOn()
        compose.onNodeWithContentDescription("Include \$WIF").assertIsOff().performClick()
        compose.onNodeWithText("View full image").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle { assertEquals(0, opened) }
        compose.onNodeWithText("Check 2 tokens").performClick()
        compose.runOnIdle {
            assertEquals(listOf("\$WIF", "\$BONK"), approvedQueries(current.tokens, current.checked))
            assertEquals(1, opened)
        }
    }

    @Test fun closeReadIsVisibleReversibleAndRequiresApproval() {
        val original = Detected.Cashtag("NVDAy")
        val corrected = Detected.Cashtag("NVDAx")
        val box = android.graphics.Rect(10, 10, 55, 40)
        val raw = CaptureState.Review(
            Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888),
            listOf(original, Detected.Cashtag("WIF")),
            bounds = mapOf(original.key to box),
            otherReadings = mapOf(original.key to corrected),
        )
        val reviewed = raw.swapReading(original.key)
        assertEquals(raw, reviewed.swapReading(corrected.key))
        assertEquals(reviewed, reviewed.swapReading("unrecognized"))
        assertEquals(box, reviewed.bounds.getValue(corrected.key))
        assertEquals(corrected.key, reviewed.focused)
        assertEquals(setOf(corrected.key), reviewed.checked)
        val batch = reviewed.switchMode().toggle("\$WIF").swapReading(corrected.key)
        assertEquals(listOf("\$NVDAy", "\$WIF"), approvedQueries(batch.tokens, batch.checked))
        assertEquals("\$WIF", batch.focused)

        var sent = emptyList<String>()
        var current by androidx.compose.runtime.mutableStateOf(reviewed)
        compose.setContent {
            ScouterTheme {
                ScreenshotReview(current, { current = current.toggle(it) },
                    { sent = approvedQueries(current.tokens, current.checked) }, {}, {},
                    { current = current.focus(it) }, { current = current.switchMode() }, {},
                    { current = current.swapReading(it) })
            }
        }
        compose.onNodeWithText("Check \$NVDAx").assertIsDisplayed()
        compose.onNodeWithText("Use \$NVDAy").performScrollTo().performClick()
        compose.onNodeWithText("Check \$NVDAy").assertIsDisplayed()
        compose.onNodeWithText("Use \$NVDAx").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(sent.isEmpty()) }
        compose.onNodeWithText("Check \$NVDAx").performClick()
        compose.runOnIdle { assertEquals(listOf("\$NVDAx"), sent) }
    }

    @Test fun expiredReviewNeedsAFreshImageOrManualEntry() {
        var manual = ""
        val vm = ScreenshotViewModel(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as android.app.Application)
        vm.open(null, restored = true)
        assertEquals(CaptureState.Expired, vm.state)
        assertTrue(vm.queries().isEmpty())
        compose.setContent {
            ScouterTheme { ScreenshotReview(vm.state, {}, {}, {}, {}, {}, {}, { manual = it }, {}) }
        }
        compose.onNodeWithText("Review closed").assertIsDisplayed()
        compose.onNodeWithText("Choose another image").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("WIF")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.runOnIdle { assertEquals("WIF", manual) }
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
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val label = context.applicationInfo.loadLabel(context.packageManager)
        compose.onNodeWithText("Share → $label.", substring = true).assertExists()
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
