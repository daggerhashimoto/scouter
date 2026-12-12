package trade.scouter.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Hold to swap anyway": wall-clock timing, ticks, early release and the accessibility action. Times in ms. */
class HoldGateTest {

    /** Runs frames every [step] ms from [from] to [to] and collects the events. */
    private fun HoldGate.frames(from: Long, to: Long, step: Long = 16): List<HoldEvent> =
        (from..to step step).map { update(it) }.filter { it != HoldEvent.NONE }

    @Test
    fun `a full hold ticks four times, then completes once at 1_2 s`() {
        val gate = HoldGate()
        gate.press(1_000)
        val events = gate.frames(1_000, 2_190)
        assertEquals(List(4) { HoldEvent.TICK }, events)
        assertFalse(gate.completed)
        assertEquals(HoldEvent.COMPLETE, gate.update(2_200))
        assertTrue(gate.completed)
        assertEquals(1f, gate.progress(2_200))
        // Once only: more frames and the release do nothing.
        assertEquals(emptyList<HoldEvent>(), gate.frames(2_216, 3_000))
        assertEquals(HoldEvent.NONE, gate.release(3_000))
    }

    @Test
    fun `releasing early resets the fill`() {
        val gate = HoldGate()
        gate.press(0)
        gate.frames(0, 900)
        assertEquals(0.75f, gate.progress(900), 0.001f)
        assertEquals(HoldEvent.RESET, gate.release(900))
        assertFalse(gate.completed)
        assertEquals(0f, gate.progress(1_500))
        assertEquals(HoldEvent.NONE, gate.update(1_500)) // not holding any more
    }

    @Test
    fun `cancellation never completes on a late frame and a new hold starts from zero`() {
        val gate = HoldGate()
        gate.press(0)
        gate.update(1199)
        assertEquals(HoldEvent.RESET, gate.release(null))
        assertEquals(HoldEvent.NONE, gate.update(1500))
        gate.press(2000)
        assertEquals(0f, gate.progress(2000))
        assertEquals(HoldEvent.COMPLETE, gate.update(3200))
    }

    @Test
    fun `a tap never completes`() {
        val gate = HoldGate()
        gate.press(0)
        assertEquals(HoldEvent.RESET, gate.release(90))
        assertFalse(gate.completed)
    }

    @Test
    fun `a release that lands after the full duration completes`() {
        val gate = HoldGate()
        gate.press(0)
        gate.frames(0, 1_184)
        assertEquals(HoldEvent.COMPLETE, gate.release(1_205))
        assertTrue(gate.completed)
    }

    @Test
    fun `a fresh hold after a reset starts from zero`() {
        val gate = HoldGate()
        gate.press(0)
        gate.release(600)
        gate.press(2_000)
        assertEquals(0f, gate.progress(2_000))
        assertEquals(List(4) { HoldEvent.TICK }, gate.frames(2_000, 3_190))
        assertEquals(HoldEvent.COMPLETE, gate.update(3_200))
    }

    @Test
    fun `a second finger doesn't restart the clock`() {
        val gate = HoldGate()
        gate.press(0)
        assertEquals(HoldEvent.NONE, gate.press(800))
        assertEquals(HoldEvent.COMPLETE, gate.update(1_200))
    }

    @Test
    fun `the accessibility long-click completes at once, and only once`() {
        val gate = HoldGate()
        assertEquals(HoldEvent.COMPLETE, gate.accessibilityHold())
        assertEquals(HoldEvent.NONE, gate.accessibilityHold())
        assertEquals(HoldEvent.NONE, gate.press(10))
        gate.reset()
        assertFalse(gate.completed)
        assertEquals(HoldEvent.COMPLETE, gate.accessibilityHold())
    }

    @Test
    fun `a clock that steps backwards never completes early`() {
        val gate = HoldGate()
        gate.press(1_000)
        assertEquals(HoldEvent.NONE, gate.update(500))
        assertEquals(0f, gate.progress(500))
    }
}
