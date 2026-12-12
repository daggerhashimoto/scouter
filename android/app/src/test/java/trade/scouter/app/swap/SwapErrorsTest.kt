package trade.scouter.app.swap

import com.solanamobile.seekerconnect.SeekerConnectException
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.data.WorkerException
import java.io.IOException

class SwapErrorsTest {

    @Test
    fun `order errors depend on the router and never guess a wallet problem`() {
        fun problem(router: String?, code: Int) =
            SwapErrors.forOrderError(SwapOrder(router = router, errorCode = JsonPrimitive(code)))
        for (router in listOf("metis", "dflow", "okx")) {
            assertEquals(SwapProblem.INSUFFICIENT_FUNDS, problem(router, 1))
            assertEquals(SwapProblem.SOL_FOR_FEES, problem(router, 2))
            assertEquals(SwapProblem.GASLESS_MINIMUM, problem(router, 3))
        }
        assertEquals(SwapProblem.INSUFFICIENT_FUNDS, problem("JupiterZ", 1))
        assertEquals(SwapProblem.MISSING_TOKEN_ACCOUNT, problem("jupiterz", 2))
        assertEquals(SwapProblem.RETRY, problem("jupiterz", 3))
        assertEquals(SwapProblem.RETRY, problem("metis", 99))
        assertEquals(SwapProblem.RETRY, problem("other", 2))
        assertEquals(SwapProblem.RETRY, problem(null, 2))
        assertEquals(SwapProblem.RETRY, SwapErrors.forOrderError(SwapOrder()))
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
    fun `each outcome has a distinct user message`() {
        assertEquals(SwapProblem.entries.size, SwapProblem.entries.map { it.message }.toSet().size)
        assertEquals("Swap status unknown. Check your wallet history before starting another swap.", SwapProblem.UNKNOWN_RESULT.message)
    }
}
