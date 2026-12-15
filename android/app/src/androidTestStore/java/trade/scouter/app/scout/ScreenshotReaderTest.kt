package trade.scouter.app.scout

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test
import trade.scouter.app.scanner.Detected

class ScreenshotReaderTest {
    private val image = Uri.parse("content://example/screenshot")
    private fun share(uri: Uri = image): Intent = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, "\$INJECT")

    @Test fun acceptsOnlyOneUnambiguousContentImage() {
        assertEquals(image, singleSharedImage(share()))
        val clip = ClipData.newRawUri("capture", image)
        assertEquals(image, singleSharedImage(Intent(Intent.ACTION_SEND).setType("image/*").also { it.clipData = clip }))
        assertNull(singleSharedImage(share().setAction(Intent.ACTION_SEND_MULTIPLE)))
        assertNull(singleSharedImage(share().setType("text/plain")))
        assertNull(singleSharedImage(share(Uri.parse("file:///private/capture.png"))))
        assertNull(singleSharedImage(share(Uri.parse("https://example.org/capture"))))
        assertNull(singleSharedImage(share().putExtra(Intent.EXTRA_STREAM, "\$FAKE")))
        assertNull(singleSharedImage(share(Uri.parse("content://other/shot")).also { it.clipData = clip }))
        clip.addItem(ClipData.Item(image))
        assertNull(singleSharedImage(share().also { it.clipData = clip }))
        assertFalse(hasImageGrant(InstrumentationRegistry.getInstrumentation().targetContext, image))
    }

    @Test fun recognizesTwoCashtagsFromAnActualBitmapWithTheBundledModel() {
        val bytes = ByteArrayOutputStream()
        val src = Bitmap.createBitmap(1080, 420, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(src)
        canvas.drawColor(Color.rgb(12, 16, 22))
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 72f; color = Color.WHITE }
        canvas.drawText("Watching \$BONK", 64f, 140f, ink)
        canvas.drawText("and \$WIF today.", 64f, 270f, ink)
        src.compress(Bitmap.CompressFormat.PNG, 100, bytes)
        val bitmap = decodeScreenshot(bytes.toByteArray())
        assertEquals(1080, bitmap.width)
        assertEquals(420, bitmap.height)
        val review = recognizeTokens(bitmap)
        assertEquals(listOf(Detected.Cashtag("BONK"), Detected.Cashtag("WIF")), review.tokens)
        val first = review.bounds.getValue(review.tokens.first().key)
        val second = review.bounds.getValue(review.tokens.last().key)
        assertTrue(first.bottom < second.top)
        assertTrue(first.left > 190)
        assertEquals(review.tokens.first().key, review.focused)
        val wif = review.focus(review.tokens.last().key)
        assertEquals(listOf("\$WIF"), approvedQueries(wif.tokens, wif.checked))
        val batch = wif.switchMode().focus(review.tokens.first().key)
        assertEquals(wif.checked, batch.checked)
        assertEquals(review.tokens.first().key, batch.focused)
        assertEquals(batch, batch.focus("injected"))
        assertEquals(batch, batch.toggle("injected"))
    }

    @Test fun readsAnXStockCardAndKeepsALiteralYDistinct() {
        for (symbol in listOf("NVDAx", "NVDAY")) {
            val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(16, 19, 25))
            val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 28f }
            canvas.drawText("WATCHLIST  •  NVIDIA xStock", 260f, 260f, ink)
            ink.textSize = 92f
            ink.isFakeBoldText = true
            canvas.drawText("$" + symbol, 260f, 362f, ink)
            ink.textSize = 44f
            canvas.drawText("Also following \$WIF", 104f, 540f, ink)
            val result = recognizeTokens(bitmap)
            assertEquals(listOf("$" + symbol.uppercase(), "\$WIF"), result.tokens.map { it.key })
            assertEquals(setOf(result.tokens.first().key), result.checked)
            assertTrue(result.bounds.getValue(result.tokens.first().key).contains(380, 320))
        }
    }
}
