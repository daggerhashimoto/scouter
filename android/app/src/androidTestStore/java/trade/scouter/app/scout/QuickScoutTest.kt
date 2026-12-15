package trade.scouter.app.scout

import android.content.ClipDescription
import android.content.Intent
import android.os.PersistableBundle
import org.junit.Assert.*
import org.junit.Test
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.canReadScoutClip

class QuickScoutTest {
    @Test fun skipsSensitiveAndNonTextClipsBeforeReadingTheirContents() {
        fun clip(type: String) = ClipDescription("example", arrayOf(type))
        assertFalse(canReadScoutClip(null))
        assertFalse(canReadScoutClip(clip(ClipDescription.MIMETYPE_TEXT_URILIST)))
        assertFalse(canReadScoutClip(clip("image/png")))
        val description = clip(ClipDescription.MIMETYPE_TEXT_PLAIN)
        assertTrue(canReadScoutClip(description))
        description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        assertFalse(canReadScoutClip(description))
    }

    @Test fun clipboardIsPrivateAndArmedForJustOneRequest() {
        var armed = true
        fun parse(intent: Intent) = SheetRequest.from(intent) { armed.also { armed = false } }
        val spoof = Intent(Intent.ACTION_SEND).putExtra(SheetRequest.EXTRA_SOURCE, SheetRequest.SOURCE_CLIPBOARD)
        assertFalse(parse(spoof).readClipboard)
        assertTrue(armed)
        val tile = Intent().putExtra(SheetRequest.EXTRA_SOURCE, SheetRequest.SOURCE_CLIPBOARD)
        assertTrue(parse(tile).readClipboard)
        assertFalse(parse(tile).readClipboard)
    }
}
