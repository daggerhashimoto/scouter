package trade.scouter.app.scout

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import trade.scouter.app.scanner.query
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.selectedTokens

/** Read-only text action. Return no replacement, even when the host is an editor. */
class SelectionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        if (savedInstanceState == null && intent.action == Intent.ACTION_PROCESS_TEXT && intent.type == "text/plain") {
            val tokens = try {
                selectedTokens(intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))
            } catch (_: RuntimeException) {
                emptyList()
            }
            // Never forward caller-controlled extras, source, flags or a clipboard request.
            startActivity(SheetActivity.tokensIntent(this, tokens.map { it.query }, SheetRequest.SOURCE_SELECTION))
        }
        finish()
    }
}
