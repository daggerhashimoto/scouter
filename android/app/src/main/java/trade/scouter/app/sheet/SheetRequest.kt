package trade.scouter.app.sheet

import android.content.Intent
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.TokenExtractor

/**
 * What the sheet was opened for. The sheet is exported (share target), so every input is
 * untrusted: the token comes only from [TokenExtractor] and the source is sanitized.
 *
 * [readClipboard]: a pill tap with no fresh detection. The sheet reads the clipboard once, when
 * its window gets focus, and replaces this request with the token it finds (or none).
 */
data class SheetRequest(val token: Detected?, val source: String, val readClipboard: Boolean = false) {
    companion object {
        const val EXTRA_QUERY = "query"
        const val EXTRA_SOURCE = "source"
        const val SOURCE_SANDBOX = "sandbox"
        const val SOURCE_SHARE = "share"
        const val SOURCE_SEARCH = "search"
        const val SOURCE_CLIPBOARD = "clipboard"

        /** Re-opened from a Spotted row: not a new sighting, so it isn't recorded again. */
        const val SOURCE_SPOTTED = "spotted"

        private val SAFE_SOURCE = Regex("[A-Za-z0-9._-]{1,64}")

        /**
         * [consumeClipboardArm] is asked only for a clipboard-source intent; it returns true once
         * per pill tap, so an intent from another app never makes the sheet read the clipboard.
         */
        fun from(intent: Intent, consumeClipboardArm: () -> Boolean = { false }): SheetRequest =
            if (intent.action == Intent.ACTION_SEND) {
                SheetRequest(firstToken(intent.getStringExtra(Intent.EXTRA_TEXT)), SOURCE_SHARE)
            } else {
                val source = intent.getStringExtra(EXTRA_SOURCE)?.takeIf(SAFE_SOURCE::matches) ?: "unknown"
                val token = firstToken(intent.getStringExtra(EXTRA_QUERY))
                val readClipboard = source == SOURCE_CLIPBOARD && token == null && consumeClipboardArm()
                SheetRequest(token, source, readClipboard)
            }

        private fun firstToken(text: String?): Detected? =
            text?.take(MAX_SCOUT_TEXT)?.let(TokenExtractor::extract)?.firstOrNull()
    }
}
