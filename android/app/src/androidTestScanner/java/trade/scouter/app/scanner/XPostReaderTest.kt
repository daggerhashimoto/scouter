package trade.scouter.app.scanner

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class XPostReaderTest {
    @Test fun stoppedScannerDiscardsPendingCropWithoutReturningMatches() {
        val crop = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        var result: List<Detected.Cashtag>? = null
        recognizePost(crop, cancelled = { true }) { result = it }
        assertTrue(crop.isRecycled)
        assertEquals(emptyList<Detected.Cashtag>(), result)
    }

    @Test fun onlyRecognizesSymbolsInsideThePost() {
        val frame = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 64f
            typeface = Typeface.DEFAULT
        }
        Canvas(frame).apply {
            drawColor(Color.BLACK)
            drawText("Other post \$SOL", 32f, 120f, paint)
            drawText("Today: \$JUP and \$BONK", 48f, 640f, paint)
            drawText("Reply \$WIF", 48f, 980f, paint)
        }
        val region = PostRegion(1, 23, 1200, 1200, 24, 506, 1164, 822)
        assertNull(cropPost(frame, region.copy(width = 800)))
        // Android's screenshot callback supplies a hardware bitmap.
        val hardware = checkNotNull(frame.copy(Bitmap.Config.HARDWARE, false))
        frame.recycle()
        val crop = checkNotNull(cropPost(hardware, region))
        hardware.recycle()
        assertEquals(Bitmap.Config.ARGB_8888, crop.config)
        val ready = CountDownLatch(1)
        var symbols = emptyList<String>()
        recognizePost(crop) { result ->
            symbols = result.map { it.symbol }
            ready.countDown()
        }
        assertTrue(ready.await(15, TimeUnit.SECONDS))
        assertTrue(crop.isRecycled)
        assertEquals(listOf("JUP", "BONK"), symbols)
    }
}
