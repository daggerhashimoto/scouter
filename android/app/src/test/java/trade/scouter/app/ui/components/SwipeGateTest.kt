package trade.scouter.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Swipe to Trade commit rules. Fractions are of the thumb's travel; velocities in dp/s. */
class SwipeGateTest {

    @Test
    fun `release below the threshold springs back`() {
        val gate = SwipeGate()
        assertEquals(SwipeEvent.SPRING_BACK, gate.onRelease(0.40f, 0f))
        assertEquals(SwipeEvent.SPRING_BACK, gate.onRelease(0.61f, 300f))
        assertFalse(gate.committed)
    }

    @Test
    fun `release at or above the threshold commits`() {
        assertEquals(SwipeEvent.COMMIT, SwipeGate().onRelease(0.62f, 0f))
        assertEquals(SwipeEvent.COMMIT, SwipeGate().onRelease(0.70f, 0f))
        assertEquals(SwipeEvent.COMMIT, SwipeGate().onRelease(0.90f, -200f))
    }

    @Test
    fun `a rightward fling commits from short of the threshold`() {
        assertEquals(SwipeEvent.COMMIT, SwipeGate().onRelease(0.30f, 1_400f))
        assertEquals(SwipeEvent.COMMIT, SwipeGate().onRelease(0.15f, 1_000f))
    }

    @Test
    fun `a fling needs some travel and some speed`() {
        assertEquals(SwipeEvent.SPRING_BACK, SwipeGate().onRelease(0.05f, 3_000f))
        assertEquals(SwipeEvent.SPRING_BACK, SwipeGate().onRelease(0.40f, 900f))
    }

    @Test
    fun `a leftward fling springs back even past the threshold`() {
        assertEquals(SwipeEvent.SPRING_BACK, SwipeGate().onRelease(0.80f, -1_200f))
    }

    @Test
    fun `dragging to 95 percent commits without a release`() {
        val gate = SwipeGate()
        assertEquals(SwipeEvent.NONE, gate.onDrag(0.10f, 0.50f))
        assertEquals(SwipeEvent.ARMED, gate.onDrag(0.50f, 0.70f))
        assertEquals(SwipeEvent.NONE, gate.onDrag(0.70f, 0.94f))
        assertEquals(SwipeEvent.COMMIT, gate.onDrag(0.94f, 0.95f))
        assertTrue(gate.committed)
    }

    @Test
    fun `crossing the threshold arms once per crossing`() {
        val gate = SwipeGate()
        assertEquals(SwipeEvent.ARMED, gate.onDrag(0.60f, 0.63f))
        assertEquals(SwipeEvent.NONE, gate.onDrag(0.63f, 0.66f))
        assertEquals(SwipeEvent.NONE, gate.onDrag(0.66f, 0.50f))
        assertEquals(SwipeEvent.ARMED, gate.onDrag(0.50f, 0.64f))
    }

    @Test
    fun `it never commits twice`() {
        val gate = SwipeGate()
        assertEquals(SwipeEvent.COMMIT, gate.onDrag(0.90f, 1f))
        // The finger keeps moving, then lifts, then taps: nothing more.
        assertEquals(SwipeEvent.NONE, gate.onDrag(1f, 1f))
        assertEquals(SwipeEvent.NONE, gate.onRelease(1f, 2_000f))
        assertEquals(SwipeEvent.NONE, gate.onTap())
    }

    @Test
    fun `a tap commits once, and reset re-arms`() {
        val gate = SwipeGate()
        assertEquals(SwipeEvent.COMMIT, gate.onTap())
        assertEquals(SwipeEvent.NONE, gate.onTap())
        assertEquals(SwipeEvent.NONE, gate.onRelease(0.9f, 0f))
        gate.reset()
        assertEquals(SwipeEvent.COMMIT, gate.onRelease(0.9f, 0f))
    }
}
