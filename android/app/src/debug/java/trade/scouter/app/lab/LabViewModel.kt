package trade.scouter.app.lab

import android.app.Application
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.funkatronics.encoders.Base58
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerSignInPayload
import com.solanamobile.seekerconnect.StoredAuthorization
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.BuildConfig
import trade.scouter.app.ScouterApp
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.sheet.DefaultAffinitySheetActivity
import trade.scouter.app.sheet.SheetActivity
import java.time.Instant
import kotlin.io.encoding.Base64

data class DeviceFacts(
    val summary: String = "",
    val overlayGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val accessibilityConnected: Boolean = false,
)

data class LabUiState(
    val facts: DeviceFacts = DeviceFacts(),
    val inputMint: String = LabViewModel.SOL_MINT,
    val outputMint: String = LabViewModel.USDC_MINT,
    val amount: String = "12000000",
    val busy: Boolean = false,
    val defaultAffinitySheet: Boolean = false,
)

class LabViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ScouterApp
    private val seekerConnect = app.seekerConnect

    private val _state = MutableStateFlow(
        LabUiState(
            defaultAffinitySheet = app.scanner?.sheetActivity == DefaultAffinitySheetActivity::class.java,
        ),
    )
    val state: StateFlow<LabUiState> = _state.asStateFlow()
    val authorization: StateFlow<StoredAuthorization?> = seekerConnect.authorization
    val overlayRunning: StateFlow<Boolean> = app.scanner?.running ?: MutableStateFlow(false)
    private val address: String? get() = authorization.value?.accounts?.firstOrNull()?.address

    init {
        viewModelScope.launch { seekerConnect.restore() }
    }

    // --- 1. Device facts ---

    fun refreshDeviceFacts() {
        val facts = DeviceFacts(
            summary = "SDK ${Build.VERSION.SDK_INT} (Android ${Build.VERSION.RELEASE}), " +
                "${Build.MANUFACTURER} ${Build.MODEL}, wallet=${seekerConnect.walletAvailability()}",
            overlayGranted = BuildConfig.HAS_SCANNER && Settings.canDrawOverlays(app),
            accessibilityEnabled = app.scanner?.accessibilityEnabled == true,
            accessibilityConnected = app.scanner?.accessibilityConnected == true,
        )
        _state.update { it.copy(facts = facts) }
        LabLog.log(
            "Device: ${facts.summary}; flavor=${if (BuildConfig.HAS_SCANNER) "scanner" else "store"} overlay=${facts.overlayGranted} a11yEnabled=${facts.accessibilityEnabled} " +
                "a11yConnected=${facts.accessibilityConnected} api=${BuildConfig.SCOUTER_API_BASE_URL}",
        )
    }

    // --- 2. Wallet ---

    fun connect(host: ComponentActivity) = run(host, "Connect") {
        logAuthorization(seekerConnect.connect(host))
    }

    fun signIn(host: ComponentActivity) = run(host, "SIWS signIn") {
        val result = seekerConnect.signIn(host, SeekerSignInPayload(statement = "Scouter Lab sign-in"))
        LabLog.log("SIWS ok: address=${result.address} signature=${Base58.encodeToString(result.signature).take(16)}…")
        LabLog.log("SIWS message: ${result.signedMessage.decodeToString().replace('\n', ' ')}")
        seekerConnect.authorization.value?.let(::logAuthorization)
    }

    fun signMessage(host: ComponentActivity) = run(host, "signMessages") {
        val address = checkNotNull(address) { "Connect a wallet first" }
        val message = "Scouter Lab ${Instant.now()}".encodeToByteArray()
        val signed = seekerConnect.signMessages(host, listOf(address), listOf(message)).single()
        LabLog.log("signMessages ok: ${signed.size} bytes returned")
    }

    fun disconnect() = viewModelScope.launch {
        seekerConnect.disconnect()
        LabLog.log("Disconnected")
    }

    fun checkIdentity() = viewModelScope.launch {
        val addr = address ?: return@launch LabLog.log("Identity: connect a wallet first")
        try {
            val r = app.api.identity(addr)
            LabLog.log("Identity: hasSgt=${r.hasSgt} skr=${r.skrDomain ?: "none"} partial=${r.partial} stale=${r.stale}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LabLog.error("Identity", e)
        }
    }

    fun pingWorker() = viewModelScope.launch {
        try {
            LabLog.log("Health: ${app.api.health().take(300)}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LabLog.error("Health", e)
        }
    }

    private fun logAuthorization(auth: StoredAuthorization) {
        val caps = auth.capabilities
        LabLog.log("Authorized: ${auth.accounts.joinToString { it.address }} walletUriBase=${auth.walletUriBase}")
        LabLog.log(
            "Capabilities: features=${caps.features} txVersions=${caps.supportedTransactionVersions} " +
                "maxTx=${caps.maxTransactionsPerRequest} maxMsg=${caps.maxMessagesPerRequest} " +
                "signAndSend=${caps.supportsSignAndSendTransactions}",
        )
    }

    // --- 3. Swap spike ---

    fun updateSwap(inputMint: String? = null, outputMint: String? = null, amount: String? = null) {
        _state.update {
            it.copy(
                inputMint = inputMint ?: it.inputMint,
                outputMint = outputMint ?: it.outputMint,
                amount = amount ?: it.amount,
            )
        }
    }

    /** `/order` → wallet `signTransactions` → (if [execute]) `/execute`. Go/no-go is the signing step. */
    fun swap(host: ComponentActivity, execute: Boolean) = run(host, if (execute) "Swap" else "Sign-only swap") {
        val taker = checkNotNull(address) { "Connect a wallet first" }
        val s = _state.value
        val order = app.api.swapOrder(s.inputMint.trim(), s.outputMint.trim(), s.amount.trim().toBigInteger(), taker)
        LabLog.log(
            "Order: router=${order.router} errorCode=${order.errorCode} errorMessage=${order.errorMessage} " +
                "in=${order.inAmount} out=${order.outAmount} requestId=${order.requestId}",
        )
        LabLog.log("fairPrice=${order.fairPrice}")

        val transaction = order.transaction?.takeIf { it.isNotBlank() }
        val requestId = order.requestId
        if (transaction == null || requestId == null) {
            val shapeHint = if (order == SwapOrder()) " Every field decoded as null: response shape doesn't match SwapOrder." else ""
            LabLog.log("Order has no transaction or requestId; nothing to sign.$shapeHint")
            return@run
        }
        val unsigned = Base64.decode(transaction)
        LabLog.log("Unsigned tx ${unsigned.size} bytes → wallet signTransactions")
        val signed = seekerConnect.signTransactions(host, listOf(unsigned)).single()
        LabLog.log("Wallet signed: ${signed.size} bytes")
        if (!execute) {
            LabLog.log("Sign-only: not executing")
            return@run
        }
        val result = app.api.swapExecute(Base64.encode(signed), requestId)
        LabLog.log("Execute: status=${result.status} code=${result.code} signature=${result.signature} error=${result.error}")
    }

    // --- 4. Overlay spike ---

    /** Starts or stops the scanner service, the pill's only host, and saves it as the "Start pill" setting. */
    fun setOverlay(on: Boolean) {
        val scanner = app.scanner ?: return
        app.scope.launch { app.settings.setPillEnabled(on) }
        if (on) {
            if (!scanner.startPill()) LabLog.log("PillService not started: overlay permission missing or start refused")
        } else {
            scanner.stopPill()
        }
    }

    fun setDefaultAffinitySheet(on: Boolean) {
        val scanner = app.scanner ?: return
        scanner.sheetActivity = if (on) DefaultAffinitySheetActivity::class.java else SheetActivity::class.java
        _state.update { it.copy(defaultAffinitySheet = on) }
        LabLog.log("Pill opens ${scanner.sheetActivity.simpleName}")
    }

    // --- 5. Accessibility spike ---

    fun dumpTrees() {
        app.scanner?.dumpTrees(TREE_DUMPS) ?: return
        LabLog.log("Dumping the next $TREE_DUMPS scanned trees (structure and lengths only)")
    }

    /** Runs a wallet/network step in the host's scope and logs every failure with its class. */
    private fun run(host: ComponentActivity, what: String, block: suspend () -> Unit) = host.lifecycleScope.launch {
        _state.update { it.copy(busy = true) }
        LabLog.log("$what…")
        try {
            block()
        } catch (e: CancellationException) {
            LabLog.log("$what cancelled")
            throw e
        } catch (e: SeekerConnectException) {
            LabLog.log("$what FAILED: SeekerConnectException code=${e.code}: ${e.message} cause=${e.cause}")
        } catch (e: Exception) {
            LabLog.error(what, e)
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    companion object {
        const val SOL_MINT = "So11111111111111111111111111111111111111112"
        const val USDC_MINT = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"
        private const val TREE_DUMPS = 5
    }
}
