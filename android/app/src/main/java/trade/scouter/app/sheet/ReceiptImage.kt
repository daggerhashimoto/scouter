package trade.scouter.app.sheet

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.annotation.FontRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import trade.scouter.app.BuildConfig
import trade.scouter.app.R
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.formatAmount
import trade.scouter.app.ui.components.formatUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.Obsidian
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.Violet
import trade.scouter.app.ui.theme.VioletText
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

/**
 * The branded receipt image for Share: 1080 × 1350 px, opaque Obsidian, the Scouter wordmark, the
 * token, amounts, price, time and the data credits. A paper fill carries a large violet
 * "PAPER FILL · simulated, no funds moved" banner and footer, so it can't pass for a trade record.
 * The wallet address is never drawn; a real swap shows only its short transaction signature.
 * Written to `cache/receipts/` (older receipts deleted) and shared through the FileProvider.
 */
object ReceiptImage {
    const val WIDTH = 1080
    const val HEIGHT = 1350
    private const val MARGIN = 84f
    private const val DIR = "receipts"

    /** The FileProvider authority, as declared in the manifest. */
    val AUTHORITY = "${BuildConfig.APPLICATION_ID}.files"

    fun render(context: Context, receipt: SwapReceipt): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val w = WIDTH.toFloat()
        val accent = if (receipt.paper) Violet else Mint
        val semibold = font(context, R.font.inter_semibold, Typeface.DEFAULT_BOLD)
        val bold = font(context, R.font.inter_bold, Typeface.DEFAULT_BOLD)
        val medium = font(context, R.font.inter_medium, Typeface.DEFAULT)

