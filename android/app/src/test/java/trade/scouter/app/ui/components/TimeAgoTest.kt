package trade.scouter.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeAgoTest {

    private val now = 1_765_400_000_000L
    private val minute = 60_000L
    private val hour = 60 * minute
    private val day = 24 * hour

    private fun ago(ms: Long) = formatTimeAgo(now - ms, now)

    @Test
    fun `formats each unit at its boundaries`() {
        assertEquals("just now", ago(0))
        assertEquals("just now", ago(59_999))
        assertEquals("1m ago", ago(minute))
        assertEquals("59m ago", ago(60 * minute - 1))
        assertEquals("1h ago", ago(hour))
        assertEquals("2h ago", ago(2 * hour + 59 * minute))
        assertEquals("23h ago", ago(day - 1))
        assertEquals("1d ago", ago(day))
        assertEquals("6d ago", ago(7 * day - 1))
        assertEquals("1w ago", ago(7 * day))
        assertEquals("4w ago", ago(29 * day))
        assertEquals("1mo ago", ago(30 * day))
        assertEquals("12mo ago", ago(364 * day))
        assertEquals("1y ago", ago(365 * day))
    }

    @Test
    fun `a time in the future reads as just now`() {
        assertEquals("just now", formatTimeAgo(now + hour, now))
    }
}
