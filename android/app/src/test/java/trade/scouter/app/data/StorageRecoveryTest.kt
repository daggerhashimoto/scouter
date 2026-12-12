package trade.scouter.app.data

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StorageRecoveryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `a partial write leaves the last history intact and cleans up`() {
        val file = tmp.newFile("history.json").apply { writeText("saved") }
        val failure = runCatching {
            file.replaceAtomically {
                it.writeText("partial")
                throw IOException("disk full")
            }
        }
        assertTrue(failure.exceptionOrNull() is IOException)
        assertEquals("saved", file.readText())
        assertEquals(listOf(file), tmp.root.listFiles()!!.toList())
    }

    @Test
    fun `duplicate history rows keep the most recent item and cannot collide in the list`() = runTest {
        val file = tmp.newFile("spotted.json")
        file.writeText("""[
            {"mint":"a","firstSeenMillis":10},
            {"mint":"","firstSeenMillis":22},
            {"mint":"a","firstSeenMillis":30}
        ]""")
        val entries = SpottedStore(file, StandardTestDispatcher(testScheduler)).load()
        assertEquals(30L, entries.single().firstSeenMillis)
    }

    @Test
    fun `an unreadable log is retried and never marked loaded`() = runTest {
        val path = tmp.newFolder("spotted.json")
        val store = SpottedStore(path, StandardTestDispatcher(testScheduler))
        assertTrue(runCatching { store.load() }.exceptionOrNull() is IOException)
        assertTrue(path.delete())
        path.writeText("""[{"mint":"a","firstSeenMillis":123}]""")
        assertEquals("a", store.load().single().mint)
    }

    @Test
    fun `preferences back off across transient errors and recover without a new observer`() = runTest {
        var tries = 0
        val observed = flow {
            if (++tries < 3) throw IOException("temporarily unavailable")
            emit(true)
        }.retrySettingsReads(false).toList()
        assertEquals(listOf(false, true), observed)
        assertEquals(3000L, testScheduler.currentTime)
    }
}
