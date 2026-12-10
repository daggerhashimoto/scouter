package trade.scouter.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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

    /** Whether the user wants the edge pill. Restored on app start when the overlay grant is present. */
    val pillEnabled: Flow<Boolean> = store.data.map { it[PILL_ENABLED] ?: false }

    suspend fun setPillEnabled(enabled: Boolean) {
        store.edit { it[PILL_ENABLED] = enabled }
    }

    /** The Home setup card was hidden by the user. */
    val onboardingDismissed: Flow<Boolean> = store.data.map { it[ONBOARDING_DISMISSED] ?: false }

    suspend fun setOnboardingDismissed() {
        store.edit { it[ONBOARDING_DISMISSED] = true }
    }

    /** Last connected wallet address, for the Home chip; null after disconnect. */
    val walletAddress: Flow<String?> = store.data.map { it[WALLET_ADDRESS] }

    /** Whether [walletAddress] completed Sign In With Solana. */
    val signedIn: Flow<Boolean> = store.data.map { it[SIGNED_IN] ?: false }

    /** Records a connected wallet. A different address than before resets [signedIn]. */
    suspend fun setWallet(address: String) {
        store.edit {
            if (it[WALLET_ADDRESS] != address) it[SIGNED_IN] = false
            it[WALLET_ADDRESS] = address
        }
    }

    suspend fun setSignedIn(address: String) {
        store.edit {
            it[WALLET_ADDRESS] = address
            it[SIGNED_IN] = true
        }
    }

    suspend fun clearWallet() {
        store.edit {
            it.remove(WALLET_ADDRESS)
            it.remove(SIGNED_IN)
        }
    }

    private companion object {
        val SCAN_ENABLED = booleanPreferencesKey("scan_enabled")
        val PILL_ENABLED = booleanPreferencesKey("pill_enabled")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val WALLET_ADDRESS = stringPreferencesKey("wallet_address")
        val SIGNED_IN = booleanPreferencesKey("wallet_signed_in")
    }
}
