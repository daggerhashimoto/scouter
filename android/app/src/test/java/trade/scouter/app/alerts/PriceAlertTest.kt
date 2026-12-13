package trade.scouter.app.alerts

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PriceAlertTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `triggers on upside and downside threshold moves`() {
        val alerts = listOf(
            PriceAlert("UP", "UP", anchorPriceUsd = 1.0, thresholdPct = 10.0, createdAtMillis = 1_000L),
            PriceAlert("DOWN", "DN", anchorPriceUsd = 2.0, thresholdPct = 10.0, createdAtMillis = 1_000L),
            PriceAlert("FLAT", "FL", anchorPriceUsd = 1.0, thresholdPct = 10.0, createdAtMillis = 1_000L),
        )
        val hits = evaluateAlerts(
            alerts,
            mapOf("UP" to 1.12, "DOWN" to 1.75, "FLAT" to 1.09),
            nowMillis = 5_000L,
        )
        assertEquals(listOf("UP", "DOWN"), hits.map { it.alert.mint })
        assertEquals(12.0, hits[0].movePct, 1e-6)
        assertEquals(-12.5, hits[1].movePct, 1e-6)
    }

    @Test
    fun `respects cooldown and ignores missing or invalid prices`() {
        val now = 10_000_000L
        val cooling = PriceAlert("COOL", "CL", anchorPriceUsd = 1.0, createdAtMillis = 1L, lastNotifiedMillis = now - 60_000L)
        val ready = PriceAlert("READY", "RD", anchorPriceUsd = 1.0, createdAtMillis = 1L, lastNotifiedMillis = now - ALERT_COOLDOWN_MS - 1L)
        val nanPrice = PriceAlert("NAN", "NN", anchorPriceUsd = 1.0, createdAtMillis = 1L)

        val hits = evaluateAlerts(
            listOf(cooling, ready, nanPrice),
            mapOf("COOL" to 2.0, "READY" to 1.5, "NAN" to Double.NaN),
            nowMillis = now,
        )
        assertEquals(listOf("READY"), hits.map { it.alert.mint })
    }

    @Test
    fun `store toggles, persists, updates notified anchor, and removes`() = runTest {
        val file = File(tmp.root, "price_alerts.json")
        val io = StandardTestDispatcher(testScheduler)
        val store = PriceAlertStore(file, io)

        assertTrue(store.toggle("M1", "JUP", 0.50, nowMillis = 100L))
        assertTrue(store.toggle("M2", "BONK", 0.00002, nowMillis = 200L))
        assertEquals(listOf("M2", "M1"), store.alerts.value.map { it.mint })

        // Reload from disk.
        val reloaded = PriceAlertStore(file, io)
        assertEquals(listOf("M2", "M1"), reloaded.load().map { it.mint })

        // Mark M1 notified at new price $0.60 -> anchor updates to 0.60.
        val hit = TriggeredAlert(reloaded.alerts.value.first { it.mint == "M1" }, currentPriceUsd = 0.60, movePct = 20.0)
        reloaded.markNotified(listOf(hit), nowMillis = 999L)
        val updated = reloaded.alerts.value.first { it.mint == "M1" }
        assertEquals(0.60, updated.anchorPriceUsd, 1e-9)
        assertEquals(999L, updated.lastNotifiedMillis)

        // Toggle off and remove.
        assertFalse(reloaded.toggle("M1", "JUP", 0.60))
        reloaded.remove("M2")
        assertTrue(reloaded.alerts.value.isEmpty())
    }
}
