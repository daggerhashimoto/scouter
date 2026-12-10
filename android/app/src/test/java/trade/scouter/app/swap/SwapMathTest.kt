package trade.scouter.app.swap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

class SwapMathTest {

    private val tslax = Asset("XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB", "TSLAx", 8)

    @Test
    fun `presets are 1, 5, 10 and 25 dollars`() {
        assertEquals(listOf("1", "5", "10", "25"), PRESETS_USD.map { it.toPlainString() })
    }

    @Test
    fun `preset USD converts to lamports at the SOL price`() {
        assertEquals(BigInteger.valueOf(100_000_000), usdToBaseUnits(BigDecimal("5"), 50.0, 9))
        assertEquals(BigInteger.valueOf(500_000_000), usdToBaseUnits(BigDecimal("25"), 50.0, 9))
        // Live price from the prices fixture: $1 → 0.016901859 SOL, rounded down.
        assertEquals(BigInteger.valueOf(16_901_859), usdToBaseUnits(BigDecimal.ONE, 59.165088206783494, 9))
    }

    @Test
    fun `preset USD converts to USDC atoms`() {
        assertEquals(BigInteger.valueOf(10_000_000), usdToBaseUnits(BigDecimal.TEN, 1.0, 6))
        assertEquals(BigInteger.valueOf(999_421), usdToBaseUnits(BigDecimal.ONE, 1.0005791859507378, 6))
    }

    @Test
    fun `sub-cent token prices stay exact`() {
        assertEquals(BigInteger.valueOf(56_383_994_783_984), usdToBaseUnits(BigDecimal.ONE, 1.773552945e-8, 6))
    }

    @Test
    fun `missing or bad inputs give null`() {
        assertNull(usdToBaseUnits(BigDecimal.ONE, null, 9))
        assertNull(usdToBaseUnits(BigDecimal.ONE, 0.0, 9))
        assertNull(usdToBaseUnits(BigDecimal.ONE, Double.NaN, 9))
        assertNull(usdToBaseUnits(BigDecimal.ONE, 50.0, null))
        assertNull(usdToBaseUnits(BigDecimal.ZERO, 50.0, 9))
        assertNull(usdToBaseUnits(BigDecimal("0.000001"), 1_000_000.0, 0)) // rounds to 0 units
    }

    @Test
    fun `buy pays with the quote asset`() {
        val leg = planSwap(Side.BUY, tslax, 345.5, QuoteAsset.SOL, 50.0, BigDecimal("5"))!!
        assertEquals(SOL_MINT, leg.input.mint)
        assertEquals(tslax, leg.output)
        assertEquals(BigInteger.valueOf(100_000_000), leg.amount)
    }

    @Test
    fun `sell converts USD with the token price and decimals`() {
        val leg = planSwap(Side.SELL, tslax, 345.5480592692, QuoteAsset.USDC, 1.0, BigDecimal.TEN)!!
        assertEquals(tslax, leg.input)
        assertEquals(USDC_MINT, leg.output.mint)
        assertEquals(BigInteger.valueOf(2_893_953), leg.amount)
    }

    @Test
    fun `no plan without a price or for the quote asset itself`() {
        assertNull(planSwap(Side.SELL, tslax, null, QuoteAsset.SOL, 50.0, BigDecimal.ONE))
        assertNull(planSwap(Side.BUY, tslax, 345.5, QuoteAsset.SOL, null, BigDecimal.ONE))
        assertNull(planSwap(Side.BUY, QuoteAsset.SOL.asset, 50.0, QuoteAsset.SOL, 50.0, BigDecimal.ONE))
    }

    @Test
    fun `custom amounts parse within limits`() {
        assertEquals(BigDecimal("12.50"), parseUsd(" \$12.50 "))
        assertEquals(BigDecimal("1000"), parseUsd("1,000"))
        assertNull(parseUsd(""))
        assertNull(parseUsd("abc"))
        assertNull(parseUsd("0"))
        assertNull(parseUsd("-5"))
        assertNull(parseUsd("10001"))
    }
}
