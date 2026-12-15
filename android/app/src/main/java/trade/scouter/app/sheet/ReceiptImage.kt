package trade.scouter.app.sheet

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import trade.scouter.app.BuildConfig
import trade.scouter.app.R
import trade.scouter.app.data.replaceAtomically
import trade.scouter.app.swap.SwapReceipt

/**
 * The branded share image: 1080 × 1350 px (4:5), drawn on Canvas in the Obsidian Glass language.
 * Two compositions ([ReceiptStyle]): A, the hero card (default), and B, the ticket (debug pick).
 *
 * What it guarantees, in both: a paper fill carries the "PAPER FILL · SIMULATED" banner, a
 * SIMULATED tag on the hero amount line itself, a faint diagonal SIMULATED texture and violet
 * light only; a real swap says "Swapped on Solana" with its short signature and "Verify on
 * Solscan". The verdict chip is drawn whenever it was known, lit for COPYCAT, DANGER and CAUTION.
 * Never a wallet address, never a percentage, never a URL; the time is UTC.
 * Written to `cache/receipts/` (older receipts deleted) and shared through the FileProvider.
 */
object ReceiptImage {
    const val WIDTH = 1080
    const val HEIGHT = 1350
    private const val DIR = "receipts"
    private const val LOGO_TIMEOUT_MS = 1_500L
    private const val LOGO_PX = 256

    /** The format written, and the MIME type the share intent declares for it: always the pair. */
    private val FORMAT = Bitmap.CompressFormat.JPEG
    const val MIME = "image/jpeg"
    private const val EXTENSION = "jpg"
    private const val QUALITY = 94

    /** The FileProvider authority, as declared in the manifest. */
    val AUTHORITY = "${BuildConfig.APPLICATION_ID}.files"

    private const val LAB_PREFS = "receipt_lab"
    private const val LAB_STYLE = "style"

    /** The composition to share: A in release builds; debug builds read the Lab's pick. */
    fun style(context: Context): ReceiptStyle {
        if (!BuildConfig.DEBUG) return ReceiptStyle.HERO
        val saved = context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE).getString(LAB_STYLE, null)
        return ReceiptStyle.entries.firstOrNull { it.name == saved } ?: ReceiptStyle.HERO
    }

    /** Debug builds only (the Lab's switch); a no-op in release. */
    fun setDebugStyle(context: Context, style: ReceiptStyle) {
        if (!BuildConfig.DEBUG) return
        context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE).edit { putString(LAB_STYLE, style.name) }
    }

    fun render(context: Context, receipt: SwapReceipt, snapshot: ReceiptSnapshot?, logo: Bitmap?, style: ReceiptStyle): Bitmap {
        val bitmap = createBitmap(WIDTH, HEIGHT)
        val scene = ReceiptScene(
            receiptCopy(receipt), snapshot?.takeIf { it.receiptId == receipt.id }, logo, ReceiptFonts(context),
            wordmark = checkNotNull(context.getDrawable(R.drawable.scouter_lockup)),
            horizon = checkNotNull(context.getDrawable(R.drawable.scouter_horizon)).mutate(),
        )
        val canvas = Canvas(bitmap)
        when (style) {
            ReceiptStyle.HERO -> canvas.drawHeroCard(scene)
            ReceiptStyle.TICKET -> canvas.drawTicket(scene)
        }
        return bitmap
    }

    /**
     * The token logo as a software bitmap (Canvas can't draw a hardware one), or null after
     * [LOGO_TIMEOUT_MS] or on any failure: share never waits on a slow image host.
     */
    suspend fun loadLogo(context: Context, url: String?): Bitmap? {
        if (url == null) return null
        return withTimeoutOrNull(LOGO_TIMEOUT_MS) {
            try {
                val request = ImageRequest.Builder(context).data(url).size(LOGO_PX).allowHardware(false).build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }

    /** Keep recent shares readable while the receiving app opens them. Call off the main thread. */
    fun write(context: Context, receipt: SwapReceipt, snapshot: ReceiptSnapshot?, logo: Bitmap?, style: ReceiptStyle = style(context)): File {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        val name = "scouter-receipt-${receipt.id.filter(Char::isLetterOrDigit).take(12)}.$EXTENSION"
        val file = renderTo(context, File(dir, name), receipt, snapshot, logo, style)
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        dir.listFiles()?.forEach { if (it != file && it.lastModified() < cutoff) it.delete() }
        return file
    }

    /** Renders into [file] in the share format; [lossless] adds a PNG beside it (fixtures, for review). */
    fun renderTo(context: Context, file: File, receipt: SwapReceipt, snapshot: ReceiptSnapshot?, logo: Bitmap?, style: ReceiptStyle, lossless: Boolean = false): File {
        val bitmap = render(context, receipt, snapshot, logo, style)
        try {
            file.replaceAtomically { tmp ->
                if (!tmp.outputStream().use { bitmap.compress(FORMAT, QUALITY, it) }) throw IOException("Receipt encoding failed")
            }
            if (lossless) File(file.parentFile, file.nameWithoutExtension + ".png").replaceAtomically { tmp ->
                if (!tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }) throw IOException("PNG encoding failed")
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, AUTHORITY, file)

    /** `ACTION_SEND` of the image ([MIME], matching what [write] produces) with the share text, in a chooser that grants read access. */
    fun shareIntent(uri: Uri, text: String): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType(MIME)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("Scouter receipt", uri)
        return Intent.createChooser(send, "Share receipt").apply {
            if (!BuildConfig.HAS_SCANNER) {
                val ownReview = android.content.ComponentName(BuildConfig.APPLICATION_ID, "trade.scouter.app.scout.ScreenshotActivity")
                putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ownReview))
            }
        }
    }
}
