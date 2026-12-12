package trade.scouter.app.sheet

import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.ui.components.HoldGate
import trade.scouter.app.ui.components.HoldToConfirm

class HoldCancellationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun losingTheQuoteCancelsThePendingHold() {
        var confirmations = 0
        val enabled = mutableStateOf(true)
        compose.setContent {
            HoldToConfirm("Hold", onConfirmed = { confirmations++ }, enabled = enabled.value)
        }
        val button = compose.onNodeWithText("Hold")
        compose.mainClock.autoAdvance = false
        try {
            button.performTouchInput { down(center) }
            compose.runOnUiThread { enabled.value = false }
            compose.mainClock.advanceTimeBy(64)
            button.performTouchInput { cancel() }
            // The gate uses device uptime, independent of animation duration scaling.
            SystemClock.sleep(HoldGate.DURATION_MS + 50)
            compose.mainClock.advanceTimeBy(64)
            compose.runOnUiThread { assertEquals(0, confirmations) }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
