package trade.scouter.app.ui.sandbox

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import trade.scouter.app.ScouterApp
import trade.scouter.app.data.PricesResponse
import trade.scouter.app.lab.LabLog

/** Live prices for the tokens mentioned in the Sandbox messages. One `/v1/prices` call. */
class SandboxViewModel(application: Application) : AndroidViewModel(application) {

    private val api = (application as ScouterApp).api

    private val _prices = MutableStateFlow<PricesResponse?>(null)
    val prices: StateFlow<PricesResponse?> = _prices.asStateFlow()

    init {
        refresh()
    }

    fun refresh() = viewModelScope.launch {
        try {
            _prices.value = api.prices(SANDBOX_MINTS.values.toSet())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LabLog.error("Sandbox prices", e) // chips just stay hidden
        }
    }
}
