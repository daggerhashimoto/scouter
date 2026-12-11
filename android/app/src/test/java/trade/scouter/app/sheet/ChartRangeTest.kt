package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Test
import trade.scouter.app.data.Candle

class ChartRangeTest {
    private fun c(o: Double, h: Double, l: Double, cl: Double) = Candle(0, o, h, l, cl, 1.0)

    private fun assertRange(lo: Double, hi: Double, candles: List<Candle>) {
        val (gotLo, gotHi) = chartRange(candles)
        assertEquals(lo, gotLo, 1e-9)
        assertEquals(hi, gotHi, 1e-9)
    }

    @Test
    fun `a bad print does not set the range`() {
        // JUP monthly, June 2025: a $9,967 high among candles between about $0.16 and $1.85.
        val candles = listOf(
            c(1.29, 1.79, 1.07, 1.75),
            c(0.53, 9967.0, 0.33, 0.46),
            c(0.25, 0.26, 0.17, 0.19),
        )
        assertRange(0.17, 1.79, candles)
    }

    @Test
    fun `ordinary wicks are all in range`() {
        // Bodies span 1.0..1.2; the 1.5 high is 1.5 body ranges above them.
        assertRange(0.9, 1.5, listOf(c(1.0, 1.3, 0.9, 1.2), c(1.2, 1.5, 1.1, 1.1)))
    }

    @Test
    fun `a wick more than twice the body range beyond the bodies is clipped`() {
        assertRange(1.0, 1.2, listOf(c(1.0, 1.8, 1.0, 1.2)))
    }

    @Test
    fun `a single flat candle keeps its wicks`() {
        assertRange(0.9, 1.2, listOf(c(1.0, 1.2, 0.9, 1.0)))
    }

    @Test
    fun `a bad low print is clipped too`() {
        assertRange(0.99, 1.015, listOf(c(1.00, 1.01, 0.99, 1.00), c(1.00, 1.015, 0.000001, 1.01)))
    }
}
