package trade.scouter.app

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import trade.scouter.app.alerts.PriceAlertStore
import trade.scouter.app.data.ScouterApi
import trade.scouter.app.data.SettingsStore
import trade.scouter.app.data.SpottedStore
import trade.scouter.app.data.WorkerException
import trade.scouter.app.data.createHttpClient
import trade.scouter.app.lab.LabLog
import trade.scouter.app.overlay.OverlayController
import trade.scouter.app.scanner.Detection
import trade.scouter.app.scanner.ScouterAccessibilityService
import trade.scouter.app.sheet.ResolveCache
import trade.scouter.app.sheet.WalletBagCache
import trade.scouter.app.swap.PaperFillStore
import trade.scouter.app.wallet.QuietCancelPresenter
import trade.scouter.app.wallet.WalletIdentityCache
import trade.scouter.app.wallet.WalletKind
import java.io.File

/** App-scoped singletons. Everything is lazy: the base context isn't attached at construction. */
class ScouterApp : Application() {

    /** Seeker Connect's presenter; every activity that hosts wallet calls draws `SeekerConnectDialogs(walletDialogs)`. */
    val walletDialogs = SeekerConnectDialogState()

    val seekerConnect: SeekerConnect<ComponentActivity> by lazy {
        SeekerConnect(
            SeekerConnectConfig(identity = IDENTITY, chain = CHAIN),
            MwaSeekerLink(this),
            SharedPreferencesAuthorizationCache(this),
            QuietCancelPresenter(walletDialogs),
        )
    }

    private val _walletKind by lazy {
        val likelySeeker = Build.MODEL.contains("Seeker", ignoreCase = true) ||
            Build.MANUFACTURER.contains("Solana", ignoreCase = true)
        MutableStateFlow(if (likelySeeker) WalletKind.SEED_VAULT else WalletKind.OTHER)
    }

    /** Cached wallet kind, refreshed off the main thread so PackageManager IPC never stalls UI. */
    val walletKindFlow: StateFlow<WalletKind> get() = _walletKind.asStateFlow()

    /** Seed Vault on a Seeker, a neutral "wallet" elsewhere. Never blocks the main thread. */
    fun walletKind(): WalletKind = _walletKind.value

    /** Re-queries MWA wallet availability on IO (PackageManager IPC can block for seconds after an install). */
    fun refreshWalletKind() {
        scope.launch(Dispatchers.IO) {
            runCatching { WalletKind.of(seekerConnect.walletAvailability()) }
                .onSuccess { _walletKind.value = it }
        }
    }

    val httpClient by lazy { createHttpClient() }
    val api by lazy { ScouterApi(httpClient, BuildConfig.SCOUTER_API_BASE_URL) }
    val settings by lazy { SettingsStore(this) }

    /** "Your bag": one shared whole-wallet answer per 30 s, prefetched when a sheet opens. Main thread only. */
    val walletBags by lazy { WalletBagCache(scope, api::wallet) }

    /** Seeker identity (SGT + `.skr` domain): one answer per address per 10 min. Main thread only. */
    val walletIdentity by lazy { WalletIdentityCache(scope, api::identity) }

    /**
     * `/v1/resolve` answers for 10 minutes, shared by the pill's copycat warning and the sheet's
     * token list; looked up in spaced `/v1/resolve/batch` calls. Main thread only.
     */
    val resolves by lazy {
        ResolveCache(
            scope,
            fetch = { api.resolveBatch(it).results },
            now = SystemClock::elapsedRealtime,
            // The failure kind only: a client exception's message can carry the request URL, and so the queries.
            onError = { LabLog.log("Resolve batch failed: ${(it as? WorkerException)?.code ?: it.javaClass.simpleName}") },
        )
    }

    /** Simulated fills from the sheet's default Paper executor. */
    val paperFills by lazy { PaperFillStore(File(filesDir, "paper_fills.json")) }

    /** Tokens the sheet loaded intel for, with the price at first sight (the Spotted tab). */
    val spotted by lazy { SpottedStore(File(filesDir, "spotted.json")) }

    /** Active price-move watch alerts evaluated periodically against CoinGecko `/v1/prices`. */
    val alerts by lazy { PriceAlertStore(File(filesDir, "price_alerts.json")) }

    /** App-lifetime work that must outlive a service or activity (e.g. the pill's Stop action persisting). */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * Tokens the accessibility service (scanner flavor) matched on screen; the pill shows the
     * latest. Never emits in the store flavor. Hot; nothing is replayed or persisted.
     */
    val detections = MutableSharedFlow<Detection>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** The running accessibility service (scanner flavor), or null while it is disabled. */
    val accessibilityService = MutableStateFlow<ScouterAccessibilityService?>(null)

    val overlay by lazy { OverlayController(this) }

    /**
     * One-shot permission for the next sheet to read the clipboard. Only the pill sets it, so
     * another app can't use the exported sheet to trigger a clipboard read. Main thread only.
     */
    private var clipboardScoutArmed = false

    fun armClipboardScout() {
        clipboardScoutArmed = true
    }

    fun consumeClipboardScout(): Boolean = clipboardScoutArmed.also { clipboardScoutArmed = false }

    companion object {
        val IDENTITY = DappIdentity("Scouter", "https://scouter.trade", "favicon.ico")
        const val CHAIN = "solana:mainnet"
    }
}

val Context.scouterApp: ScouterApp get() = applicationContext as ScouterApp
