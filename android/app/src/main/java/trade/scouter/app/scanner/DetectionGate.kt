package trade.scouter.app.scanner

/** Main thread only. A stopped session invalidates queued work before a restart can observe it. */
internal class ScanSession(private val start: () -> Unit, private val stop: () -> Unit) {
    var active = false
        private set

    fun update(enabled: Boolean, interactive: Boolean, pillRunning: Boolean) {
        val next = enabled && interactive && pillRunning
        if (active == next) return
        active = next
        if (next) start() else stop()
    }
}

/**
 * Rate-limits accessibility scans and suppresses repeat detections.
 * Not thread-safe: call from one thread (the accessibility service's main thread).
 *
 * @param now Monotonic clock in milliseconds; injectable for tests.
 */
class DetectionGate(
    private val now: () -> Long,
    private val throttleMs: Long = 750,
    private val dedupeMs: Long = 60_000,
) {
    private val lastScan = HashMap<String, Long>()
    private val lastEmitted = HashMap<String, Long>()

    /**
     * Throttle check before walking [packageName]'s tree. Returns 0 when a scan may run now
     * (and records it), otherwise how many milliseconds remain until one may.
     */
    fun scanDelay(packageName: String): Long {
        val t = now()
        val last = lastScan[packageName]
        if (last != null && t - last < throttleMs) return throttleMs - (t - last)
        lastScan[packageName] = t
        return 0
    }

    /** Drops detections already emitted within the dedupe window and records the rest. */
    fun fresh(found: List<Detected>): List<Detected> {
        val t = now()
        lastEmitted.values.removeAll { t - it >= dedupeMs }
        return found.filter { detected ->
            (detected.key !in lastEmitted).also { isNew -> if (isNew) lastEmitted[detected.key] = t }
        }
    }
}
