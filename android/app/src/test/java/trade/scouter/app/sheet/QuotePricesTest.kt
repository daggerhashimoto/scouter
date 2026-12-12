package trade.scouter.app.sheet

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.data.TokenPrice
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.USDC_MINT

class QuotePricesTest {
    @Test
    fun `startup, rapid changes and a cancelled waiter share one price request`() = runTest {
        var calls = 0
        var now = 0L
        val prices = QuotePrices(this, { now }, { mints ->
            calls++
            delay(100)
            PricesResponse(mints.associateWith { TokenPrice(1.0) })
        }, {}, { throw it })
        prices.prefetch()
        val first = async { prices.get(SOL_MINT) }
        delay(10)
        first.cancel()
        assertEquals(1.0, prices.get(USDC_MINT))
        assertEquals(1.0, prices.get(SOL_MINT))
        assertEquals(1, calls)
        now += PRICE_TTL_MS
        assertNull(prices.price(SOL_MINT))
        assertEquals(1.0, prices.get(SOL_MINT))
        assertEquals(2, calls)
    }

    @Test
    fun `stale responses and failures never extend the price lifetime`() = runTest {
        var now = 0L
        var count = 0
        val prices = QuotePrices(this, { now }, {
            if (++count == 3) error("offline")
            PricesResponse(mapOf(SOL_MINT to TokenPrice(1.0)), stale = count == 2)
        }, {}, {})
        assertEquals(1.0, prices.get(SOL_MINT))
        now += PRICE_TTL_MS
        assertNull(prices.get(SOL_MINT))
        assertNull(prices.get(SOL_MINT))
        assertEquals(1.0, prices.get(SOL_MINT))
        assertEquals(4, count)
    }
}
