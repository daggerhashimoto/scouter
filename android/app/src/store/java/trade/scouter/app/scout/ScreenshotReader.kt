package trade.scouter.app.scout

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.query
import android.net.Uri
import android.os.Build
import android.os.Process
import androidx.core.content.IntentCompat
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit

/** Only a single content URI is accepted. In particular, ignore any caption and internal sheet extras. */
internal fun singleSharedImage(intent: Intent): Uri? {
    if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) return null
    return try {
        val clip = intent.clipData
        if (clip != null && clip.itemCount != 1) return null
        val item = clip?.getItemAt(0)?.uri
        val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        if (intent.hasExtra(Intent.EXTRA_STREAM) && stream == null) return null
        if (item != null && stream != null && item != stream) return null
        (item ?: stream)?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT && !it.authority.isNullOrBlank() }
    } catch (_: RuntimeException) {
        null
    }
}

internal fun hasImageGrant(context: Context, uri: Uri): Boolean =
    context.checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION) ==
        PackageManager.PERMISSION_GRANTED

/** Decode in software for ML Kit. ImageDecoder also handles EXIF orientation. */
internal fun decodeScreenshot(bytes: ByteArray): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val size = info.size
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(imageSample(size.width, size.height))
        }
    }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    options.inSampleSize = imageSample(options.outWidth, options.outHeight)
    options.inJustDecodeBounds = false
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
    val exif = ExifInterface(ByteArrayInputStream(bytes))
    val transform = Matrix().apply {
        if (exif.isFlipped) postScale(-1f, 1f)
        postRotate(exif.rotationDegrees.toFloat())
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
}

/** Worker thread only. Never persist or log the screenshot, its URI or the recognized text. */
internal fun recognizeTokens(bitmap: Bitmap): CaptureState.Review {
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    return try {
        val task = recognizer.process(InputImage.fromBitmap(bitmap, 0))
        val result = Tasks.await(task, 20, TimeUnit.SECONDS)
        val lines = result.textBlocks.flatMap { it.lines }.sortedBy { it.boundingBox?.top ?: 0 }
        val matches = scanLines(lines.map { it.text })
        // Keep only the first matching geometry. A whole line is a better fallback than an invented box.
        val bounds = buildMap {
            for (token in matches.tokens) {
                val line = lines[matches.lines.getValue(token.key)]
                val element = line.elements.firstOrNull {
                    when (token) {
                        is Detected.Mint -> it.text.contains(token.address)
                        is Detected.Cashtag -> it.text.trim { c -> !c.isLetterOrDigit() && c != '$' }
                            .equals(token.query, ignoreCase = true)
                    }
                }
                val box = element?.boundingBox ?: line.boundingBox ?: continue
                val clipped = Rect(box)
                if (clipped.intersect(0, 0, bitmap.width, bitmap.height)) put(token.key, clipped)
            }
        }
        CaptureState.Review(bitmap, matches.tokens, bounds, matches.unreadableAddress, matches.limited)
    } finally {
        recognizer.close()
    }
}
