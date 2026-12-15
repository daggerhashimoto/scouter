package trade.scouter.app.alerts

import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.data.TokenPrice

class StandardWatchTest {
    @get:Rule val temp = TemporaryFolder()
    private val watch = PriceAlert("mint", "WIF", 1.0, createdAtMillis = 100)
    private val move = PricesResponse(mapOf("mint" to TokenPrice(1.3)))

    @Test fun disabledOrRejectedPostsDoNotConsumeMoves() = runTest {
        val file = File(temp.root, "alerts")
        val store = PriceAlertStore(file, StandardTestDispatcher(testScheduler))
        store.save(watch)
        val denied = checkWatches(store, { false }, { error("No background price checks when paused") }, { error("Blocked") })
        assertTrue(denied.paused)
        assertEquals(0, denied.posted)
        val rejected = checkWatches(store, { true }, { move }, { false })
        assertEquals(0, rejected.posted)
        assertEquals(listOf(watch), store.load())
        val sent = checkWatches(store, { true }, { move }, { true })
        assertEquals(1, sent.posted)
        assertEquals(0, checkWatches(store, { true }, { move }, { error("No duplicate") }).posted)
        assertEquals(1.3, PriceAlertStore(file, StandardTestDispatcher(testScheduler)).load().single().anchorPriceUsd, 0.0)
    }

    @Test fun unavailablePricesCannotMasqueradeAsNoMoves() = runTest {
        val store = PriceAlertStore(File(temp.root, "alerts"), StandardTestDispatcher(testScheduler))
        store.save(watch)
        val failed = checkWatches(store, { true }, { throw IOException() }, { true })
        assertEquals(0, failed.checked)
        assertTrue(failed.unavailable > 0)
        val stale = checkWatches(store, { true }, { move.copy(stale = true) }, { true })
        assertEquals(0, stale.checked)
        val quiet = checkWatches(store, { true }, { PricesResponse(mapOf("mint" to TokenPrice(1.05))) }, { true })
        assertEquals(1, quiet.checked)
        assertEquals(0, quiet.posted)
        assertEquals(0, quiet.unavailable)
    }

    @Test fun replacingAnAlertDuringFetchCannotNotifyOrMoveTheNewAnchor() = runTest {
        val store = PriceAlertStore(File(temp.root, "alerts"), StandardTestDispatcher(testScheduler))
        store.save(watch)
        val newer = watch.copy(anchorPriceUsd = 2.0, createdAtMillis = 200)
        checkWatches(store, { true }, {
            store.remove("mint")
            store.save(newer)
            move
        }, { error("Old watch must not post") })
        assertEquals(listOf(newer), store.load())
    }

    @Test fun savingIsIdempotentAndTheLimitNeverEvictsAnotherWatch() = runTest {
        val store = PriceAlertStore(File(temp.root, "alerts"), StandardTestDispatcher(testScheduler))
        repeat(MAX_ALERTS) { assertTrue(store.save(watch.copy(mint = "$it"))) }
        assertTrue(store.save(watch.copy(mint = "0")))
        assertFalse(store.save(watch))
        assertEquals(MAX_ALERTS, store.load().size)
        assertTrue(store.load().any { it.mint == "0" })
        store.clear()
        assertTrue(store.load().isEmpty())
    }
}
