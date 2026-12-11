package trade.scouter.app.ui.components

/** What a step of a slide-to-confirm gesture asks the UI to do. */
enum class SwipeEvent {
    /** Nothing to do (or the gesture already committed). */
    NONE,

    /** The thumb just moved past the release threshold: play a light haptic tick. */
    ARMED,

    /** Commit: run the thumb to the end, then complete. Returned at most once until [SwipeGate.reset]. */
    COMMIT,

    /** Released short of the threshold: spring the thumb back. */
    SPRING_BACK,
}

/**
 * Commit rules for "Swipe to Trade", in fractions of the thumb's travel (0 = start, 1 = end):
 * - released at or past [releaseFraction] commits;
 * - a rightward fling of at least [flingDpPerSec], released past [flingMinFraction], commits;
 * - a leftward fling of the same speed springs back, wherever it is released;
 * - dragging to [dragCommitFraction] commits at once, without waiting for the release;
 * - a tap commits.
 * It commits once: every later call returns [SwipeEvent.NONE] until [reset]. Pure, so it is unit-tested.
 */
class SwipeGate(
    val releaseFraction: Float = RELEASE_FRACTION,
    val dragCommitFraction: Float = DRAG_COMMIT_FRACTION,
    val flingDpPerSec: Float = FLING_DP_PER_SEC,
    val flingMinFraction: Float = FLING_MIN_FRACTION,
) {
    var committed: Boolean = false
        private set

    /** The thumb moved from [previous] to [fraction] during a drag. */
    fun onDrag(previous: Float, fraction: Float): SwipeEvent = when {
        committed -> SwipeEvent.NONE
        fraction >= dragCommitFraction -> commit()
        previous < releaseFraction && fraction >= releaseFraction -> SwipeEvent.ARMED
        else -> SwipeEvent.NONE
    }

    /** The finger lifted at [fraction], moving at [velocityDpPerSec] (positive = rightward). */
    fun onRelease(fraction: Float, velocityDpPerSec: Float): SwipeEvent = when {
        committed -> SwipeEvent.NONE
        velocityDpPerSec <= -flingDpPerSec -> SwipeEvent.SPRING_BACK
        fraction >= releaseFraction -> commit()
        velocityDpPerSec >= flingDpPerSec && fraction >= flingMinFraction -> commit()
        else -> SwipeEvent.SPRING_BACK
    }

    /** A tap on the track (or the accessibility click action). */
    fun onTap(): SwipeEvent = if (committed) SwipeEvent.NONE else commit()

    /** Ready for another gesture, e.g. when the slider is still on screen after the commit. */
    fun reset() {
        committed = false
    }

    private fun commit(): SwipeEvent {
        committed = true
        return SwipeEvent.COMMIT
    }

    companion object {
        const val RELEASE_FRACTION = 0.62f
        const val DRAG_COMMIT_FRACTION = 0.95f
        const val FLING_DP_PER_SEC = 1_000f
        const val FLING_MIN_FRACTION = 0.15f
    }
}
