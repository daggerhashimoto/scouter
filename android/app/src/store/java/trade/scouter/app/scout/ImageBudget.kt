package trade.scouter.app.scout

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

// Keep a full Seeker capture sharp, but cap allocations for long screenshots and untrusted shares.
private const val MAX_PIXELS = 4 * 1024 * 1024
private const val MAX_EDGE = 4096
private const val MAX_BYTES = 12 * 1024 * 1024

internal fun imageSample(width: Int, height: Int): Int {
    require(width in 1..32768 && height in 1..32768)
    var sample = 1
    while (true) {
        val w = (width + sample - 1) / sample
        val h = (height + sample - 1) / sample
        if (w <= MAX_EDGE && h <= MAX_EDGE && w * h <= MAX_PIXELS) return sample
        sample *= 2
    }
}

/** Enforce the limit on bytes read, including when the provider returns a pipe of unknown length. */
internal fun InputStream.readImageBytes(limit: Int = MAX_BYTES): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, limit - result.size() + 1))
        if (count == -1) break
        if (count == 0 || result.size() + count > limit) throw IOException("Invalid image size")
        result.write(buffer, 0, count)
    }
    if (result.size() == 0) throw IOException("Empty image")
    return result.toByteArray()
}
