package trade.scouter.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted

class SignedPercentTest {
    @Test
    fun `signs use a true minus and a plus`() {
        assertEquals("+2.59%", signedPercent(2.594))
        assertEquals("−0.87%", signedPercent(-0.87))
    }

    @Test
    fun `a change that rounds to zero is flat and muted`() {
        assertEquals("+0.00%", signedPercent(-0.004))
        assertEquals("+0.00%", signedPercent(0.0))
        assertEquals(TextMuted, changeTint(-0.004))
    }

    @Test
    fun `tint follows the shown direction`() {
        assertEquals(Mint, changeTint(0.01))
        assertEquals(Crimson, changeTint(-0.01))
        assertEquals(TextMuted, changeTint(null))
        assertEquals("—", signedPercent(Double.NaN))
    }

    @Test
    fun `sheet percent formatting matches ScreenKit for flat and non-finite values`() {
        assertEquals("+0.00%", trade.scouter.app.sheet.signedPercent(-0.004))
        assertEquals("—", trade.scouter.app.sheet.signedPercent(Double.NaN))
        assertEquals(TextMuted, trade.scouter.app.sheet.changeColor(-0.004))
        assertEquals(TextMuted, trade.scouter.app.sheet.changeColor(Double.NaN))
        assertEquals(TextMuted, trade.scouter.app.sheet.changeColor(Double.POSITIVE_INFINITY))
    }
}
