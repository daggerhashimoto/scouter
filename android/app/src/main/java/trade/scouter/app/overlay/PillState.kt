package trade.scouter.app.overlay

import trade.scouter.app.scanner.Detection
import trade.scouter.app.scanner.query

/** What a pill tap opens. */
sealed interface PillTarget {
    data class Token(val detection: Detection) : PillTarget

    /** No fresh detection: the sheet reads the clipboard once it has focus. */
    data object Clipboard : PillTarget
}

/**
 * The latest detection and its age. Pure, so the timing rules are unit-tested.
 * - The label shows for [labelMs] after a detection, then the pill tucks to a bare edge tab.
 * - A tap opens the detection for [freshMs]. That matches `DetectionGate`'s 60 s dedupe:
 *   a token still on screen isn't emitted again within it, so it must stay reachable.
 *   After that, a tap scouts the clipboard.
 */
class PillState(
    private val labelMs: Long = LABEL_MS,
    private val freshMs: Long = FRESH_MS,
) {
    private var latest: Detection? = null
    private var at = 0L

    fun onDetection(detection: Detection, now: Long) {
        latest = detection
        at = now
    }

    fun clear() {
        latest = null
    }

    /** The label to show, or null when the pill is tucked. */
    fun label(now: Long): String? = latest?.takeIf { now - at < labelMs }?.detected?.query

    fun target(now: Long): PillTarget =
        latest?.takeIf { now - at < freshMs }?.let { PillTarget.Token(it) } ?: PillTarget.Clipboard

    companion object {
        const val LABEL_MS = 8_000L
        const val FRESH_MS = 60_000L
    }
}
