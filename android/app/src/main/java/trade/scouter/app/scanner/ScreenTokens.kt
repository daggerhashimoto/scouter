package trade.scouter.app.scanner

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The tokens visible on screen right now in [sourcePackage], in screen order (top to bottom),
 * deduped by [Detected.key] and capped at [MAX_TOKENS]. Empty when nothing is visible or the user
 * left a watched app. Carries only the matches, never the surrounding text.
 */
data class ScreenTokens(
    val sourcePackage: String? = null,
    val tokens: List<Detected> = emptyList(),
    /** New matches, including those seen again when opening an X post. The pill glows for these. */
    val newlySeen: List<Detected> = emptyList(),
    /** `SystemClock.elapsedRealtime()` of the scan that produced this snapshot. */
    val atMillis: Long = 0L,
) {
    companion object {
        const val MAX_TOKENS = 8
        val EMPTY = ScreenTokens()
    }
}

/**
 * Process-wide holder for the latest [ScreenTokens]. The scanner flavor's accessibility service
 * publishes on every scan whose result changed; the pill reads [state]. Debug tools may publish
 * fakes. Main thread only.
 */
object ScreenTokensHub {
    private val _state = MutableStateFlow(ScreenTokens.EMPTY)
    val state: StateFlow<ScreenTokens> = _state.asStateFlow()

    fun publish(snapshot: ScreenTokens) {
        _state.value = snapshot
    }

    fun clear() {
        _state.value = ScreenTokens.EMPTY
    }
}
