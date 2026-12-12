package trade.scouter.app.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScannerSettingsTest {
    private val scan = booleanPreferencesKey("scan_enabled")
    private val posts = booleanPreferencesKey("read_x_posts")

    @Test fun `a new scanner grant defaults X reading on when detection is enabled`() {
        val prefs = preferencesOf().toMutablePreferences()
        prefs.applyScannerDefaults()
        assertEquals(true, prefs[posts])
    }

    @Test fun `granting access while detection is off defers the default until enabling`() {
        val prefs = preferencesOf(scan to false).toMutablePreferences()
        prefs.applyScannerDefaults()
        assertNull(prefs[posts])
        prefs[scan] = true
        prefs.applyScannerDefaults()
        assertEquals(true, prefs[posts])
    }

    @Test fun `toggling detection or restoring access preserves an explicit X choice`() {
        for (chosen in listOf(true, false)) {
            val prefs = preferencesOf(posts to chosen).toMutablePreferences()
            for (enabled in listOf(false, true, true)) {
                prefs[scan] = enabled
                prefs.applyScannerDefaults()
                assertEquals(chosen, prefs[posts])
            }
        }
    }
}
