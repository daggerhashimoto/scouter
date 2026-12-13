package trade.scouter.app.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException

/**
 * A sibling rename publishes the whole file after fsyncing data to disk so a power loss
 * never leaves a 0-byte or truncated history file.
 */
internal inline fun File.replaceAtomically(write: (File) -> Unit) {
    val parent = absoluteFile.parentFile
    if (parent != null && !parent.exists()) parent.mkdirs()
    val temp = File.createTempFile("scouter-", ".tmp", parent)
    try {
        write(temp)
        FileOutputStream(temp, true).use { it.fd.sync() }
        if (!temp.renameTo(this)) throw IOException("Could not publish file")
    } finally {
        temp.delete()
    }
}

/** A new or malformed log starts empty. Storage errors must abort any read-modify-write. */
internal fun <T> File.readHistory(serializer: KSerializer<List<T>>): List<T> {
    val text = try {
        Files.readAllBytes(toPath()).toString(Charsets.UTF_8)
    } catch (_: NoSuchFileException) {
        return emptyList()
    }
    return try {
        ScouterJson.decodeFromString(serializer, text)
    } catch (_: SerializationException) {
        emptyList()
    }
}
