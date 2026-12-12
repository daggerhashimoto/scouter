package trade.scouter.app.ui.spotted

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.data.MAX_SPOTTED
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.data.TokenPrice

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SpottedPricesTest {
    @Test
    fun `full history runs seven requests in three waves`() = runTest {
        var active = 0
        var peak = 0
        var calls = 0
        val mints = List(MAX_SPOTTED) { it.toString() }
        val result = fetchSpottedPrices(mints, emptyMap()) { batch ->
            calls++
            active++
            peak = maxOf(peak, active)
            delay(100)
            active--
            PricesResponse(batch.associateWith { TokenPrice(usd = 1.0) })
        }
        assertEquals(7, calls)
        assertEquals(3, peak)
        assertEquals(300L, testScheduler.currentTime)
        assertEquals(mints.toSet(), result.usd.keys)
        assertFalse(result.failed)
    }

    @Test
    fun `failed batches retain visible rows, fresh null clears and other batches survive`() = runTest {
        val result = fetchSpottedPrices(
            List(31) { it.toString() },
            mapOf("0" to 2.0, "30" to 1.0, "gone" to 5.0),
        ) { batch ->
            if ("30" in batch) error("offline")
            PricesResponse(batch.associateWith { TokenPrice() } + ("1" to TokenPrice(4.0)), stale = true)
        }
        assertTrue(result.stale && result.failed)
        assertEquals(31, result.usd.size)
        assertEquals(null, result.usd["0"])
        assertEquals(4.0, result.usd["1"])
        assertEquals(1.0, result.usd["30"])
        assertFalse(result.usd.containsKey("gone"))
    }

    @Test(expected = CancellationException::class)
    fun `cancellation is never a partial success`() = runTest {
        fetchSpottedPrices(listOf("0"), emptyMap()) { throw CancellationException("stop") }
    }
}
