package trade.scouter.app.sheet

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import trade.scouter.app.data.FairPrice
import org.junit.Test
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapTicket
import java.math.BigDecimal

class RefreshLogicTest {
    @Test
    fun `quote position uses the rounded value received and never colors stale data`() {
        for (spread in listOf(0.49, -0.49, 0.0, -0.0)) {
            val check = spotCheck(FairPrice(spreadBps = spread))
            assertEquals(SpotPosition.NEAR, check.position)
            assertEquals("Near spot", check.value)
        }
        val above = spotCheck(FairPrice(spreadBps = -0.5))
        assertEquals(SpotPosition.ABOVE, above.position)
        assertEquals("0.01% above", above.value)
        val below = spotCheck(FairPrice(spreadBps = 0.5))
        assertEquals(SpotPosition.BELOW, below.position)
        assertEquals("0.01% below", below.value)
        for (fair in listOf(null, FairPrice(spreadBps = -123.0, stale = true), FairPrice(spreadBps = Double.POSITIVE_INFINITY))) {
            val check = spotCheck(fair)
            assertEquals(SpotPosition.UNAVAILABLE, check.position)
            assertEquals("Unavailable", check.value)
            assertFalse(check.available)
        }
    }

    @Test
    fun `spot direction is about value received in either direction`() {
        assertEquals("0.50% below CoinGecko spot", spotCheck(FairPrice(spreadBps = 50.0)).text)
        assertEquals("0.50% above CoinGecko spot", spotCheck(FairPrice(spreadBps = -50.0)).text)
        assertEquals("Near CoinGecko spot", spotCheck(FairPrice(spreadBps = -0.49)).text)
        assertEquals("Near CoinGecko spot", spotCheck(FairPrice(spreadBps = 0.0)).text)
        assertFalse(spotCheck(FairPrice(spreadBps = 300.0)).warning)
        assertTrue(spotCheck(FairPrice(spreadBps = 300.0, warning = true)).warning)
        assertEquals("4.20% below CoinGecko spot. Review this quote.", spotCheck(FairPrice(spreadBps = 420.0)).text)
        for (missing in listOf(null, FairPrice(), FairPrice(spreadBps = Double.NaN), FairPrice(spreadBps = 123.0, stale = true))) {
            assertEquals("Reference price unavailable", spotCheck(missing).text)
        }
    }

    @Test
    fun `a new warning or missing reference requires review even at a better minimum`() {
        val base = ticket("100", "70")
        val confirmed = base.copy(order = base.order.copy(fairPrice = FairPrice(spreadBps = 50.0)))
        for (fair in listOf(null, FairPrice(spreadBps = 300.0, warning = true), FairPrice(spreadBps = 50.0, stale = true))) {
            val next = confirmed.copy(order = base.order.copy(otherAmountThreshold = "71", fairPrice = fair))
            assertFalse(refreshedIsNoWorse(confirmed, next))
        }
        assertFalse(refreshedIsNoWorse(confirmed, confirmed.copy(preparedFor = "changed")))
        assertFalse(refreshedIsNoWorse(confirmed, confirmed.copy(token = usdc)))
        assertFalse(refreshedIsNoWorse(confirmed, confirmed.copy(practice = true)))
    }

    private val sol = Asset("So11111111111111111111111111111111111111112", "SOL", 9)
    private val usdc = Asset("EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v", "USDC", 6)

    private fun ticket(inAmount: String, minOut: String?) = SwapTicket(
        Side.SELL, token = sol, input = sol, output = usdc, usd = BigDecimal.ONE, tokenPriceUsd = 59.0,
        order = SwapOrder(inAmount = inAmount, otherAmountThreshold = minOut),
    )

    @Test
    fun `fresh orders are signed as confirmed, stale or unstamped ones are re-fetched`() {
        assertFalse(needsRefresh(preparedAtMillis = 1_000, nowMillis = 1_000 + PREPARED_FRESH_MS))
        assertTrue(needsRefresh(preparedAtMillis = 1_000, nowMillis = 1_001 + PREPARED_FRESH_MS))
        assertTrue(needsRefresh(preparedAtMillis = null, nowMillis = 5))
    }

    @Test
    fun `a refreshed order is signed without asking only if its minimum is no worse`() {
        val confirmed = ticket("12000000", "700000")
        assertTrue(refreshedIsNoWorse(confirmed, ticket("12000000", "700000")))
        assertTrue(refreshedIsNoWorse(confirmed, ticket("12000000", "700001")))
        assertFalse(refreshedIsNoWorse(confirmed, ticket("12000000", "699999")))
        assertFalse(refreshedIsNoWorse(confirmed, ticket("12000001", "800000"))) // different input
        assertFalse(refreshedIsNoWorse(confirmed, ticket("12000000", null)))
    }
}
