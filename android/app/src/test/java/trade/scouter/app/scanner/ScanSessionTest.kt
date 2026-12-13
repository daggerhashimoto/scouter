package trade.scouter.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanSessionTest {
    private val changes = mutableListOf<String>()
    private val session = ScanSession(
        start = { changes += "start" },
        stop = { changes += "stop" },
    )

    @Test fun `the service can connect and wake while the pill stays off`() {
        session.update(enabled = true, interactive = false, pillRunning = false)
        session.update(enabled = true, interactive = true, pillRunning = false)
        assertFalse(session.active)
        assertTrue(changes.isEmpty())
    }

    @Test fun `stop clears work synchronously and quick restart begins a fresh scan`() {
        session.update(true, true, true)
        session.update(true, true, false)
        assertFalse(session.active)
        assertEquals(listOf("start", "stop"), changes)
        session.update(true, true, false)
        session.update(true, true, true)
        assertTrue(session.active)
        assertEquals(listOf("start", "stop", "start"), changes)
    }

    @Test fun `screen off and disabled detection independently pause the scanner`() {
        session.update(true, true, true)
        session.update(true, false, true)
        session.update(false, true, true)
        session.update(false, true, false)
        session.update(false, true, true)
        assertFalse(session.active)
        assertEquals(listOf("start", "stop"), changes)
        session.update(true, true, true)
        session.update(false, true, true)
        assertEquals(listOf("start", "stop", "start", "stop"), changes)
    }
}
