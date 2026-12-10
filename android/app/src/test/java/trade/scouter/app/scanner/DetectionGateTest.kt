package trade.scouter.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Test
import trade.scouter.app.scanner.Detected.Cashtag
import trade.scouter.app.scanner.Detected.Mint

class DetectionGateTest {
    private var clock = 1_000L
    private val gate = DetectionGate(now = { clock })

    @Test
    fun `first scan of a package runs immediately`() {
        assertEquals(0L, gate.scanDelay(TELEGRAM))
    }

    @Test
    fun `throttles scans per package for 750 ms`() {
        gate.scanDelay(TELEGRAM)
        clock += 749
        assertEquals(1L, gate.scanDelay(TELEGRAM))
        clock += 1
        assertEquals(0L, gate.scanDelay(TELEGRAM))
    }

    @Test
    fun `reports remaining wait while throttled`() {
        gate.scanDelay(TELEGRAM)
        clock += 300
        assertEquals(450L, gate.scanDelay(TELEGRAM))
    }

    @Test
    fun `a throttled call does not extend the window`() {
        gate.scanDelay(TELEGRAM)
        clock += 500
        gate.scanDelay(TELEGRAM)
        clock += 250
        assertEquals(0L, gate.scanDelay(TELEGRAM))
    }

    @Test
    fun `throttle is independent per package`() {
        gate.scanDelay(TELEGRAM)
        assertEquals(0L, gate.scanDelay(X))
    }

    @Test
    fun `dedupes the same key within 60 s`() {
        assertEquals(listOf(BONK), gate.fresh(listOf(BONK)))
        clock += 59_999
        assertEquals(emptyList<Detected>(), gate.fresh(listOf(BONK)))
        clock += 1
        assertEquals(listOf(BONK), gate.fresh(listOf(BONK)))
    }

    @Test
    fun `repeat sightings do not extend the dedupe window`() {
        gate.fresh(listOf(BONK))
        clock += 30_000
        gate.fresh(listOf(BONK))
        clock += 30_000
        assertEquals(listOf(BONK), gate.fresh(listOf(BONK)))
    }

    @Test
    fun `cashtag dedupe ignores case`() {
        gate.fresh(listOf(Cashtag("bonk")))
        assertEquals(emptyList<Detected>(), gate.fresh(listOf(Cashtag("BONK"))))
    }

    @Test
    fun `passes only unseen detections and keeps order`() {
        gate.fresh(listOf(BONK))
        val jup = Cashtag("JUP")
        val wif = Cashtag("WIF")
        assertEquals(listOf(jup, wif), gate.fresh(listOf(jup, BONK, wif)))
    }

    private companion object {
        const val TELEGRAM = "org.telegram.messenger"
        const val X = "com.twitter.android"
        val BONK = Mint("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263")
    }
}
