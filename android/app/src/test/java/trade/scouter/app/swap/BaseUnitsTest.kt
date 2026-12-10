package trade.scouter.app.swap

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

class BaseUnitsTest {

    @Test
    fun `converts SOL to lamports`() {
        assertEquals(BigInteger.valueOf(12_000_000), BigDecimal("0.012").toBaseUnits(9))
        assertEquals(BigInteger.valueOf(1_000_000_000), BigDecimal("1").toBaseUnits(9))
    }

    @Test
    fun `converts USDC to atoms`() {
        assertEquals(BigInteger.valueOf(25_000_000), BigDecimal("25").toBaseUnits(6))
        assertEquals(BigInteger.valueOf(1), BigDecimal("0.000001").toBaseUnits(6))
    }

    @Test
    fun `rounds excess precision down`() {
        assertEquals(BigInteger.ZERO, BigDecimal("0.0000009").toBaseUnits(6))
        assertEquals(BigInteger.valueOf(1_999_999), BigDecimal("1.9999999").toBaseUnits(6))
    }

    @Test
    fun `zero decimals and zero amount`() {
        assertEquals(BigInteger.valueOf(42), BigDecimal("42.9").toBaseUnits(0))
        assertEquals(BigInteger.ZERO, BigDecimal.ZERO.toBaseUnits(9))
    }

    @Test
    fun `handles amounts beyond Long range`() {
        val huge = BigDecimal("18446744073709.551615") // u64 max with 6 decimals
        assertEquals(BigInteger("18446744073709551615"), huge.toBaseUnits(6))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects negative amounts`() {
        BigDecimal("-1").toBaseUnits(9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects negative decimals`() {
        BigDecimal.ONE.toBaseUnits(-1)
    }

    @Test
    fun `converts base units back to plain UI strings`() {
        assertEquals("0.012", BigInteger.valueOf(12_000_000).toUiAmount(9).toPlainString())
        assertEquals("10", BigInteger.valueOf(10_000_000).toUiAmount(6).toPlainString())
        assertEquals("0", BigInteger.ZERO.toUiAmount(9).toPlainString())
        assertEquals("0.000001", BigInteger.ONE.toUiAmount(6).toPlainString())
    }

    @Test
    fun `round trips`() {
        listOf("0.5", "123.456789", "1000000").forEach { ui ->
            assertEquals(ui, BigDecimal(ui).toBaseUnits(9).toUiAmount(9).toPlainString())
        }
    }
}
