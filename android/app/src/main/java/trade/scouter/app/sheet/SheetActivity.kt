package trade.scouter.app.sheet

import android.app.Activity
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp
import trade.scouter.app.ui.theme.ScouterTheme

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
        if (savedInstanceState == null) {
            // Only a fresh launch may consume the pill's clipboard arm; a recreated sheet keeps its ViewModel.
            val request = SheetRequest.from(intent, scouterApp::consumeClipboardScout)
            scouterApp.overlay.onSheetOpened()
            LabLog.log(
                "Sheet opened: ${javaClass.simpleName} task=$taskId root=$isTaskRoot source=${request.source} " +
                    "token=${request.token?.key ?: "none"} readClipboard=${request.readClipboard}",
            )
            viewModel.start(request)
        } else {
            viewModel.start(SheetRequest.from(intent)) // no-op unless the process was recreated
        }
        val app = scouterApp
        val vm = viewModel
        val intelActions = IntelActions(
            onPick = vm::pick,
            onShowPicker = vm::showPicker,
            onTimeframe = vm::setTimeframe,
            onRetry = vm::retry,
            onOpen = vm::open,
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
            onSeedVault = { vm.prepareSeedVault(this) },
            onConfirm = { vm.confirmSeedVault(this) },
            onCancelConfirm = vm::cancelConfirm,
            onDismissReceipt = vm::dismissReceipt,
        )
        setContent {
            ScouterTheme {
                val request by vm.request.collectAsStateWithLifecycle()
                val intel by vm.intel.collectAsStateWithLifecycle()
                val swap by vm.swap.collectAsStateWithLifecycle()
                val wallet by vm.walletAddress.collectAsStateWithLifecycle()
                HalfSheet(onDismissed = ::finish) {
                    SheetContent(request, intel, intelActions) {
                        SwapSection(swap, intel.asset, wallet, swapActions)
                    }
                }
                SeekerConnectDialogs(app.walletDialogs, darkTheme = true)
            }
        }
    }

    /**
     * Clipboard mode reads the clipboard here, once: Android only lets the app whose window has
     * focus read it. Never in the background, never on a timer, never logged.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && viewModel.request.value.readClipboard) viewModel.onClipboard(readClipboardText())
    }

    private fun readClipboardText(): CharSequence? = try {
        val clipboard = getSystemService(ClipboardManager::class.java)
        val description = clipboard?.primaryClipDescription
        // Skip anything the source app marked sensitive (passwords, OTPs; Android 13+).
        if (description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true) {
            null
        } else {
            clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.take(MAX_SCOUT_TEXT)
        }
    } catch (e: SecurityException) { // no focus after all, or a restricted profile
        LabLog.log("Clipboard read refused: ${e::class.simpleName}")
        null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            scouterApp.overlay.onSheetClosed()
            LabLog.log("Sheet closed: ${javaClass.simpleName} task=$taskId")
        }
    }

    companion object {
        fun intent(
            context: Context,
            query: String,
            source: String,
            activity: Class<out Activity> = SheetActivity::class.java,
        ): Intent = Intent(context, activity)
            .putExtra(SheetRequest.EXTRA_QUERY, query)
            .putExtra(SheetRequest.EXTRA_SOURCE, source)

        /** The pill with no fresh detection: the sheet scouts the clipboard. Arm it with [trade.scouter.app.ScouterApp.armClipboardScout]. */
        fun clipboardIntent(context: Context, activity: Class<out Activity> = SheetActivity::class.java): Intent =
            Intent(context, activity).putExtra(SheetRequest.EXTRA_SOURCE, SheetRequest.SOURCE_CLIPBOARD)
    }
}
