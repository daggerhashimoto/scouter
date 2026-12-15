package trade.scouter.app.sheet

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import trade.scouter.app.BuildConfig
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp
import trade.scouter.app.scanner.query
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.alerts.ScouterSession

/**
 * Translucent half-sheet over whatever app is in front (Telegram, X, or Scouter itself).
 * Declared with its own `taskAffinity`, so a NEW_TASK launch from the pill or share sheet
 * doesn't pull Scouter's main task forward. `open` only for the debug-build
 * default-affinity variant used to compare task behavior on device.
 */
open class SheetActivity : ComponentActivity() {

    private val viewModel: SheetViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val presentation = SheetPresentation.from(intent)
        viewModel.present(presentation.hud) // no-op on recreation: the ViewModel keeps the current mode
        val request = SheetRequest.from(intent) {
            savedInstanceState == null && scouterApp.consumeClipboardScout()
        }
        if (savedInstanceState == null) {
            LabLog.log("Sheet opened: ${request.tokens.size} matches, readClipboard=${request.readClipboard}")
        }
        viewModel.start(request) // no-op on recreation unless the process was lost
        // While a fill is in flight (the Seed Vault prompt may stop this sheet), the pill stays away.
        if (BuildConfig.HAS_SCANNER) lifecycleScope.launch {
            viewModel.swap.map { it.filling }.distinctUntilChanged().collect(::holdPillForWallet)
        }
        // Where the receipt's primary button goes: decided by how this sheet was opened, not by later searches.
        val exit = receiptExit(request.source, ownTask = isTaskRoot)
        val app = scouterApp
        val vm = viewModel
        val editPicks: (() -> Unit)? = if (!BuildConfig.HAS_SCANNER && request.source == SheetRequest.SOURCE_SCREENSHOT && callingActivity != null) {
            {
                if (!vm.swap.value.busy) {
                    setResult(EDIT_SCREENSHOT)
                    exitRequests.intValue++
                }
            }
        } else null
        val intelActions = IntelActions(
            onEditPicks = editPicks,
            onPick = vm::pick,
            onShowPicker = vm::showPicker,
            onTimeframe = vm::setTimeframe,
            onRetry = vm::retry,
            onSearch = vm::search,
            onBack = vm::backToList,
            onPickRow = vm::pickFromList,
            onToggleAlert = vm::toggleAlert,
            onOpenUrl = ::openUrl,
        )
        val hudActions = HudActions(
            onEditPicks = editPicks,
            onExpand = vm::expand,
            onPickRow = vm::pickFromList,
            onBack = vm::backToList,
            onPickCandidate = vm::pick,
            onRetry = vm::retry,
            onSearch = vm::search,
        )
        val swapActions = SwapActions(
            onSide = vm::setSide,
            onQuoteAsset = vm::setQuoteAsset,
            onPreset = vm::setPreset,
            onCustomText = vm::setCustomText,
            onSubmitCustom = vm::submitCustom,
            onRequote = vm::quote,
            onPaperFill = vm::paperFill,
            onConnectWallet = { vm.connectWallet(this) },
            onSeedVault = { vm.prepareSeedVault(this) },
            onConfirm = { vm.confirmSeedVault(this) },
            onCancelConfirm = vm::cancelConfirm,
            onDismissReceipt = vm::dismissReceipt,
            onMax = vm::setMax,
            onShare = ::shareReceipt,
            onExit = { exitRequests.intValue++ },
            onScreenshotPicked = ::finish,
            onSolscan = ::openSolscan,
        )
        setContent {
            ScouterSession {
                val request by vm.request.collectAsStateWithLifecycle()
                val intel by vm.intel.collectAsStateWithLifecycle()
                val swap by vm.swap.collectAsStateWithLifecycle()
                val wallet by vm.walletAddress.collectAsStateWithLifecycle()
                val walletSkr by vm.walletSkrDomain.collectAsStateWithLifecycle()
                val list by vm.list.collectAsStateWithLifecycle()
                val expanded by vm.expanded.collectAsStateWithLifecycle()
                val bag by vm.bag.collectAsStateWithLifecycle()
                val watchingAlert by vm.watchingAlert.collectAsStateWithLifecycle()
                // A COPYCAT or DANGER verdict buzzes once per token, as it lands.
                val haptics = LocalHapticFeedback.current
                val badge = statusBadge(intel)
                LaunchedEffect(intel.mint, intel.hud != null, badge) {
                    if (vm.claimVerdictHaptic()) haptics.performHapticFeedback(HapticFeedbackType.Reject)
                }
                SheetHost(
                    expanded = expanded,
                    anchorY = presentation.anchorY,
                    tone = hudTone(request, intel),
                    onDismissed = ::close,
                    hud = { HudContent(request, intel, list, hudActions, bag) },
                    sheet = { drag -> TradeSheetContent(request, intel, list, swap, wallet, intelActions, swapActions, drag, bag, exit, walletSkrDomain = walletSkr, watchingAlert = watchingAlert) },
                    dismissRequest = exitRequests.intValue,
                    blurred = !request.practice && swap.confirming != null,
                )
                // Declared after the host's, so it wins: back from a token's details returns to its list.
                BackHandler(enabled = (request.token != null && request.tokens.size > 1) || (request.listing && list.nested)) { vm.backToList() }
                if (!request.practice) SeekerConnectDialogs(app.walletDialogs, darkTheme = true)
            }
        }
    }

    /** Bumped by the receipt's primary button: the host animates out, then [close]. */
    private val exitRequests = mutableIntStateOf(0)

    /** Closes the sheet. In its own task (pill, share), the task goes too, so the app underneath returns. */
    private fun close() {
        if (isTaskRoot) finishAndRemoveTask() else finish()
    }

    private var shareJob: Job? = null

    /** Renders the receipt image off the main thread, then opens the share sheet with it. */
    private fun shareReceipt(receipt: SwapReceipt) {
        if (shareJob?.isActive == true) return
        shareJob = lifecycleScope.launch {
            try {
                val snapshot = viewModel.swap.value.receiptSnapshot?.takeIf { it.receiptId == receipt.id }
                val context = this@SheetActivity
                val uri = withContext(Dispatchers.IO) {
                    val logo = ReceiptImage.loadLogo(context, snapshot?.logoUrl) // at most 1.5 s; null draws the monogram
                    ReceiptImage.uri(context, ReceiptImage.write(context, receipt, snapshot, logo))
                }
                if (isFinishing || viewModel.swap.value.receipt?.id != receipt.id) return@launch
                LabLog.log("Receipt image ready (paper=${receipt.paper} style=${ReceiptImage.style(context)} snapshot=${snapshot != null})")
                startActivity(ReceiptImage.shareIntent(uri, receiptShareText(receipt)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LabLog.error("Receipt share", e)
            }
        }
    }

    private fun openSolscan(signature: String) {
        openUrl(solscanUrl(signature))
    }

    private fun openUrl(url: String) {
        if (!url.startsWith("https://")) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (e: ActivityNotFoundException) {
            LabLog.error("Open URL", e)
        }
    }

    /**
     * Clipboard mode reads the clipboard here, once: Android only lets the app whose window has
     * focus read it. Never in the background, never on a timer, never logged.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && viewModel.request.value.readClipboard) {
            // Post once so Android 10-12 focus propagation finishes before reading primaryClip.
            window.decorView.post {
                if (!isFinishing && !isDestroyed && hasWindowFocus() && viewModel.request.value.readClipboard) {
                    viewModel.onClipboard(readClipboardText())
                }
            }
        }
    }

    private fun readClipboardText(): CharSequence? = try {
        val clipboard = getSystemService(ClipboardManager::class.java)
        val locked = !BuildConfig.HAS_SCANNER && getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked
        if (locked || clipboard == null || !canReadScoutClip(clipboard.primaryClipDescription)) {
            null
        } else {
            // A second app could replace the clip between the metadata and content calls.
            val item = clipboard.primaryClip?.takeIf { it.itemCount > 0 && canReadScoutClip(it.description) }?.getItemAt(0)
            if (BuildConfig.HAS_SCANNER) {
                (item?.text ?: item?.uri?.toString() ?: item?.coerceToText(this))?.take(MAX_SCOUT_TEXT)
            } else {
                // Never dereference a clipboard URI or parse a truncated mint as a new address.
                item?.text?.takeIf { it.length <= MAX_SCOUT_TEXT }
            }
        }
    } catch (e: SecurityException) { // no focus after all, or a restricted profile
        LabLog.log("Clipboard read refused: ${e::class.simpleName}")
        null
    }

    /** The pill hides while a sheet is on screen and comes back when none is (see [OverlayController.onSheetShown]). */
    override fun onStart() {
        super.onStart()
        scouterApp.scanner?.onSheetShown()
        viewModel.refreshBalanceIfNeeded()
    }

    override fun onStop() {
        super.onStop()
        scouterApp.scanner?.onSheetHidden()
    }

    private var pillHeld = false

    private fun holdPillForWallet(hold: Boolean) {
        if (!BuildConfig.HAS_SCANNER || hold == pillHeld) return
        pillHeld = hold
        scouterApp.scanner?.holdForWallet(hold)
    }

    override fun onDestroy() {
        holdPillForWallet(false)
        super.onDestroy()
        if (!isChangingConfigurations) LabLog.log("Sheet closed: ${javaClass.simpleName} task=$taskId")
    }

    companion object {
        internal const val EDIT_SCREENSHOT = Activity.RESULT_FIRST_USER

        /** Forward only recognized tokens or a recovery hint. Never keep a whole post or clipboard. */
        internal fun textIntent(context: Context, text: CharSequence?, source: String): Intent {
            val tokens = selectedTokens(text)
            return tokensIntent(context, tokens.map { it.query }, source).apply {
                if (tokens.isEmpty()) putExtra(SheetRequest.EXTRA_ISSUE, inputIssue(text).name)
            }
        }

        /** One token. [hud] opens the compact card (Sandbox); false opens the trade sheet (search, Spotted). */
        fun intent(
            context: Context,
            query: String,
            source: String,
            activity: Class<out Activity> = SheetActivity::class.java,
            hud: Boolean = false,
        ): Intent = Intent(context, activity)
            .putExtra(SheetRequest.EXTRA_QUERY, query)
            .putExtra(SheetRequest.EXTRA_SOURCE, source)
            .putExtra(SheetPresentation.EXTRA_PRESENTATION, if (hud) SheetPresentation.HUD else SheetPresentation.SHEET)

        /** The tokens on screen, in order, as a HUD beside the pill at [anchorY] (px on screen). */
        fun tokensIntent(
            context: Context,
            queries: List<String>,
            source: String,
            activity: Class<out Activity> = SheetActivity::class.java,
            anchorY: Int? = null,
        ): Intent = Intent(context, activity)
            .putExtra(SheetRequest.EXTRA_QUERIES, queries.toTypedArray())
            .putExtra(SheetRequest.EXTRA_SOURCE, source)
            .putExtra(SheetPresentation.EXTRA_PRESENTATION, SheetPresentation.HUD)
            .apply { anchorY?.let { putExtra(SheetPresentation.EXTRA_ANCHOR_Y, it) } }

        /** Quick Scout or the empty pill. Arm once with [trade.scouter.app.ScouterApp.armClipboardScout]. */
        fun clipboardIntent(context: Context, activity: Class<out Activity> = SheetActivity::class.java, anchorY: Int? = null): Intent =
            Intent(context, activity)
                .putExtra(SheetRequest.EXTRA_SOURCE, SheetRequest.SOURCE_CLIPBOARD)
                .putExtra(SheetPresentation.EXTRA_PRESENTATION, SheetPresentation.HUD)
                .apply { anchorY?.let { putExtra(SheetPresentation.EXTRA_ANCHOR_Y, it) } }
    }
}

/** Check metadata first. Standard accepts direct text and never loads clipboard URIs. */
internal fun canReadScoutClip(description: ClipDescription?): Boolean {
    if (description == null || description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true) return false
    return description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
        description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) ||
        (BuildConfig.HAS_SCANNER && description.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST))
}
