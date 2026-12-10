package trade.scouter.app.sheet

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapTicket
import java.math.BigDecimal

class RefreshLogicTest {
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
