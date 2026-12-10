package trade.scouter.app.swap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

class MaxSwapTest {

    private val jup = Asset("JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", "JUP", 6)
    private val bonk = Asset("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", "Bonk", 5)
    private val sol = QuoteAsset.SOL.asset

    @Test
    fun `balances convert to exact base units from the float amount`() {
        // The values from worker/API.md: no USD round trip, no dust.
        assertEquals(BigInteger.valueOf(201_464_325_257_765), balanceToBaseUnits(201464325.257765, 6))
        assertEquals(BigInteger.valueOf(1_018_536_793), balanceToBaseUnits(1.018536793, 9))
        assertEquals(BigInteger.valueOf(76_421), balanceToBaseUnits(0.76421, 5))
        assertEquals(BigInteger.valueOf(110_210), balanceToBaseUnits(0.11021, 6))
        assertEquals(BigInteger.ONE, balanceToBaseUnits(0.000001, 6))
        // Float noise (0.30000000000000004) still lands on the unit.
        assertEquals(BigInteger.valueOf(30), balanceToBaseUnits(0.1 + 0.2, 2))
    }

    @Test
    fun `zero, missing and invalid balances have no base units`() {
        assertNull(balanceToBaseUnits(0.0, 6))
        assertNull(balanceToBaseUnits(null, 6))
        assertNull(balanceToBaseUnits(1.0, null))
        assertNull(balanceToBaseUnits(-1.0, 6))
        assertNull(balanceToBaseUnits(Double.NaN, 6))
        assertNull(balanceToBaseUnits(Double.POSITIVE_INFINITY, 6))
        // Below one base unit: nothing to spend.
        assertNull(balanceToBaseUnits(0.0000001, 6))
    }

    @Test
    fun `huge balances undershoot instead of overshooting the wallet`() {
        // 10 billion tokens at 6 decimals is 1e16 base units, past what a float holds exactly.
        val units = checkNotNull(balanceToBaseUnits(1e10, 6))
        val whole = BigInteger.TEN.pow(16)
        assertTrue(units < whole)
        assertTrue(units > whole - BigInteger.valueOf(20))
    }

    @Test
    fun `buy with SOL keeps the 0,01 SOL reserve`() {
        assertEquals(BigInteger.valueOf(10_000_000), SOL_FEE_RESERVE_LAMPORTS)
        val leg = checkNotNull(planMaxSwap(Side.BUY, bonk, QuoteAsset.SOL, 1.018536793))
        assertEquals(sol, leg.input)
        assertEquals(bonk, leg.output)
        assertEquals(BigInteger.valueOf(1_008_536_793), leg.amount)
        // Just above the reserve: the few lamports over it.
        assertEquals(BigInteger.valueOf(100), maxSpendUnits(sol, 0.0100001))
    }

    @Test
    fun `no MAX when the SOL balance is at or under the reserve`() {
        assertNull(planMaxSwap(Side.BUY, bonk, QuoteAsset.SOL, 0.01))
        assertNull(planMaxSwap(Side.BUY, bonk, QuoteAsset.SOL, 0.005))
        assertNull(planMaxSwap(Side.BUY, bonk, QuoteAsset.SOL, 0.000000001))
        assertNull(planMaxSwap(Side.BUY, bonk, QuoteAsset.SOL, 0.0))
    }

    @Test
    fun `buy with USDC spends the full balance`() {
        val leg = checkNotNull(planMaxSwap(Side.BUY, jup, QuoteAsset.USDC, 0.11021))
        assertEquals(QuoteAsset.USDC.asset, leg.input)
        assertEquals(BigInteger.valueOf(110_210), leg.amount)
        assertNull(planMaxSwap(Side.BUY, jup, QuoteAsset.USDC, null))
    }

    @Test
    fun `sell spends the whole token balance in the token's decimals`() {
        val leg = checkNotNull(planMaxSwap(Side.SELL, jup, QuoteAsset.USDC, 201464325.257765))
        assertEquals(jup, leg.input)
        assertEquals(QuoteAsset.USDC.asset, leg.output)
        assertEquals(BigInteger.valueOf(201_464_325_257_765), leg.amount)
        // Decimals come from the token payload's asset: 5 for Bonk.
        assertEquals(BigInteger.valueOf(76_421), planMaxSwap(Side.SELL, bonk, QuoteAsset.SOL, 0.76421)?.amount)
    }

    @Test
    fun `selling SOL itself keeps the reserve too`() {
        val leg = checkNotNull(planMaxSwap(Side.SELL, sol, QuoteAsset.USDC, 1.018536793))
        assertEquals(sol, leg.input)
        assertEquals(BigInteger.valueOf(1_008_536_793), leg.amount)
    }

    @Test
    fun `MAX never swaps an asset into itself`() {
        assertNull(planMaxSwap(Side.BUY, sol, QuoteAsset.SOL, 5.0))
    }

    @Test
    fun `spend asset is the quote on a buy and the token on a sell`() {
        assertEquals(sol, spendAsset(Side.BUY, jup, QuoteAsset.SOL))
        assertEquals(jup, spendAsset(Side.SELL, jup, QuoteAsset.SOL))
    }

    @Test
    fun `a MAX ticket carries the input's estimated USD value`() {
        val leg = SwapLeg(sol, bonk, BigInteger.valueOf(1_008_536_793))
        assertEquals(BigDecimal("59.35"), legUsdEstimate(leg, 58.8484041808))
        assertEquals(BigDecimal.ZERO, legUsdEstimate(leg, null))
    }
}
