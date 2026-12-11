package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeframesTest {

    @Test
    fun `labels keep minutes and hours lower case, day and up upper case`() {
        assertEquals(
            listOf("15m", "1h", "4h", "1D", "1W", "1M"),
            listOf("15m", "1h", "4h", "1d", "1w", "1mo").map(Timeframes::label),
        )
        assertEquals("5m", Timeframes.label("5m"))
        assertEquals("3d", Timeframes.label("3d")) // an unknown code shows as sent
    }

    @Test
    fun `tabs follow the Worker's list, or the four defaults without one`() {
        assertEquals(Timeframes.DEFAULT, Timeframes.tabs(null))
        assertEquals(Timeframes.DEFAULT, Timeframes.tabs(emptyList()))
        assertEquals(listOf("15m", "1h", "4h", "1d", "1w"), Timeframes.tabs(listOf("15m", "1h", "4h", "1d", "1w")))
        assertEquals(listOf("15m", "1h", "4h", "1d", "1mo"), Timeframes.tabs(listOf("15m", "1h", "4h", "1d", "3d", "1mo")))
    }

    @Test
    fun `a timeframe the new token lacks falls back to 1d`() {
        val young = listOf("15m", "1h", "4h", "1d")
        val old = young + listOf("1w", "1mo")
        assertEquals("1mo", Timeframes.effective("1mo", old))
        assertEquals("1d", Timeframes.effective("1mo", young))
        assertEquals("1d", Timeframes.effective("1w", young + "1mo"))
        assertEquals("4h", Timeframes.effective("4h", young))
        // older Worker: no list, the defaults apply
        assertEquals("1h", Timeframes.effective("1h", null))
        assertEquals("1d", Timeframes.effective("1w", null))
    }
}
