package trade.scouter.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CandleListTest {
    @Test
    fun `chart reuses conversions until a new payload arrives`() {
        val hud = TokenHud("mint", candles = listOf(listOf(1.0, 2.0, 3.0, 1.0, 2.0), listOf(2.0)))
        assertEquals(1, hud.candleList.size)
        assertSame(hud.candleList, hud.candleList)
        assertEquals(emptyList<Candle>(), hud.copy(candles = emptyList()).candleList)
    }
}
