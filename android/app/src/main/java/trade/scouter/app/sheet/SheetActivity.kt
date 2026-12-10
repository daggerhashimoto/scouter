package trade.scouter.app.sheet

import android.app.Activity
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
        val request = SheetRequest.from(intent)
        if (savedInstanceState == null) {
            scouterApp.overlay.onSheetOpened()
            LabLog.log(
                "Sheet opened: ${javaClass.simpleName} task=$taskId root=$isTaskRoot " +
                    "source=${request.source} token=${request.token?.key ?: "none"}",
            )
        }
        viewModel.start(request.token)
        val app = scouterApp
        val vm = viewModel
        val intelActions = IntelActions(
            onPick = vm::pick,
            onShowPicker = vm::showPicker,
            onTimeframe = vm::setTimeframe,
            onRetry = vm::retry,
            onOpen = vm::open,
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
    }
}
