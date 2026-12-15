package trade.scouter.app.sheet

import android.graphics.BitmapFactory
import android.content.ComponentName
import android.content.Intent
import androidx.core.content.IntentCompat
import trade.scouter.app.BuildConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
                val sharing = ReceiptImage.shareIntent(uri, receiptShareText(receipt))
                val outgoing = requireNotNull(IntentCompat.getParcelableExtra(sharing, Intent.EXTRA_INTENT, Intent::class.java))
                assertTrue(outgoing.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
                assertEquals(uri, outgoing.clipData?.getItemAt(0)?.uri)
                assertEquals(ReceiptImage.MIME, outgoing.type)
                if (BuildConfig.HAS_SCANNER) {
                    assertFalse(sharing.hasExtra(Intent.EXTRA_EXCLUDE_COMPONENTS))
                } else {
                    val excluded = IntentCompat.getParcelableArrayExtra(sharing, Intent.EXTRA_EXCLUDE_COMPONENTS, ComponentName::class.java)
                    assertEquals(listOf(ComponentName(context.packageName, "trade.scouter.app.scout.ScreenshotActivity")), excluded?.toList())
                    assertTrue(outgoing.getStringExtra(Intent.EXTRA_TEXT)!!.contains("Practice complete · no funds moved"))
                }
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
