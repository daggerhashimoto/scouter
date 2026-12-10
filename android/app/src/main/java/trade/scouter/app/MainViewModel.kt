package trade.scouter.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerSignInPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.lab.LabLog
import trade.scouter.app.ui.components.shortAddress

data class WalletUiState(
    val address: String? = null,
    val signedIn: Boolean = false,
    val isLoading: Boolean = false,
    val message: String? = null,
)

private data class WalletActivity(val isLoading: Boolean = false, val message: String? = null)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScouterApp
    private val seekerConnect = app.seekerConnect
    private val settings = app.settings

    private val activity = MutableStateFlow(WalletActivity())

    /** Address and SIWS state come from DataStore, so the chip shows at once on the next launch. */
    val uiState: StateFlow<WalletUiState> =
        combine(settings.walletAddress, settings.signedIn, activity) { address, signedIn, a ->
            WalletUiState(address, signedIn && address != null, a.isLoading, a.message)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, WalletUiState())

    init {
        // Mirror a live authorization into DataStore. The flow starts at null before restore()
        // finishes, so a null here never clears anything; only restore() and disconnect() do.
        seekerConnect.authorization
            .onEach { auth -> auth?.accounts?.firstOrNull()?.address?.let { settings.setWallet(it) } }
            .launchIn(viewModelScope)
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

    fun disconnect() = viewModelScope.launch {
        perform {
            try {
                seekerConnect.disconnect()
            } finally {
                settings.clearWallet() // forget the chip even if the wallet session is already gone
            }
            "Disconnected"
        }
    }

    private suspend fun perform(action: suspend () -> String?) {
        activity.update { it.copy(isLoading = true, message = null) }
        try {
            val message = action()
            activity.update { it.copy(message = message) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SeekerConnectException) {
            LabLog.log("Wallet FAILED: ${e.code}: ${e.message}")
            activity.update { it.copy(message = walletMessage(e.code)) }
        } catch (e: Exception) {
            LabLog.error("Wallet", e)
            activity.update { it.copy(message = "Something went wrong with the wallet. Try again.") }
        } finally {
            activity.update { it.copy(isLoading = false) }
        }
    }

    private companion object {
        const val SIWS_STATEMENT = "Sign in to Scouter"
    }
}

/** Plain message for a Seeker Connect failure. A cancel is not an error, just a note. */
fun walletMessage(code: SeekerConnectException.Code): String = when (code) {
    SeekerConnectException.Code.NO_WALLET_FOUND -> "No wallet app found. Set up your Seeker wallet first."
    SeekerConnectException.Code.ASSOCIATION_FAILED -> "Couldn't reach the wallet app. Try again."
    SeekerConnectException.Code.AUTHORIZATION_DECLINED,
    SeekerConnectException.Code.REQUEST_DECLINED,
    -> "Declined in the wallet."
    SeekerConnectException.Code.SESSION_CLOSED,
    SeekerConnectException.Code.CANCELLED,
    -> "Cancelled."
    SeekerConnectException.Code.WALLET_ERROR -> "The wallet reported an error. Try again."
}
