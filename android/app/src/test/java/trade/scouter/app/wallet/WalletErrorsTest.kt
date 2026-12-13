package trade.scouter.app.wallet

import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerConnectException.Code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import trade.scouter.app.swap.SwapProblem
import java.io.IOException

class WalletErrorsTest {

    private fun wallet(code: Code, cause: Throwable? = null) = SeekerConnectException(code, "msg for $code", cause)

    @Test
    fun `cancels and connection failures show a single actionable inline message`() {
        val shown = mutableListOf<Code>()
        val inner = object : com.solanamobile.seekerconnect.SeekerConnectPresenter {
            override fun interactionStarted(cancel: () -> Unit): () -> Unit = {}
            override fun interactionFailed(error: SeekerConnectException) { shown += error.code }
        }
        val quiet = QuietCancelPresenter(inner)
        Code.entries.forEach { quiet.interactionFailed(wallet(it)) }
        assertEquals(Code.entries.filter { it !in USER_CANCEL_CODES && it != Code.ASSOCIATION_FAILED }, shown)
        assertTrue(walletMessage(wallet(Code.ASSOCIATION_FAILED)).text.contains("try again"))
    }

    @Test
    fun `association failure asks to finish Seed Vault setup`() {
        val m = walletMessage(wallet(Code.ASSOCIATION_FAILED))
        assertEquals(WALLET_UNREACHABLE, m.text)
        assertFalse(m.cancelled)
    }

    @Test
    fun `session closed wrapping a CancellationException is the user cancelling, not rethrown`() {
        // As MwaFutures.toSeekerConnectException builds it when the user backs out of the approve screen.
        val m = walletMessage(wallet(Code.SESSION_CLOSED, CancellationException("future cancelled")))
        assertEquals(WalletMessage(WALLET_CANCELLED, cancelled = true), m)
    }

    @Test
    fun `session closed maps on the code alone, whatever the cause`() {
        assertTrue(walletMessage(wallet(Code.SESSION_CLOSED, IOException("pipe"))).cancelled)
        assertTrue(walletMessage(wallet(Code.SESSION_CLOSED)).cancelled)
    }

    @Test
    fun `coroutine cancellation is rethrown, never mapped`() {
        val cancel = CancellationException("scope cancelled")
        val thrown = assertThrows(CancellationException::class.java) { walletMessage(cancel) }
        assertSame(cancel, thrown)
    }

    @Test
    fun `a real job cancellation is rethrown`() = runTest {
        val job = async(start = CoroutineStart.UNDISPATCHED) { awaitCancellation() }
        job.cancel()
        val cancel = runCatching { job.await() }.exceptionOrNull()
        assertTrue(cancel is CancellationException)
        assertThrows(CancellationException::class.java) { walletMessage(cancel!!) }
    }

    @Test
    fun `declines and cancels read as cancelled`() {
        listOf(Code.CANCELLED, Code.AUTHORIZATION_DECLINED, Code.REQUEST_DECLINED).forEach {
            assertEquals("code $it", WalletMessage(WALLET_CANCELLED, cancelled = true), walletMessage(wallet(it)))
        }
    }

    @Test
    fun `no wallet and wallet errors have their own messages`() {
        assertEquals(WalletMessage(WALLET_NOT_FOUND), walletMessage(wallet(Code.NO_WALLET_FOUND)))
        assertEquals(WalletMessage(WALLET_GENERIC), walletMessage(wallet(Code.WALLET_ERROR)))
    }

    @Test
    fun `non-wallet exceptions are a generic wallet error`() {
        assertEquals(WalletMessage(WALLET_GENERIC), walletMessage(IOException("timeout")))
        assertEquals(WalletMessage(WALLET_GENERIC), walletMessage(IllegalStateException("boom")))
    }

    @Test
    fun `cancel text is none of the swap error messages`() {
        assertFalse(SwapProblem.entries.any { it.message == WALLET_CANCELLED })
    }
}
