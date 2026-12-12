package trade.scouter.app.ui.spotted

import org.junit.Assert.assertEquals
import org.junit.Test
import trade.scouter.app.data.SpottedEntry

class SpottedOrderTest {
    @Test
    fun `largest move includes drops and preserves recent order for ties and missing prices`() {
        val entries = listOf("gain", "missing", "drop", "tie", "unpriced", "flat").map {
            SpottedEntry(mint = it, firstSeenMillis = 0L, firstPriceUsd = if (it == "unpriced") null else 10.0)
        }
        val prices = mapOf("gain" to 12.0, "drop" to 4.0, "tie" to 8.0, "unpriced" to 500.0, "flat" to 10.0)
        assertEquals(
            listOf("drop", "gain", "tie", "flat", "missing", "unpriced"),
            byLargestMove(entries, prices).map { it.mint },
        )
    }
}
