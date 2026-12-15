package trade.scouter.app.sheet

import android.content.Intent
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
import trade.scouter.app.scanner.TokenExtractor

/**
 * What the sheet was opened for. The exported entry points forward sanitized data. Every input is
 * untrusted: tokens come only from [TokenExtractor] and the source is sanitized.
 *
 * [tokens]: every token found, in text or screen order, at most [ScreenTokens.MAX_TOKENS].
 * [token]: the one being shown. With a single token it is that token; with several it is null
 * until the user picks one from the list.
 *
 * [readClipboard]: an explicit pill or Quick Scout tap. The sheet reads the clipboard once, when
 * its window gets focus, and replaces this request with the tokens it finds (or none).
 */
data class SheetRequest(
    val token: Detected?,
    val source: String,
    val readClipboard: Boolean = false,
    val tokens: List<Detected> = listOfNotNull(token),
    val issue: InputIssue? = null,
) {
    /** Bound to the original launch, including after process death. A new search may only
     * narrow privileges. A Sandbox history row must never count as a new sighting. */
    val practice: Boolean get() = source == SOURCE_SANDBOX || source == SOURCE_SANDBOX_HISTORY

    fun searching(next: Detected) = SheetRequest(next, if (practice) SOURCE_SANDBOX else SOURCE_SEARCH)

    /** Several tokens and none picked yet: the token list is showing. */
    val listing: Boolean get() = token == null && tokens.size > 1

    companion object {
        internal const val EXTRA_ISSUE = "inputIssue"
        const val EXTRA_QUERY = "query"
        const val EXTRA_QUERIES = "queries"
        const val EXTRA_SOURCE = "source"
        const val SOURCE_SANDBOX = "sandbox"
        const val SOURCE_SANDBOX_HISTORY = "sandbox-history"
        const val SOURCE_SHARE = "share"
        const val SOURCE_SCREENSHOT = "screenshot"
        const val SOURCE_SELECTION = "selection"
        const val SOURCE_SEARCH = "search"
        const val SOURCE_CLIPBOARD = "clipboard"

        /** Re-opened from a Spotted row: not a new sighting, so it isn't recorded again. */
        const val SOURCE_SPOTTED = "spotted"

        private val SAFE_SOURCE = Regex("[A-Za-z0-9._-]{1,64}")

        /**
         * [consumeClipboardArm] is asked only for a clipboard-source intent; it returns true once
         * per pill or Quick Scout tap, so an intent from another app never makes the sheet read the clipboard.
         */
        fun from(intent: Intent, consumeClipboardArm: () -> Boolean = { false }): SheetRequest =
            if (intent.action == Intent.ACTION_SEND) {
                val shared = runCatching { intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() }.getOrNull()
                of(allTokens(shared), SOURCE_SHARE)
            } else {
                val source = intent.getStringExtra(EXTRA_SOURCE)?.takeIf(SAFE_SOURCE::matches) ?: "unknown"
                val queries = intent.getStringArrayExtra(EXTRA_QUERIES)?.take(ScreenTokens.MAX_TOKENS)
                val tokens = if (queries != null) {
                    queries.mapNotNull { firstToken(it) }.distinctBy { it.key }
                } else {
                    listOfNotNull(firstToken(intent.getStringExtra(EXTRA_QUERY)))
                }
                val readClipboard = source == SOURCE_CLIPBOARD && tokens.isEmpty() && consumeClipboardArm()
                val issue = intent.getStringExtra(EXTRA_ISSUE)?.let { name -> InputIssue.entries.find { it.name == name } }
                of(tokens, source, readClipboard).copy(issue = issue)
            }

        /** One token opens straight away; several open the list. */
        fun of(tokens: List<Detected>, source: String, readClipboard: Boolean = false): SheetRequest {
            val capped = tokens.take(ScreenTokens.MAX_TOKENS)
            return SheetRequest(capped.singleOrNull(), source, readClipboard, capped)
        }

        private fun firstToken(text: String?): Detected? =
            text?.take(MAX_SCOUT_TEXT)?.let(TokenExtractor::extract)?.firstOrNull()

        private fun allTokens(text: String?): List<Detected> =
            text?.take(MAX_SCOUT_TEXT)?.let(TokenExtractor::extract).orEmpty()
    }
}

/**
 * How the sheet first presents: the compact HUD card (pill, share sheet, Sandbox) or the full
 * trade sheet (in-app search, Spotted). [anchorY] is the pill's centre on screen in px, so the
 * HUD opens beside it. Display only; untrusted, so clamped.
 */
data class SheetPresentation(val hud: Boolean, val anchorY: Int? = null) {
    companion object {
        const val EXTRA_PRESENTATION = "presentation"
        const val EXTRA_ANCHOR_Y = "anchorY"
        const val HUD = "hud"
        const val SHEET = "sheet"

        fun from(intent: Intent): SheetPresentation {
            val hud = intent.action == Intent.ACTION_SEND || intent.getStringExtra(EXTRA_PRESENTATION) != SHEET
            val anchor = intent.getIntExtra(EXTRA_ANCHOR_Y, -1).takeIf { it in 0..20_000 }
            return SheetPresentation(hud, anchor)
        }
    }
}
