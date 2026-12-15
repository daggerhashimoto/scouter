package trade.scouter.app.scout

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest

/** Read-only text action. Return no replacement, even when the host is an editor. */
class SelectionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        if (savedInstanceState == null && intent.action == Intent.ACTION_PROCESS_TEXT && intent.type == "text/plain") {
            val sheet = try {
                SheetActivity.textIntent(this, intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT), SheetRequest.SOURCE_SELECTION)
            } catch (_: RuntimeException) {
                SheetActivity.textIntent(this, null, SheetRequest.SOURCE_SELECTION)
            }
            // Never forward caller-controlled extras, source, flags or a clipboard request.
            startActivity(sheet)
        }
        finish()
    }
}
