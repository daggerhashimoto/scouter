package trade.scouter.app.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import trade.scouter.app.lab.LabLog
import java.io.IOException

private val Context.settingsDataStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { preferencesOf(SCAN_ENABLED to false, READ_X_POSTS to false) },
)
private val SCAN_ENABLED = booleanPreferencesKey("scan_enabled")
private val READ_X_POSTS = booleanPreferencesKey("read_x_posts")

/** Only initialize the child on activation. Never overwrite a saved choice on re-enable. */
internal fun MutablePreferences.applyScannerDefaults() {
    if (this[SCAN_ENABLED] != false && this[READ_X_POSTS] == null) this[READ_X_POSTS] = true
}

/** Keep collectors alive across transient disk failures. Never assume permission to scan on error. */
internal fun <T> Flow<T>.retrySettingsReads(fallback: T): Flow<T> = retryWhen { error, attempt ->
    if (error !is IOException) return@retryWhen false
    if (attempt == 0L) emit(fallback)
    delay(1_000L shl attempt.coerceAtMost(5).toInt())
    true
}

/** User settings persisted with DataStore Preferences. */
class SettingsStore(context: Context) {
    private val store = context.settingsDataStore
    private val data = store.data.retrySettingsReads(preferencesOf(SCAN_ENABLED to false))

    private suspend fun editFlags(update: (MutablePreferences) -> Unit) {
        try {
            store.edit { update(it) }
        } catch (e: IOException) {
            LabLog.error("Save preference", e)
        }
    }

    private suspend fun setFlag(key: Preferences.Key<Boolean>, value: Boolean) = editFlags { it[key] = value }

    /** Whether the accessibility service matches tokens on screen. On by default once the service is enabled. */
    val scanEnabled: Flow<Boolean> = data.map { it[SCAN_ENABLED] ?: true }

    suspend fun setScanEnabled(enabled: Boolean) = editFlags {
        it[SCAN_ENABLED] = enabled
        it.applyScannerDefaults()
    }

    suspend fun onScannerGranted() = editFlags { it.applyScannerDefaults() }

    /** An app update alone must not start capturing windows for existing installations. */
    val readXPosts: Flow<Boolean> = data.map { it[READ_X_POSTS] ?: false }

    suspend fun setReadXPosts(enabled: Boolean) = setFlag(READ_X_POSTS, enabled)

    /** Whether the user wants the edge pill. Restored on app start when the overlay grant is present. */
    val pillEnabled: Flow<Boolean> = data.map { it[PILL_ENABLED] ?: false }

    suspend fun setPillEnabled(enabled: Boolean) {
        setFlag(PILL_ENABLED, enabled)
    }

    /** The Home setup card was hidden by the user. */
    val onboardingDismissed: Flow<Boolean> = data.map { it[ONBOARDING_DISMISSED] ?: false }

    suspend fun setOnboardingDismissed() {
        setFlag(ONBOARDING_DISMISSED, true)
    }

    /** The first-run full-screen setup walkthrough was completed or skipped. */
    val walkthroughSeen: Flow<Boolean> = data.map { it[WALKTHROUGH_SEEN] ?: false }

    suspend fun setWalkthroughSeen() {
        setFlag(WALKTHROUGH_SEEN, true)
    }

    /** Opt-in only. The shortcut reads Spotted directly so clearing history removes it too. */
    val recentOnHome: Flow<Boolean> = data.map { it[RECENT_ON_HOME] ?: false }
    suspend fun setRecentOnHome(enabled: Boolean) = setFlag(RECENT_ON_HOME, enabled)

    /** Last connected wallet address, for the Home chip; null after disconnect. */
    val walletAddress: Flow<String?> = data.map { it[WALLET_ADDRESS] }

    /** Whether [walletAddress] completed Sign In With Solana. */
    val signedIn: Flow<Boolean> = data.map { it[SIGNED_IN] ?: false }

    /** Cached Seeker Genesis Token check for [walletAddress]; false until verified. */
    val walletHasSgt: Flow<Boolean> = data.map { it[WALLET_HAS_SGT] ?: false }

    /** Cached primary `.skr` domain for [walletAddress], or null when absent/unknown. */
    val walletSkrDomain: Flow<String?> = data.map { it[WALLET_SKR_DOMAIN] }

    /** Records a connected wallet. A different address than before resets [signedIn] and identity. */
    suspend fun setWallet(address: String) {
        store.edit {
            if (it[WALLET_ADDRESS] != address) {
                it[SIGNED_IN] = false
                it.remove(WALLET_HAS_SGT)
                it.remove(WALLET_SKR_DOMAIN)
            }
            it[WALLET_ADDRESS] = address
        }
    }

    suspend fun setSignedIn(address: String) {
        store.edit {
            if (it[WALLET_ADDRESS] != address) {
                it.remove(WALLET_HAS_SGT)
                it.remove(WALLET_SKR_DOMAIN)
            }
            it[WALLET_ADDRESS] = address
            it[SIGNED_IN] = true
        }
    }

    /**
     * Persists Seeker identity for [address] if it is still the connected wallet.
     * On a [partial] answer, only non-null fields are updated so previously known data isn't wiped.
     */
    suspend fun setWalletIdentity(address: String, hasSgt: Boolean?, skrDomain: String?, partial: Boolean) {
        store.edit {
            if (it[WALLET_ADDRESS] != address) return@edit
            if (hasSgt != null) it[WALLET_HAS_SGT] = hasSgt
            val cleanSkr = skrDomain?.trim()?.takeIf { s -> s.isNotEmpty() }
            when {
                cleanSkr != null -> it[WALLET_SKR_DOMAIN] = cleanSkr
                !partial -> it.remove(WALLET_SKR_DOMAIN)
            }
        }
    }

    suspend fun clearWallet() {
        store.edit {
            it.remove(WALLET_ADDRESS)
            it.remove(SIGNED_IN)
            it.remove(WALLET_HAS_SGT)
            it.remove(WALLET_SKR_DOMAIN)
        }
    }

    private companion object {
        val PILL_ENABLED = booleanPreferencesKey("pill_enabled")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val WALKTHROUGH_SEEN = booleanPreferencesKey("walkthrough_seen")
        val RECENT_ON_HOME = booleanPreferencesKey("recent_on_home")
        val WALLET_ADDRESS = stringPreferencesKey("wallet_address")
        val SIGNED_IN = booleanPreferencesKey("wallet_signed_in")
        val WALLET_HAS_SGT = booleanPreferencesKey("wallet_has_sgt")
        val WALLET_SKR_DOMAIN = stringPreferencesKey("wallet_skr_domain")
    }
}
