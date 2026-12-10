package trade.scouter.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerSignInPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.ui.components.shortAddress

data class WalletUiState(
    val address: String? = null,
    val signedIn: Boolean = false,
    val isLoading: Boolean = false,
    val message: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val seekerConnect = (application as ScouterApp).seekerConnect

    private val _uiState = MutableStateFlow(WalletUiState())
    val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()

    init {
        seekerConnect.authorization
            .onEach { authorization ->
                val address = authorization?.accounts?.firstOrNull()?.address
                _uiState.update { it.copy(address = address, signedIn = it.signedIn && address != null) }
            }
            .launchIn(viewModelScope)
        viewModelScope.launch { seekerConnect.restore() }
    }

    // Wallet calls run in the host's scope, as the Seeker Connect template does: the host must outlive them.
    fun connect(host: ComponentActivity) = host.lifecycleScope.launch {
        perform { seekerConnect.connect(host); null }
    }

    /** Sign In With Solana; connects in the same wallet session when not yet connected. */
    fun signIn(host: ComponentActivity) = host.lifecycleScope.launch {
        perform {
            val result = seekerConnect.signIn(host, SeekerSignInPayload(statement = SIWS_STATEMENT))
            _uiState.update { it.copy(signedIn = true) }
            "Signed in as ${result.address.shortAddress()}"
        }
    }

    fun disconnect() = viewModelScope.launch {
        perform { seekerConnect.disconnect(); null }
    }

    private suspend fun perform(action: suspend () -> String?) {
        _uiState.update { it.copy(isLoading = true, message = null) }
        try {
            val message = action()
            _uiState.update { it.copy(message = message) }
        } catch (e: SeekerConnectException) {
            _uiState.update { it.copy(message = "Failed: ${e.code}") }
        } finally {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    private companion object {
        const val SIWS_STATEMENT = "Sign in to Scouter"
    }
}
