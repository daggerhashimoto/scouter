package trade.scouter.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** User settings persisted with DataStore Preferences. */
class SettingsStore(context: Context) {
    private val store = context.settingsDataStore

    /** Whether the accessibility service matches tokens on screen. On by default once the service is enabled. */
    val scanEnabled: Flow<Boolean> = store.data.map { it[SCAN_ENABLED] ?: true }

    suspend fun setScanEnabled(enabled: Boolean) {
        store.edit { it[SCAN_ENABLED] = enabled }
    }

    private companion object {
        val SCAN_ENABLED = booleanPreferencesKey("scan_enabled")
    }
}
