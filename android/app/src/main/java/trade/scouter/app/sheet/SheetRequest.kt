package trade.scouter.app.sheet

import android.content.Intent
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.TokenExtractor

/**
 * What the sheet was opened for. The sheet is exported (share target), so every input is
 * untrusted: the token comes only from [TokenExtractor] and the source is sanitized.
 */
data class SheetRequest(val token: Detected?, val source: String) {
    companion object {
        const val EXTRA_QUERY = "query"
        const val EXTRA_SOURCE = "source"
        const val SOURCE_SANDBOX = "sandbox"
        const val SOURCE_SHARE = "share"
        const val SOURCE_SEARCH = "search"

        private val SAFE_SOURCE = Regex("[A-Za-z0-9._-]{1,64}")

        fun from(intent: Intent): SheetRequest =
            if (intent.action == Intent.ACTION_SEND) {
                SheetRequest(firstToken(intent.getStringExtra(Intent.EXTRA_TEXT)), SOURCE_SHARE)
            } else {
                val source = intent.getStringExtra(EXTRA_SOURCE)?.takeIf(SAFE_SOURCE::matches) ?: "unknown"
                SheetRequest(firstToken(intent.getStringExtra(EXTRA_QUERY)), source)
            }

        private fun firstToken(text: String?): Detected? =
            text?.take(MAX_TEXT)?.let(TokenExtractor::extract)?.firstOrNull()

        private const val MAX_TEXT = 10_000
    }
}