        // Opaque Obsidian with a soft accent glow from the top right.
        c.drawColor(Obsidian.toArgb())
        c.drawRect(0f, 0f, w, HEIGHT.toFloat(), Paint().apply {
            shader = RadialGradient(w * 0.92f, 0f, w * 0.95f, accent.copy(alpha = 0.22f).toArgb(), accent.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
        })
        c.drawRect(0f, HEIGHT * 0.55f, w, HEIGHT.toFloat(), Paint().apply {
            shader = LinearGradient(0f, HEIGHT * 0.55f, 0f, HEIGHT.toFloat(), 0, 0x55000000, Shader.TileMode.CLAMP)
        })

        // Wordmark and kind.
        c.drawText("Scouter", MARGIN, 168f, text(semibold, 72f, TextPrimary).apply { letterSpacing = -0.03f })
        val kind = text(medium, 28f, TextMuted).apply { letterSpacing = 0.18f; textAlign = Paint.Align.RIGHT }
        c.drawText("RECEIPT", w - MARGIN, 160f, kind)

        // Banner: paper is loud and violet; on chain is a quiet mint confirmation.
        val bannerTop = 220f
        val bannerH = if (receipt.paper) 120f else 92f
        val banner = RectF(MARGIN, bannerTop, w - MARGIN, bannerTop + bannerH)
        c.drawRoundRect(banner, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.copy(alpha = 0.16f).toArgb() })
        c.drawRoundRect(banner, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = accent.copy(alpha = 0.75f).toArgb() })
        val bannerText = if (receipt.paper) "PAPER FILL · simulated, no funds moved" else "SWAPPED ON SOLANA"
        val bannerPaint = text(bold, if (receipt.paper) 40f else 34f, if (receipt.paper) VioletText else Mint).apply {
            letterSpacing = 0.04f
            textAlign = Paint.Align.CENTER
        }
        fitWidth(bannerPaint, bannerText, banner.width() - 64f)
        c.drawText(bannerText, banner.centerX(), banner.centerY() - (bannerPaint.descent() + bannerPaint.ascent()) / 2, bannerPaint)

        // Token and the amount received.
        var y = bannerTop + bannerH + 130f
        val verb = if (receipt.paper) {
            if (receipt.side == Side.BUY) "Simulated buy" else "Simulated sell"
        } else if (receipt.side == Side.BUY) "Bought" else "Sold"
        c.drawText(verb, MARGIN, y, text(medium, 32f, TextMuted))
        y += 104f
        c.drawText("\$${receipt.token.symbol}", MARGIN, y, text(semibold, 104f, TextPrimary).apply { letterSpacing = -0.02f })
        y += 120f
        c.drawText(if (receipt.side == Side.BUY) "Got" else "Received", MARGIN, y, text(medium, 30f, TextMuted))
        y += 92f
        val got = "${amount(receipt.outAmount, receipt.output.decimals)} ${receipt.output.symbol}"
        val gotPaint = text(semibold, 76f, TextPrimary, tabular = true)
        fitWidth(gotPaint, got, w - MARGIN * 2)
        c.drawText(got, MARGIN, y, gotPaint)

        // Details.
        y += 64f
        c.drawRect(MARGIN, y, w - MARGIN, y + 2f, Paint().apply { color = Color.White.copy(alpha = 0.10f).toArgb() })
        y += 78f
        val rows = buildList {
            add("Paid" to "${amount(receipt.inAmount, receipt.input.decimals)} ${receipt.input.symbol}")
            add("Price" to "${formatUsd(receipt.fillPriceUsd)} / ${receipt.token.symbol}")
            add("Time" to time(receipt.timeMillis))
            receipt.signature?.let { add("Transaction" to it.shortAddress()) }
        }
        val label = text(medium, 32f, TextMuted)
        val value = text(medium, 34f, TextPrimary, tabular = true).apply { textAlign = Paint.Align.RIGHT }
        rows.forEach { (l, v) ->
            c.drawText(l, MARGIN, y, label)
            fitWidth(value, v, w - MARGIN * 2 - 260f)
            c.drawText(v, w - MARGIN, y, value)
            value.textSize = 34f
            y += 66f
        }

        // Footer: what's simulated, and the credits.
        val footer = text(medium, 26f, TextMuted).apply { textAlign = Paint.Align.CENTER }
        if (receipt.paper) {
            c.drawText("Simulated fill at a live Jupiter quote. Not a record of a trade.", w / 2, HEIGHT - 128f, text(medium, 28f, VioletText).apply { textAlign = Paint.Align.CENTER })
        }
        c.drawText("Data by CoinGecko API · Swap via Jupiter", w / 2, HEIGHT - 72f, footer)
        return bitmap
    }

    /** Renders [receipt] to `cache/receipts/`, deleting older receipts first. Call off the main thread. */
    fun write(context: Context, receipt: SwapReceipt): File {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        val name = "scouter-receipt-${receipt.id.filter(Char::isLetterOrDigit).take(12)}.png"
        dir.listFiles()?.filter { it.name != name }?.forEach { it.delete() }
        val file = File(dir, name)
        val bitmap = render(context, receipt)
        try {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, AUTHORITY, file)

    /** `ACTION_SEND image/png` with the share text, in a chooser that grants read access to [uri]. */
    fun shareIntent(uri: Uri, text: String): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("Scouter receipt", uri)
        return Intent.createChooser(send, "Share receipt")
    }

    private fun amount(baseUnits: String, decimals: Int): String =
        baseUnits.toBigIntegerOrNull()?.let { formatAmount(it.toUiAmount(decimals)) } ?: "—"

    /** UTC: unambiguous for whoever sees the shared image, and it doesn't reveal the sharer's region. */
    private fun time(millis: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(millis)) + " UTC"

    private fun font(context: Context, @FontRes id: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback

    private fun text(face: Typeface, size: Float, color: Color, tabular: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = size
        this.color = color.toArgb()
        if (tabular) fontFeatureSettings = "tnum"
    }

    /** Shrinks [paint] until [text] fits in [max] px. */
    private fun fitWidth(paint: Paint, text: String, max: Float) {
        while (paint.measureText(text) > max && paint.textSize > 18f) paint.textSize -= 2f
    }
}
