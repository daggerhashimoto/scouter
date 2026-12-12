package trade.scouter.app.sheet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import trade.scouter.app.data.WalletResponse
import trade.scouter.app.data.WalletToken
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.USDC_MINT

/** The app-scope wallet answer: one shared fetch per 30 s, local filtering, and the `?mints=` fallback. */
class WalletBagCacheTest {

    private val jup = WalletToken(JUP, "JUP", amount = 2.557)
    private val sol = WalletToken(SOL_MINT, "SOL", amount = 0.1)
    private val usdc = WalletToken(USDC_MINT, "USDC", amount = 3.0)

    private class Harness(test: TestScope, var answer: (List<String>) -> WalletResponse) {
        var clock = 0L
        val calls = mutableListOf<List<String>>()
        val cache = WalletBagCache(
            scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(test.testScheduler)),
            fetch = { _, mints -> calls += mints; answer(mints) },
            now = { clock },
        )
    }

    @Test
    fun `fallback only when a wanted mint is missing from a truncated answer`() {
        val wanted = bagMints(JUP)
        assertFalse(needsMintsFallback(WalletResponse(available = true, tokens = listOf(sol), truncated = false), wanted))
        assertFalse(needsMintsFallback(WalletResponse(available = true, tokens = listOf(jup, sol, usdc), truncated = true), wanted))
        assertTrue(needsMintsFallback(WalletResponse(available = true, tokens = listOf(sol, usdc), truncated = true), wanted))
        // SOL or USDC missing matters too: MAX needs them.
        assertTrue(needsMintsFallback(WalletResponse(available = true, tokens = listOf(jup, usdc), truncated = true), wanted))
        assertFalse(needsMintsFallback(WalletResponse(available = false, truncated = true), wanted))
    }

    @Test
    fun `prefetch is shared, filtered locally and reused within the TTL`() = runTest {
        val h = Harness(this) { WalletResponse(available = true, tokens = listOf(jup, sol, usdc)) }
        h.cache.prefetch(WALLET)
        h.cache.prefetch(WALLET)
        runCurrent()
        val bag = h.cache.bag(WALLET, JUP)
        assertEquals(2.557, bag?.token?.amount)
        assertEquals(listOf(emptyList<String>()), h.calls) // one whole-wallet call, no mints
        h.clock = 29_000
        assertNotNull(h.cache.bag(WALLET, SOL_MINT))
        assertEquals(1, h.calls.size)
        h.clock = 31_000
        h.cache.bag(WALLET, JUP)
        assertEquals(2, h.calls.size)
    }

    @Test
    fun `a sheet left open across a deposit rechecks only once its wallet snapshot expires`() = runTest {
        val h = Harness(this) { WalletResponse(available = true, tokens = emptyList()) }
        val first = checkNotNull(h.cache.bag(WALLET, JUP))
        h.clock = WalletBagCache.TTL_MILLIS - 1
        assertFalse(h.cache.needsRefresh(first))
        h.answer = { WalletResponse(available = true, tokens = listOf(sol)) }
        h.clock++
        assertTrue(h.cache.needsRefresh(first))
        val after = checkNotNull(h.cache.bag(WALLET, JUP))
        assertEquals(0.1, after.amountOf(SOL_MINT))
        assertTrue(h.cache.needsRefresh(first)) // even after another sheet has refreshed the cache
        assertFalse(h.cache.needsRefresh(after))
        assertEquals(2, h.calls.size)
    }

    @Test
    fun `a truncated answer without the token asks again with mints`() = runTest {
        val h = Harness(this) { mints ->
            if (mints.isEmpty()) WalletResponse(available = true, tokens = listOf(sol, usdc), truncated = true)
            else WalletResponse(available = true, tokens = listOf(jup, sol, usdc))
        }
        val bag = h.cache.bag(WALLET, JUP)
        assertEquals(2.557, bag?.token?.amount)
        assertEquals(listOf(emptyList(), bagMints(JUP)), h.calls)
    }

    @Test
    fun `MAX rechecks expired balances and refuses stale or pre-swap amounts`() = runTest {
        val h = Harness(this) { WalletResponse(available = true, tokens = listOf(sol)) }
        h.cache.bag(WALLET, JUP)
        assertEquals(0.1, h.cache.bagForMax(WALLET, JUP)?.amountOf(SOL_MINT))
        assertEquals(1, h.calls.size)
        h.clock += WalletBagCache.TTL_MILLIS
        h.answer = { WalletResponse(available = true, stale = true, tokens = listOf(sol)) }
        assertNull(h.cache.bagForMax(WALLET, JUP))
        assertEquals(2, h.calls.size)
        h.answer = { WalletResponse(available = true, tokens = listOf(sol.copy(amount = 2.0))) }
        assertEquals(2.0, h.cache.bagForMax(WALLET, JUP)?.amountOf(SOL_MINT))
        h.cache.onSwapped(h.clock)
        assertNull(h.cache.bagForMax(WALLET, JUP))
    }

    @Test
    fun `public mode gives no bag`() = runTest {
        val h = Harness(this) { WalletResponse(available = false) }
        assertNull(h.cache.bag(WALLET, JUP))
    }

    @Test
    fun `a failure is not cached`() = runTest {
        var fail = true
        val h = Harness(this) { if (fail) error("502") else WalletResponse(available = true, tokens = listOf(jup)) }
        try {
            h.cache.bag(WALLET, JUP)
            fail("expected the fetch's failure")
        } catch (e: IllegalStateException) {
            assertEquals("502", e.message)
        }
        fail = false
        assertNotNull(h.cache.bag(WALLET, JUP))
        assertEquals(2, h.calls.size)
    }

    @Test
    fun `another wallet is fetched on its own`() = runTest {
        val h = Harness(this) { WalletResponse(available = true, tokens = listOf(jup)) }
        h.cache.bag(WALLET, JUP)
        assertEquals("other", h.cache.bag("other", JUP)?.wallet)
        assertEquals(2, h.calls.size)
    }

    @Test
    fun `a real swap drops the answer and sets an app-wide floor for a while`() = runTest {
        val h = Harness(this) { WalletResponse(available = true, tokens = listOf(jup)) }
        h.cache.bag(WALLET, JUP)
        h.clock = 1_000
        h.cache.onSwapped(1_000)
        assertEquals(1_000L, h.cache.swappedAtMillis)
        h.cache.bag(WALLET, JUP)
        assertEquals(2, h.calls.size)
        h.clock = 1_000 + WalletBagCache.SWAP_FLOOR_MILLIS
        assertNull(h.cache.swappedAtMillis)
    }

    private companion object {
        const val WALLET = "6tZT9AUcQn4iHMH79YZEXSy55kDLQ4VbA3PMtfLVNsFX"
        const val JUP = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"
    }
}
