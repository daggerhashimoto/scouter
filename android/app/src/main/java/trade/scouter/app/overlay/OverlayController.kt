package trade.scouter.app.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
import android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
import androidx.compose.runtime.getValue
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
import trade.scouter.app.scanner.ScouterAccessibilityService
import trade.scouter.app.scanner.query
import trade.scouter.app.sheet.SheetActivity

/**
 * Owns the edge pill. Hosting, without a foreground service:
 * - the accessibility service's context when it is connected: its binding keeps the process
 *   alive and exempts it from background-activity-launch limits;
 * - otherwise the application context, valid while the overlay permission is granted
 *   (a visible overlay window keeps the process perceptible, and the permission is itself
 *   a background-launch exemption).
 * Window type is `TYPE_APPLICATION_OVERLAY` (needs the overlay permission) unless
 * [useAccessibilityWindowType] asks for `TYPE_ACCESSIBILITY_OVERLAY`, which needs only the
 * accessibility service. Main thread only.
 */
class OverlayController(private val app: ScouterApp) {

    /** Activity the pill opens; the Lab swaps in a default-affinity variant to compare task behavior. */
    var sheetActivity: Class<out Activity> = SheetActivity::class.java
    var useAccessibilityWindowType = false

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private var label by mutableStateOf(IDLE_LABEL)
    private var lastQuery: String? = null
    private var lastSource: String? = null
    private var pillY = 400

    private var window: PillWindow? = null
    private var openSheets = 0
    private var detectionsJob: Job? = null
    private val scope = MainScope()
    private val handler = Handler(Looper.getMainLooper())
    private val launchWatchdog = Runnable {
        if (openSheets == 0) LabLog.log("Pill: no sheet onCreate within 2 s. Background launch likely blocked.")
    }

    /** Shows the pill; returns false when no host can draw it. */
    fun start(): Boolean {
        if (_running.value) return true
        if (app.accessibilityService.value == null && !Settings.canDrawOverlays(app)) {
            LabLog.log("Overlay: needs the overlay permission or the accessibility service")
            return false
        }
        _running.value = true
        detectionsJob = scope.launch {
            app.detections.collect {
                lastQuery = it.detected.query
                lastSource = it.sourcePackage
                label = it.detected.query
            }
        }
        if (openSheets == 0) attach()
        return true
    }

    fun stop() {
        _running.value = false
        detectionsJob?.cancel()
        detach()
        openSheets = 0 // a sheet left alive in its hidden task (Home pressed) must not block the next start
        label = IDLE_LABEL
        lastQuery = null
        lastSource = null
    }

    /** Called by every sheet on open: the pill must not overlap the sheet or the wallet prompt. */
    fun onSheetOpened() {
        openSheets++
        handler.removeCallbacks(launchWatchdog)
        detach()
    }

    fun onSheetClosed() {
        openSheets = (openSheets - 1).coerceAtLeast(0)
        if (_running.value && openSheets == 0) attach()
    }

    fun onAccessibilityServiceGone(service: ScouterAccessibilityService) {
        if (window?.host !== service) return
        detach()
        if (_running.value && openSheets == 0) attach()
    }

    private fun attach() {
        if (window != null) return
        val service = app.accessibilityService.value
        val canOverlay = Settings.canDrawOverlays(app)
        val host: Context
        val type: Int
        when {
            service != null && (useAccessibilityWindowType || !canOverlay) -> {
                host = service
                type = TYPE_ACCESSIBILITY_OVERLAY
            }
            canOverlay -> {
                host = service ?: app
                type = TYPE_APPLICATION_OVERLAY
            }
            else -> {
                LabLog.log("Overlay: no host available, stopping")
                stop()
                return
            }
        }
        val pill = PillWindow(host, type, pillY, onMoved = { pillY = it }, onTap = ::openSheet) { Pill(label) }
        try {
            pill.show()
            window = pill
            LabLog.log("Overlay attached: host=${if (host === app) "app" else "a11y service"} type=${typeName(type)}")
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
        val host = window?.host ?: return
        val query = lastQuery ?: TEST_QUERY
        val intent = SheetActivity.intent(host, query, lastSource ?: SOURCE_OVERLAY_TEST, sheetActivity)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        LabLog.log("Pill tapped: starting ${sheetActivity.simpleName} query=$query")
        try {
            host.startActivity(intent)
            handler.postDelayed(launchWatchdog, 2_000)
        } catch (e: RuntimeException) {
            LabLog.error("Pill startActivity", e)
        }
    }

    private fun typeName(type: Int) = if (type == TYPE_ACCESSIBILITY_OVERLAY) "ACCESSIBILITY_OVERLAY" else "APPLICATION_OVERLAY"

    private companion object {
        const val IDLE_LABEL = "Scouter"
        const val TEST_QUERY = "\$BONK"
        const val SOURCE_OVERLAY_TEST = "overlay-test"
    }
}
