package trade.scouter.app.sheet

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import trade.scouter.app.BuildConfig
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scanner.query

/**
 * Thin exported `ACTION_SEND` entry point. Keeping [SheetActivity] non-exported ensures external
 * apps cannot inject internal extras (`EXTRA_SOURCE`, `EXTRA_PRESENTATION`, `EXTRA_QUERY`), spoof
 * Spotted provenance, or race the pill's one-shot clipboard scout arm.
 */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = if (intent?.action == Intent.ACTION_SEND) {
            try {
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            } catch (e: RuntimeException) { // BadParcelableException from untrusted callers
                LabLog.error("Share extra rejected", e)
                null
            }
        } else {
            null
        }
        val forward = if (BuildConfig.HAS_SCANNER) {
            Intent(this, SheetActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_TEXT, text?.take(MAX_SCOUT_TEXT))
        } else {
            SheetActivity.tokensIntent(this, selectedTokens(text).map { it.query }, SheetRequest.SOURCE_SHARE)
        }
        startActivity(forward.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
        finish()
    }
}
