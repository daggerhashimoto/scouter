package trade.scouter.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.solanamobile.seekerconnect.SeekerSignInPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.data.WorkerException
import trade.scouter.app.lab.LabLog
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.USDC_MINT
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.wallet.logWalletFailure
import trade.scouter.app.wallet.walletMessage
import java.io.IOException

data class WalletPortfolio(
    val totalValueUsd: Double? = null,
    val totalHoldings: Int? = null,
    val solBalance: Double? = null,
    val usdcBalance: Double? = null,
    val stale: Boolean = false,
)

data class WalletUiState(
    val address: String? = null,
    val signedIn: Boolean = false,
    val hasSgt: Boolean = false,
    val skrDomain: String? = null,
    val portfolio: WalletPortfolio? = null,
    val isLoading: Boolean = false,
    val message: String? = null,
)

private data class WalletActivity(val isLoading: Boolean = false, val message: String? = null)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScouterApp
    private val seekerConnect = app.seekerConnect
    private val settings = app.settings

    private val activity = MutableStateFlow(WalletActivity())
    private val portfolio = MutableStateFlow<Pair<String, WalletPortfolio>?>(null)

    /** Address, SIWS and Seeker identity come from DataStore, so the card shows at once on the next launch. */
    val uiState: StateFlow<WalletUiState> =
        combine(
            combine(settings.walletAddress, settings.signedIn, settings.walletHasSgt, settings.walletSkrDomain) { a, s, sgt, skr ->
                WalletUiState(address = a, signedIn = s && a != null, hasSgt = sgt && a != null, skrDomain = if (a != null) skr else null)
            },
            portfolio,
            activity,
        ) { base, port, a ->
            base.copy(
                portfolio = port?.takeIf { it.first == base.address }?.second,
                isLoading = a.isLoading,
                message = a.message,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, WalletUiState())

    init {
        // Mirror a live authorization into DataStore. The flow starts at null before restore()
        // finishes, so a null here never clears anything; only restore() and disconnect() do.
        seekerConnect.authorization
            .onEach { auth ->
                val address = auth?.accounts?.firstOrNull()?.address ?: return@onEach
                try {
                    settings.setWallet(address)
                } catch (_: IOException) {
                    activity.update { it.copy(message = "Couldn’t save the wallet on this device.") }
                }
            }
            .launchIn(viewModelScope)
        // Fetch Seeker Genesis Token + `.skr` domain + CoinGecko Analyst portfolio whenever a wallet is connected.
        viewModelScope.launch {
            settings.walletAddress.distinctUntilChanged().collectLatest { addr ->
                if (addr == null) {
                    portfolio.value = null
                } else {
                    launch { refreshIdentity(addr) }
                    launch { refreshPortfolio(addr) }
                }
            }
        }
        viewModelScope.launch {
            try {
                if (seekerConnect.restore() == null) settings.clearWallet()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LabLog.error("Wallet restore", e) // keep the saved chip; the next action reconnects
            }
        }
    }

    private suspend fun refreshIdentity(address: String) {
        try {
            val id = app.walletIdentity.get(address)
            if (id.stale) return // keep the last confirmed identity
            settings.setWalletIdentity(address, id.hasSgt, id.skrDomain, id.partial)
            // Log status only: never log the wallet address or resolved .skr domain.
            LabLog.log("Wallet identity: sgt=${id.hasSgt} hasSkr=${id.skrDomain != null} partial=${id.partial}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Failure kind only: Ktor exception messages can carry the request URL (and so the address).
            LabLog.log("Wallet identity failed: ${(e as? WorkerException)?.code ?: e.javaClass.simpleName}")
        }
    }

    // Wallet calls run in the host's scope, as the Seeker Connect template does: the host must outlive them.
    fun connect(host: ComponentActivity) = host.lifecycleScope.launch {
        perform {
            val auth = seekerConnect.connect(host)
            auth.accounts.firstOrNull()?.address?.let { "Connected ${it.shortAddress()}" }
        }
    }

    /** Sign In With Solana; connects in the same wallet session when not yet connected. */
    fun signIn(host: ComponentActivity) = host.lifecycleScope.launch {
        perform {
            val result = seekerConnect.signIn(host, SeekerSignInPayload(statement = SIWS_STATEMENT))
            settings.setSignedIn(result.address)
            "Signed in as ${result.address.shortAddress()}"
        }
    }

    private suspend fun refreshPortfolio(address: String) {
        try {
            val res = app.api.wallet(address, listOf(SOL_MINT, USDC_MINT))
            if (!res.available) return
            val byMint = res.tokens.associateBy { it.mint }
            val summary = WalletPortfolio(
                totalValueUsd = res.totalValueUsd?.takeIf { it.isFinite() && it >= 0.0 },
                totalHoldings = res.totalHoldings?.takeIf { it >= 0 },
                solBalance = byMint[SOL_MINT]?.amount?.takeIf { it.isFinite() && it >= 0.0 },
                usdcBalance = byMint[USDC_MINT]?.amount?.takeIf { it.isFinite() && it >= 0.0 },
                stale = res.stale,
            )
            portfolio.value = address to summary
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LabLog.log("Wallet portfolio failed: ${(e as? WorkerException)?.code ?: e.javaClass.simpleName}")
        }
    }

    fun disconnect() = viewModelScope.launch {
        perform {
            try {
                seekerConnect.disconnect()
            } finally {
                app.walletIdentity.clear()
                app.walletBags.refresh()
                portfolio.value = null
                settings.clearWallet() // forget the chip even if the wallet session is already gone
            }
            "Disconnected"
        }
    }

    private suspend fun perform(action: suspend () -> String?) {
        if (activity.value.isLoading) return
        activity.update { it.copy(isLoading = true, message = null) }
        try {
            val message = action()
            activity.update { it.copy(message = message) }
        } catch (e: CancellationException) {
            throw e // coroutine cancellation; a wallet cancel arrives as SeekerConnectException
        } catch (e: Exception) {
            logWalletFailure("Wallet", e)
            activity.update { it.copy(message = walletMessage(e, app.walletKind()).text) } // Home shows every message muted
        } finally {
            activity.update { it.copy(isLoading = false) }
        }
    }

    private companion object {
        const val SIWS_STATEMENT = "Sign in to Scouter"
    }
}
