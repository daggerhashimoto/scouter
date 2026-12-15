package trade.scouter.app.sheet

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import trade.scouter.app.data.ScouterJson
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.recordSighting

class CheckOriginTest {
    private fun entry(source: String) = checkNotNull(spottedSighting("mint", source, TokenHud("mint"), null, 500))

    @Test fun keepOnlyTheFirstMethodAndRoundTripWithoutRawInput() {
        val captions = mapOf(
            "selection" to "Selected text", "screenshot" to "Screenshot", "share" to "Shared text",
            "clipboard" to "Quick Scout", "search" to "Search",
        )
        for ((key, label) in captions) {
            val first = entry(key)
            val next = recordSighting(listOf(first), entry("sandbox"))
            val repeated = recordSighting(next, entry("search").copy(firstSeenMillis = 600))
            val reloaded = ScouterJson.decodeFromString<SpottedEntry>(ScouterJson.encodeToString(repeated.single()))
            assertEquals(label, reloaded.method?.label)
            assertEquals(2, reloaded.count)
            assertEquals(500L, reloaded.firstSeenMillis)
        }
        val unknown = "https://x.com/person/1234"
        assertFalse(ScouterJson.encodeToString(entry(unknown)).contains(unknown))
    }

    @Test fun sampleDoesNotClaimItCameFromTheUsersMessages() {
        assertEquals("Sample address", suppliedLabel(SheetRequest.SOURCE_SANDBOX))
        assertEquals("From screenshot", suppliedLabel(SheetRequest.SOURCE_SCREENSHOT))
        assertEquals("Shared address", suppliedLabel(SheetRequest.SOURCE_SHARE))
    }

    @Test fun olderShareHasNoGuessedMethod() {
        val older = ScouterJson.decodeFromString<SpottedEntry>("""{"mint":"mint","firstSeenMillis":1,"source":"share"}""")
        assertNull(older.method)
        assertNull(recordSighting(listOf(older), entry("screenshot")).single().method)
        assertNull(spottedSighting("mint", "spotted", TokenHud("mint"), null, 1))
    }
}
