package trade.scouter.app.sheet

import org.junit.Assert.assertEquals
import org.junit.Test
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.IrisMint
import java.math.BigInteger

class SwapPresentationTest {
    @Test
    fun `approval preserves individual lamports and distinguishes missing amounts from zero`() {
        val sol = QuoteAsset.SOL.asset
        assertEquals("1,000.000000001 SOL", orderAmountText(BigInteger("1000000000001"), sol))
        assertEquals("1,000 SOL", orderAmountText(BigInteger("1000000000000"), sol))
        assertEquals("0.000000001 SOL", orderAmountText(BigInteger.ONE, sol))
        assertEquals("0 SOL", orderAmountText(BigInteger.ZERO, sol))
        assertEquals("—", orderAmountText(null, sol))
    }

    @Test
    fun `flagged tokens retain the trade sheet warning colour at confirmation`() {
        assertEquals(Coral, swapActionAccent(BadgeKind.COPYCAT_DANGER))
        assertEquals(Coral, swapActionAccent(BadgeKind.DANGER))
        assertEquals(Amber, swapActionAccent(BadgeKind.CAUTION))
        assertEquals(Amber, swapActionAccent(BadgeKind.COPYCAT))
        assertEquals(IrisMint, swapActionAccent(BadgeKind.VERIFIED))
    }
}
