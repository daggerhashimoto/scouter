package trade.scouter.app.scout

import android.content.ClipDescription
import android.content.Intent
import android.os.PersistableBundle
import androidx.test.platform.app.InstrumentationRegistry
import trade.scouter.app.scanner.Detected
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetPresentation
import trade.scouter.app.sheet.InputIssue
import org.junit.Assert.*
import org.junit.Test
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.canReadScoutClip

class QuickScoutTest {
    @Test fun textActionsKeepAllMatchesAndNeverForwardTheRawPost() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (source in listOf(SheetRequest.SOURCE_SEARCH, SheetRequest.SOURCE_SHARE, SheetRequest.SOURCE_SELECTION)) {
            val text = "Watch \$WIF and \$BONK https://x.com/someone/status/123"
            val intent = SheetActivity.textIntent(context, text, source)
            val request = SheetRequest.from(intent)
            assertEquals(source, request.source)
            assertTrue(SheetPresentation.from(intent).hud)
            assertEquals(listOf(Detected.Cashtag("WIF"), Detected.Cashtag("BONK")), request.tokens)
            assertTrue(request.listing)
            assertFalse(intent.hasExtra(Intent.EXTRA_TEXT))
            assertFalse(intent.hasExtra(SheetRequest.EXTRA_QUERY))
            val link = SheetRequest.from(SheetActivity.textIntent(context, "https://x.com/post/123", source))
            assertTrue(link.tokens.isEmpty())
            assertEquals(InputIssue.LINK, link.issue)
            assertFalse(link.readClipboard)
        }
    }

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
