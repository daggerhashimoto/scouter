package trade.scouter.app.wallet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import trade.scouter.app.data.WalletIdentityResponse

class WalletIdentityCacheTest {

    private fun TestScope.cacheScope() = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))

    @Test
    fun `reuses cached identity within TTL and refetches after expiry`() = runTest {
        var now = 1_000L
        var calls = 0
        val cache = WalletIdentityCache(
            scope = cacheScope(),
            fetch = {
                calls++
                WalletIdentityResponse(hasSgt = true, skrDomain = "alice.skr")
            },
            now = { now },
            ttlMillis = 60_000L,
        )

        val first = cache.get("walletA")
        val second = cache.get("walletA")
        assertEquals(first, second)
        assertEquals(1, calls)

        now += 60_000L
        cache.get("walletA")
        assertEquals(2, calls)
    }

    @Test
    fun `a stale identity or a clock rollback forces a new lookup`() = runTest {
        var now = 100L
        var calls = 0
        val cache = WalletIdentityCache(cacheScope(), {
            WalletIdentityResponse(hasSgt = false, stale = ++calls == 1)
        }, { now })
        repeat(2) { cache.get("a") }
        now--
        cache.get("a")
        assertEquals(3, calls)
    }

    @Test
    fun `different wallet replaces cache and clear forces refetch`() = runTest {
        var calls = 0
        val cache = WalletIdentityCache(
            scope = cacheScope(),
            fetch = { w ->
                calls++
                WalletIdentityResponse(hasSgt = w == "walletA", skrDomain = if (w == "walletA") "a.skr" else null)
            },
        )

        assertEquals("a.skr", cache.get("walletA").skrDomain)
        assertEquals(null, cache.get("walletB").skrDomain)
        assertEquals(2, calls)

        cache.clear()
        cache.get("walletB")
        assertEquals(3, calls)
    }

    @Test
    fun `partial and failed answers are never cached`() = runTest {
        var calls = 0
        val cache = WalletIdentityCache(
            scope = cacheScope(),
            fetch = {
                calls++
                when (calls) {
                    1 -> error("rpc down")
                    2 -> WalletIdentityResponse(hasSgt = null, skrDomain = "alice.skr", partial = true)
                    else -> WalletIdentityResponse(hasSgt = true, skrDomain = "alice.skr", partial = false)
                }
            },
        )

        val err = runCatching { cache.get("walletA") }
        assertEquals("rpc down", err.exceptionOrNull()?.message)

        val partial = cache.get("walletA")
        assertEquals(true, partial.partial)
        assertEquals("alice.skr", partial.skrDomain)

        val complete = cache.get("walletA")
        assertEquals(false, complete.partial)
        assertEquals(true, complete.hasSgt)
        assertEquals(3, calls)

        // Complete result IS cached
        cache.get("walletA")
        assertEquals(3, calls)
    }
}
