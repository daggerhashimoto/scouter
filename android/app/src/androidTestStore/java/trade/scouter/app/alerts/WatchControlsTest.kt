package trade.scouter.app.alerts

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.ui.spotted.SpottedBody
import trade.scouter.app.ui.spotted.SpottedPrices
import trade.scouter.app.ui.theme.ScouterTheme

class WatchControlsTest {
    @get:Rule val compose = createComposeRule()
    private val watch = PriceAlert("test-mint", "WIF", 1.0, createdAtMillis = 1)

    @Test fun anEmptyHistoryStillExposesPausedWatches() {
        var managed = ""
        compose.setContent {
            ScouterTheme {
                val watches = WatchControls(listOf(watch), enabled = false, manage = { managed = it.mint }, enable = {})
                CompositionLocalProvider(LocalWatches provides watches) {
                    SpottedBody(emptyList(), SpottedPrices(), 123L, {}, {}, watchedMints = setOf(watch.mint))
                }
            }
        }
        compose.onNodeWithText("Saved · alerts paused").assertIsDisplayed()
        compose.onNodeWithText("Manage").performClick()
        compose.runOnIdle { assertEquals("test-mint", managed) }
    }

    @Test fun clearingHistoryRequiresAnExplicitDecisionAboutTheWatch() {
        var stopped: Boolean? = null
        compose.setContent {
            ScouterTheme {
                ClearHistoryDialog(1, dismiss = {}, clear = { stopped = it })
            }
        }
        compose.onNodeWithText("Clear history and stop 1 watch").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(null, stopped) }
        compose.onNodeWithText("Clear history, keep 1 watch").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(false, stopped) }
    }

    @Test fun blockedWatchCanBeStoppedWithoutEnablingNotifications() {
        var removed = false
        compose.setContent {
            ScouterTheme {
                WatchDialog(watch, saved = true, enabled = false, full = false, busy = false, error = null,
                    save = { error("Must not enable") }, stop = { removed = true }, dismiss = {})
            }
        }
        compose.onNodeWithText("Alerts paused").assertIsDisplayed()
        compose.onNodeWithText("Stop watching WIF").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, removed) }
    }
}
