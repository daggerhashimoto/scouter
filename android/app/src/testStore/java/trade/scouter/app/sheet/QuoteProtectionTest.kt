package trade.scouter.app.sheet

import org.junit.Assert.*
import org.junit.Test
import trade.scouter.app.data.FairPrice
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapTicket
import java.math.BigDecimal

class QuoteProtectionTest {
    private fun ticket(impact: Double?, fair: FairPrice? = null) = SwapTicket(
        Side.BUY, QuoteAsset.USDC.asset, QuoteAsset.SOL.asset, QuoteAsset.USDC.asset, BigDecimal.TEN, null,
        SwapOrder(inAmount = "100", outAmount = "100", otherAmountThreshold = "99", priceImpact = impact, fairPrice = fair),
    )

    @Test fun extremeUnpricedQuotesAreReadableButCannotAdvance() {
        for (impact in listOf(-100.0, 100.0, -10.0, 10.0)) {
            val order = ticket(impact)
            val state = SwapUiState(ticket = order)
            assertSame(order, state.ticket)
            assertNull(state.actionableTicket)
            assertNull(SwapUiState(ticket = ticket(impact, FairPrice(spreadBps = 0.0, stale = true))).actionableTicket)
            assertFalse(refreshedIsNoWorse(ticket(0.0), order))
        }
        assertNotNull(SwapUiState(ticket = ticket(-9.99)).actionableTicket)
        assertNotNull(SwapUiState(ticket = ticket(-10.0, FairPrice(spreadBps = 10.0))).actionableTicket)
        assertNotNull(SwapUiState(ticket = ticket(null)).actionableTicket)
    }

    @Test fun refreshedWarningsCannotSilentlyReplaceAnApprovedQuote() {
        val normal = ticket(0.1)
        for (value in listOf(-3.01, 3.01, -99.0, 100.0)) assertFalse(refreshedIsNoWorse(normal, ticket(value)))
        assertTrue(refreshedIsNoWorse(normal, ticket(3.0)))
        assertFalse(refreshedIsNoWorse(normal, ticket(null)))
    }

    @Test fun noNegativeZeroAndUnavailableValuesRemainUnavailable() {
        assertEquals("0.00%", impactText(-0.001))
        assertEquals("0.00%", impactText(-0.0))
        assertEquals("−0.01%", impactText(-0.01))
        assertEquals("—", impactText(Double.NaN))
    }
}
