package trade.scouter.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Screen readers get the plain value of a subscript-zero price. */
class SpokenPriceTest {

    @Test
    fun `plain value of tiny prices`() {
        assertEquals("$0.00000001774", hudPricePlain(0.00000001774))
        assertEquals("$0.000001872", hudPricePlain(0.0000018724))
        assertEquals("$0.0001", hudPricePlain(0.0001))
    }

    @Test
    fun `plain value of ordinary prices and gaps`() {
        assertEquals("$0.002652", hudPricePlain(0.002652))
        assertEquals("$351.41", hudPricePlain(351.41))
        assertEquals("$1,234.50", hudPricePlain(1234.5))
        assertEquals("$0", hudPricePlain(0.0))
        assertEquals("—", hudPricePlain(null))
    }

    @Test
    fun `plain value agrees with the subscript parts`() {
        listOf(0.00000001774, 0.0000018724, 0.00012345, 0.000999).forEach { v ->
            val parts = hudPriceParts(v)
            assertEquals("$0.0", parts.lead)
            assertEquals(hudPricePlain(v), "$0." + "0".repeat(parts.zeros) + parts.digits)
        }
    }

    @Test
    fun `spoken text replaces the subscript price`() {
        val text = hudPriceText(0.00000001774)
        assertEquals("$0.071774", text.text) // what TalkBack read before
        assertEquals("$0.00000001774", text.spokenText())
    }

    @Test
    fun `spoken text keeps the rest of a longer line`() {
        val line = buildAnnotatedString {
            append(hudPriceText(0.00000001774))
            append("  →  ")
            append(hudPriceText(0.000002))
            append(" · ")
            append(hudPriceText(1.5))
        }
        assertEquals("$0.00000001774  →  $0.000002 · $1.50", line.spokenText())
    }

    @Test
    fun `no spoken text without a subscript price`() {
        assertNull(hudPriceText(0.5).spokenText())
        assertNull(hudPriceText(null).spokenText())
        assertNull(AnnotatedString("plain").spokenText())
    }
}
