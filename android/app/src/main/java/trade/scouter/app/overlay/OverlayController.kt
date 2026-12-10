package trade.scouter.app.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import trade.scouter.app.ScouterApp
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scanner.ScreenTokensHub
import trade.scouter.app.scanner.query
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest

/**
 * Owns the edge pill: state, window and taps. [PillService] is its only host in both flavors:
 * the foreground service keeps the process alive, and the window is a `TYPE_APPLICATION_OVERLAY`
 * (needs the overlay permission, which is also the background-activity-launch exemption the
 * tap relies on). The pill follows [ScreenTokensHub]: the scanner flavor's accessibility service
 * publishes the tokens on screen there; in `store` only the debug Lab does. Main thread only.
 */
class OverlayController(private val app: ScouterApp) {

    /** Activity the pill opens; the Lab swaps in a default-affinity variant to compare task behavior. */
    var sheetActivity: Class<out Activity> = SheetActivity::class.java

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val state = PillState()
    private var label by mutableStateOf<String?>(null)
    private var count by mutableIntStateOf(0)
    private var flash by mutableIntStateOf(0)
    private var pillY = 400

    private var host: Context? = null
    private var window: PillWindow? = null
    private var openSheets = 0
    private var tokensJob: Job? = null
    private val scope = MainScope()
    private val handler = Handler(Looper.getMainLooper())
    private val tuck = Runnable { refreshLabel() }
    private val launchWatchdog = Runnable {
        if (openSheets == 0) {
            app.consumeClipboardScout() // the launch failed: don't leave the clipboard arm for a later intent
            LabLog.log("Pill: no sheet onCreate within 2 s. Background launch likely blocked.")
        }
    }

    /** Shows the pill in [host]'s context; returns false without the overlay permission. */
    fun start(host: Context): Boolean {
        if (_running.value) return true
        if (!Settings.canDrawOverlays(app)) {
            LabLog.log("Overlay: needs the overlay permission")
            return false
        }
        this.host = host
        _running.value = true
        tokensJob = scope.launch {
            ScreenTokensHub.state.collect {
                if (state.onSnapshot(it, SystemClock.elapsedRealtime())) flash++
                refreshLabel()
            }
        }
        if (openSheets == 0) attach()
        return true
    }

    fun stop() {
        _running.value = false
        tokensJob?.cancel()
        handler.removeCallbacks(tuck)
        detach()
        host = null
        openSheets = 0 // a sheet left alive in its hidden task (Home pressed) must not block the next start
        state.clear()
        label = null
        count = 0
    }

    /** Called by every sheet (HUD or trade sheet) on open: the pill must not overlap it or the wallet prompt. */
    fun onSheetOpened() {
        openSheets++
        handler.removeCallbacks(launchWatchdog)
        detach()
    }

    fun onSheetClosed() {
        openSheets = (openSheets - 1).coerceAtLeast(0)
        if (_running.value && openSheets == 0) attach()
    }

    /** Shows the current label and count, and schedules the tuck. */
    private fun refreshLabel() {
        val now = SystemClock.elapsedRealtime()
        label = state.label(now)
        count = state.count
        handler.removeCallbacks(tuck)
        if (label != null) handler.postDelayed(tuck, PillState.LABEL_MS)
    }

    private fun attach() {
        if (window != null) return
        val host = host ?: return
        if (!Settings.canDrawOverlays(app)) {
            LabLog.log("Overlay: permission revoked, stopping the pill")
            PillService.stop(app)
            return
        }
        val pill = PillWindow(host, TYPE_APPLICATION_OVERLAY, pillY, onMoved = { pillY = it }, onTap = ::openSheet) {
            Pill(label, count, flash)
        }
        try {
            pill.show()
            window = pill
            LabLog.log("Overlay attached: type=APPLICATION_OVERLAY")
        } catch (e: RuntimeException) {
            pill.dismiss()
            LabLog.error("Overlay attach", e)
        }
    }

    private fun detach() {
        window?.dismiss()
        window = null
    }

    private fun openSheet() {
        val pill = window ?: return
        val host = pill.host
        val anchorY = pill.anchorCenterY()
        val intent = when (val target = state.target()) {
            is PillTarget.Tokens -> {
                LabLog.log("Pill tapped: ${sheetActivity.simpleName} for ${target.tokens.size} token(s) on screen")
                SheetActivity.tokensIntent(
                    host,
                    target.tokens.map { it.query },
                    target.sourcePackage ?: SheetRequest.SOURCE_SANDBOX,
                    sheetActivity,
                    anchorY,
                )
            }
            PillTarget.Clipboard -> {
                LabLog.log("Pill tapped: ${sheetActivity.simpleName} in clipboard mode")
                app.armClipboardScout()
                SheetActivity.clipboardIntent(host, sheetActivity, anchorY)
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            host.startActivity(intent)
            handler.postDelayed(launchWatchdog, 2_000)
        } catch (e: RuntimeException) {
            LabLog.error("Pill startActivity", e)
        }
    }
}
