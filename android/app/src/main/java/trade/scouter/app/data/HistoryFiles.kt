package trade.scouter.app.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException

/** A sibling rename publishes the whole file. Never truncate the last good copy on failure. */
internal inline fun File.replaceAtomically(write: (File) -> Unit) {
    val temp = File.createTempFile("scouter-", ".tmp", absoluteFile.parentFile)
    try {
        write(temp)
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
