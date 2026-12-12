package trade.scouter.app.sheet

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import trade.scouter.app.data.SwapExecution
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.swap.*
import java.math.BigDecimal
import java.math.BigInteger

class SwapReliabilityTest {
    private val sol = QuoteAsset.SOL.asset
    private val usdc = QuoteAsset.USDC.asset
    private val order = SwapOrder(
        inputMint = sol.mint, outputMint = usdc.mint, inAmount = "123", outAmount = "90", otherAmountThreshold = "88",
    )
    private val ticket = SwapTicket(Side.BUY, usdc, sol, usdc, BigDecimal.ONE, 1.0, order)

    @Test fun `typing retires the previous MAX or preset and pending quote`() {
        val state = SwapUiState(max = true, ticket = ticket)
        assertSame(ticket, state.actionableTicket)
        for (form in listOf(state, state.copy(max = false, usd = BigDecimal.ONE), state.copy(quoting = true))) {
            val edited = form.editingAmount("2")
            assertNull(edited.actionableTicket)
            assertNull(edited.usd)
            assertFalse(edited.max)
            assertFalse(edited.quoting)
            assertEquals("2", edited.customText)
        }
    }

    @Test fun `a second tap or edit cannot replace an active fill or confirmation`() {
        val ready = SwapUiState(ticket = ticket)
        for (busy in listOf(ready.copy(filling = true), ready.copy(confirming = ticket))) {
            assertNull(busy.actionableTicket)
            assertSame(busy, busy.editingAmount("2"))
        }
    }

    @Test fun `only the same pair wallet and exact input can be approved`() {
        val units = BigInteger("123")
        assertTrue(ticket.matchesOrder(units))
        for (bad in listOf(order.copy(inputMint = null), order.copy(outputMint = sol.mint),
            order.copy(inAmount = "124"), order.copy(outAmount = "-1"), order.copy(otherAmountThreshold = "91"),
            order.copy(otherAmountThreshold = "bad"))) {
            assertFalse(ticket.copy(order = bad).matchesOrder(units))
        }
        assertFalse(refreshedIsNoWorse(ticket, ticket.copy(output = sol)))
        assertFalse(refreshedIsNoWorse(ticket, ticket.copy(preparedFor = "other")))
        assertTrue(needsRefresh(1000, 990))
    }

    @Test fun `incomplete execution responses never yield a receipt`() {
        val ok = SwapExecution(status = "Success", signature = "fixture", code = JsonPrimitive(0))
        assertNull(SwapErrors.forExecution(ok))
        assertEquals(SwapProblem.UNKNOWN_RESULT, SwapErrors.forExecution(ok.copy(signature = null)))
        assertEquals(SwapProblem.UNKNOWN_RESULT, SwapErrors.forExecution(ok.copy(status = "Failed")))
        assertEquals(SwapProblem.UNKNOWN_RESULT, SwapErrors.forExecution(SwapExecution()))
        assertEquals(SwapProblem.EXPIRED, SwapErrors.forExecution(ok.copy(status = "Failed", code = JsonPrimitive(-1))))
    }

    @Test fun `malformed amounts and token decimals cannot enter the form`() {
        listOf("1e-100000", "1e3", "1,23", "1,,000", ".001").forEach { assertNull(parseUsd(it)) }
        assertEquals(BigDecimal("0.01"), parseUsd(".01"))
        assertEquals(BigDecimal("10000.00"), parseUsd("10,000.00"))
        assertNull(usdToBaseUnits(BigDecimal.ONE, 1.0, -1))
        assertNull(balanceToBaseUnits(1.0, Int.MAX_VALUE))
    }
}
