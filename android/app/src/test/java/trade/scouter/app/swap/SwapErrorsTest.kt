package trade.scouter.app.swap

import com.solanamobile.seekerconnect.SeekerConnectException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import trade.scouter.app.data.WorkerException
import java.io.IOException

class SwapErrorsTest {

    @Test
    fun `order error codes 1 to 3 mean check wallet`() {
        listOf(1, 2, 3).forEach { assertEquals(SwapProblem.CHECK_WALLET, SwapErrors.forOrderError(it)) }
        assertEquals(SwapProblem.RETRY, SwapErrors.forOrderError(null))
        assertEquals(SwapProblem.RETRY, SwapErrors.forOrderError(99))
    }

    @Test
    fun `execute code 0 is success`() {
        assertNull(SwapErrors.forExecuteCode(0))
    }

    @Test
    fun `expired or slipped executes mean price moved`() {
        listOf(-1, -1004, -1005, -2003).forEach {
            assertEquals("code $it", SwapProblem.EXPIRED, SwapErrors.forExecuteCode(it))
        }
        listOf(-2004, 6001).forEach {
            assertEquals("code $it", SwapProblem.PRICE_MOVED, SwapErrors.forExecuteCode(it))
        }
    }

    @Test
    fun `signing problems mean check wallet`() {
        listOf(-2, -3, -1003, -1007).forEach {
            assertEquals("code $it", SwapProblem.CHECK_WALLET, SwapErrors.forExecuteCode(it))
        }
    }

    @Test
    fun `landing failures and unknown codes mean retry`() {
        listOf(-1000, -1001, -1002, -1006, -2000, -2001, -2002, -2005, 6024, -42).forEach {
            assertEquals("code $it", SwapProblem.RETRY, SwapErrors.forExecuteCode(it))
        }
    }

    @Test
    fun `thrown errors map by type`() {
        assertEquals(SwapProblem.PRICE_MOVED, SwapErrors.forThrowable(SwapFailure(SwapProblem.PRICE_MOVED, "x")))
        assertEquals(
            SwapProblem.CHECK_WALLET,
            SwapErrors.forThrowable(SeekerConnectException(SeekerConnectException.Code.REQUEST_DECLINED, "declined", null)),
        )
        assertEquals(SwapProblem.RETRY, SwapErrors.forThrowable(WorkerException(429, "RATE_LIMITED", "slow down")))
        assertEquals(SwapProblem.RETRY, SwapErrors.forThrowable(WorkerException(400, "UPSTREAM_JUPITER_REJECTED", "no route")))
        assertEquals(SwapProblem.RETRY, SwapErrors.forThrowable(IOException("timeout")))
    }

    @Test
    fun `four distinct user messages`() {
        // retry, price moved, quote expired, check wallet
        assertEquals(4, SwapProblem.entries.map { it.message }.toSet().size)
    }
}
