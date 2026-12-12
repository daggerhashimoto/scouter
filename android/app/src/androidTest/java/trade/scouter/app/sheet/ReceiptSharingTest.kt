package trade.scouter.app.sheet

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import java.io.File
import java.util.UUID

class ReceiptSharingTest {
    @Test fun recentReceiptUrisRemainReadableAfterAnotherShare() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val receipt = SwapReceipt(
            id = UUID.randomUUID().toString(),
            paper = true, side = Side.BUY, token = QuoteAsset.USDC.asset,
            input = QuoteAsset.SOL.asset, output = QuoteAsset.USDC.asset,
            inAmount = "10000000", outAmount = "600000", timeMillis = 1_765_400_000_000,
        )
        val files = mutableListOf<File>()
        try {
            for (style in ReceiptStyle.entries) {
                val copy = receipt.copy(id = UUID.randomUUID().toString())
                files += ReceiptImage.write(context, copy, null, null, style)
            }
            for (file in files) {
                val uri = ReceiptImage.uri(context, file)
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }
                assertEquals(ReceiptImage.WIDTH, options.outWidth)
                assertEquals(ReceiptImage.HEIGHT, options.outHeight)
                assertEquals(ReceiptImage.MIME, options.outMimeType)
            }
        } finally {
            files.forEach { it.delete() }
        }
    }
}
