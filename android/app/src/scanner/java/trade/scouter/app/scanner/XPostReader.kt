package trade.scouter.app.scanner

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import androidx.annotation.RequiresApi
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

private val worker = Dispatchers.Default.asExecutor()
private val readerLock = Any()
private var cachedReader: TextRecognizer? = null

private fun acquireReader(): TextRecognizer? = synchronized(readerLock) {
    cachedReader ?: try {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also { cachedReader = it }
    } catch (_: Throwable) {
        null
    }
}

/** Releases the shared ML Kit native recognizer when scanning stops or the service destroys. */
internal fun closeXPostReader() {
    val old = synchronized(readerLock) {
        cachedReader.also { cachedReader = null }
    }
    runCatching { old?.close() }
}

/** Called on the service thread. Never fall back to capturing the entire display. */
@RequiresApi(34)
internal fun readXPost(
    service: AccessibilityService,
    region: PostRegion,
    cancelled: () -> Boolean,
    stillCurrent: () -> Boolean,
    done: (List<Detected.Cashtag>) -> Unit,
) {
    val main = service.mainExecutor
    val callback = object : AccessibilityService.TakeScreenshotCallback {
        override fun onFailure(errorCode: Int) = done(emptyList())

        override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
            val buffer = screenshot.hardwareBuffer
            if (!stillCurrent() || buffer.width != region.width || buffer.height != region.height) {
                buffer.close()
                done(emptyList())
                return
            }
            worker.execute {
                val crop = try {
                    buffer.use {
                        if (cancelled()) return@use null
                        val source = Bitmap.wrapHardwareBuffer(it, screenshot.colorSpace) ?: return@use null
                        try {
                            cropPost(source, region)
                        } finally {
                            source.recycle()
                        }
                    }
                } catch (_: Throwable) {
                    null
                }
                if (crop == null) {
                    main.execute { done(emptyList()) }
                } else {
                    recognizePost(crop, cancelled) { tags -> main.execute { done(tags) } }
                }
            }
        }
    }
    try {
        service.takeScreenshotOfWindow(region.windowId, main, callback)
    } catch (_: RuntimeException) {
        // A disappearing window or unavailable capability leaves normal text scanning intact.
        done(emptyList())
    }
}

/** ML Kit requires at least 32x32 pixels for reliable text recognition. */
private const val MIN_CROP_PX = 32

internal fun cropPost(source: Bitmap, area: PostRegion): Bitmap? {
    if (source.width != area.width || source.height != area.height) return null
    val w = area.right - area.left
    val h = area.bottom - area.top
    if (w < MIN_CROP_PX || h < MIN_CROP_PX) return null
    val crop = Bitmap.createBitmap(source, area.left, area.top, w, h)
    return try {
        crop.copy(Bitmap.Config.ARGB_8888, false)
    } finally {
        if (crop !== source) crop.recycle()
    }
}

/** Takes ownership of the crop. Only matched cashtags leave the recognition callback. */
internal fun recognizePost(crop: Bitmap, cancelled: () -> Boolean = { false }, done: (List<Detected.Cashtag>) -> Unit) {
    if (cancelled()) {
        crop.recycle()
        return done(emptyList())
    }
    val reader = acquireReader() ?: run {
        crop.recycle()
        return done(emptyList())
    }
    try {
        reader.process(InputImage.fromBitmap(crop, 0)).addOnCompleteListener(worker) { task ->
            val tags = try {
                if (task.isSuccessful && !cancelled()) postCashtags(task.result.text) else emptyList()
            } catch (_: Throwable) {
                emptyList()
            } finally {
                crop.recycle()
            }
            done(tags)
        }
    } catch (_: Throwable) {
        crop.recycle()
        done(emptyList())
    }
}
