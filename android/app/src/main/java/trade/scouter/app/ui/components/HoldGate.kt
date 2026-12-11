package trade.scouter.app.ui.components

/** What a step of a hold-to-confirm gesture asks the UI to do. */
enum class HoldEvent {
    /** Nothing to do. */
    NONE,

    /** The fill passed another tick mark: play a light tick. */
    TICK,

    /** Held for the full duration (or the accessibility long-click): confirm once, then proceed. */
    COMPLETE,

    /** Released early: the fill drains back to empty. */
    RESET,
}

/**
 * Timing rules for "Hold to swap anyway", driven by wall-clock milliseconds rather than an
 * animation, so turning system animations off (duration scale 0) can never shorten the hold.
 * - [press] starts the hold; [update] on every frame reports [HoldEvent.TICK] at each of the
 *   `ticks - 1` marks and [HoldEvent.COMPLETE] once the hold reaches [durationMs];
 * - [release] before that returns [HoldEvent.RESET] and empties the fill;
 * - [accessibilityHold] (the long-click semantics action) completes at once;
 * - a plain tap never completes. It completes once: later calls return NONE until [reset].
 * Pure, so it is unit-tested.
 */
class HoldGate(val durationMs: Long = DURATION_MS, val ticks: Int = TICKS) {
    private var pressedAt: Long? = null
    private var ticksFired = 0

    var completed: Boolean = false
        private set

    val holding: Boolean get() = pressedAt != null

    /** How full the button is, 0..1, at [nowMs]. */
    fun progress(nowMs: Long): Float {
        if (completed) return 1f
        val start = pressedAt ?: return 0f
        return ((nowMs - start).toFloat() / durationMs).coerceIn(0f, 1f)
    }

    /** The finger went down. Ignored while already holding or after completing. */
    fun press(nowMs: Long): HoldEvent {
        if (completed || pressedAt != null) return HoldEvent.NONE
        pressedAt = nowMs
        ticksFired = 0
        return HoldEvent.NONE
    }

    /** A frame while the finger is down. */
    fun update(nowMs: Long): HoldEvent {
        val start = pressedAt ?: return HoldEvent.NONE
        if (completed) return HoldEvent.NONE
        val elapsed = (nowMs - start).coerceAtLeast(0)
        if (elapsed >= durationMs) return complete()
        val due = (elapsed * ticks / durationMs).toInt()
        if (due > ticksFired) {
            ticksFired = due
            return HoldEvent.TICK
        }
        return HoldEvent.NONE
    }

    /** The finger lifted (or the gesture was cancelled). Completes only if the hold already ran its course. */
    fun release(nowMs: Long): HoldEvent {
        if (pressedAt == null) return HoldEvent.NONE
        if (update(nowMs) == HoldEvent.COMPLETE) return HoldEvent.COMPLETE
        pressedAt = null
        ticksFired = 0
        return HoldEvent.RESET
    }

    /** TalkBack's double-tap-and-hold (the long-click action): the deliberate gesture, done. */
    fun accessibilityHold(): HoldEvent = if (completed) HoldEvent.NONE else complete()

    /** Ready for another hold, e.g. after the confirm dialog was cancelled. */
    fun reset() {
        completed = false
        pressedAt = null
        ticksFired = 0
    }

    private fun complete(): HoldEvent {
        completed = true
        pressedAt = null
        return HoldEvent.COMPLETE
    }

    companion object {
        const val DURATION_MS = 1_200L

        /** Five equal steps: four ticks on the way, then the confirm. */
        const val TICKS = 5
    }
}
