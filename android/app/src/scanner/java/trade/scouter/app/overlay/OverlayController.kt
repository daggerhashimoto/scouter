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
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import trade.scouter.app.ScouterApp
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.Detection
import trade.scouter.app.scanner.ScouterAccessibilityService
import trade.scouter.app.scanner.ScreenTokensHub
import trade.scouter.app.scanner.query
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.copycatsOnScreen
import trade.scouter.app.sheet.knownMints

internal fun createOverlay(app: ScouterApp) = OverlayController(app)

/**
 * Owns the edge pill: state, window and taps. [PillService] is its only host:
 * the foreground service keeps the process alive, and the window is a `TYPE_APPLICATION_OVERLAY`
 * (needs the overlay permission, which is also the background-activity-launch exemption the
 * tap relies on). The pill follows [ScreenTokensHub]: the scanner flavor's accessibility service
 * publishes the tokens on screen there. Main thread only.
 *
 * Copycat warning: once a set has settled for [SETTLE_MS], the tokens without a cached verdict are
 * looked up in one `/v1/resolve/batch` call through [ScouterApp.resolves] (which also spaces the
 * batches). A token judged COPYCAT, as the sheet's list would badge it, turns the pill red.
 */
internal class OverlayController(private val app: ScouterApp) : ScannerControls {
    val detections = MutableSharedFlow<Detection>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val accessibilityService = MutableStateFlow<ScouterAccessibilityService?>(null)

    override val accessibilityEnabled get() = ScouterAccessibilityService.isEnabled(app)
    override val accessibilityConnected get() = accessibilityService.value != null
    override fun dumpTrees(count: Int) = ScouterAccessibilityService.treeDumpsRemaining.set(count)
    override fun startPill() = PillService.start(app)
    override fun stopPill() = PillService.stop(app)

    /** Activity the pill opens; the Lab swaps in a default-affinity variant to compare task behavior. */
    override var sheetActivity: Class<out Activity> = SheetActivity::class.java

    private val _running = MutableStateFlow(false)
    override val running: StateFlow<Boolean> = _running.asStateFlow()

    private val state = PillState()
    private var label by mutableStateOf<String?>(null)
    private var count by mutableIntStateOf(0)
    private var flash by mutableIntStateOf(0)
    private var danger by mutableStateOf(false)
    private var alarm by mutableIntStateOf(0)
    private var pillY = 400

    private var host: Context? = null
    private var window: PillWindow? = null
    private var openSheets = 0 // sheets on screen (started), not merely alive
    private var walletHolds = 0
    private var tokensJob: Job? = null
    private var lookupJob: Job? = null
    private val scope = MainScope()
    private val handler = Handler(Looper.getMainLooper())
    private val tuck = Runnable { refreshLabel() }
    private val reattach = Runnable {
        if (_running.value && openSheets == 0 && walletHolds == 0) {
            // Explicit checks in the sheet can also have resolved a previously unknown mint.
            applyVerdicts()
            refreshLabel()
            attach()
        }
    }
    private var launching = false
    private val launchWatchdog = Runnable {
        launching = false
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
                val fresh = state.onSnapshot(it, SystemClock.elapsedRealtime())
                // Verdicts already cached apply at once; a new copycat pulses red instead of mint.
                if (!applyVerdicts() && fresh && !state.danger) flash++
                refreshLabel()
                scheduleLookup(it.tokens)
            }
        }
        if (openSheets == 0 && walletHolds == 0) attach()
        if (_running.value) accessibilityService.value?.updateScanning()
        return _running.value
    }

    fun stop() {
        if (!_running.value) return
        _running.value = false
        clearLaunch()
        tokensJob?.cancel()
        lookupJob?.cancel()
        accessibilityService.value?.updateScanning()
        handler.removeCallbacks(tuck)
        handler.removeCallbacks(reattach)
        detach()
        host = null
        state.clear()
        label = null
        count = 0
        flash = 0
        danger = false
        alarm = 0
    }

    /**
     * Every sheet (HUD or trade sheet) calls this from `onStart`: the pill must not overlap a sheet
     * on screen. Counted by visibility, not lifetime, so a sheet left alive behind another app (a
     * receipt shared into Telegram, Solscan, Home) gives the pill back to that app.
     */
    override fun onSheetShown() {
        openSheets++
        clearLaunch()
        lookupJob?.cancel()
        handler.removeCallbacks(reattach)
        detach()
    }

    /** Re-clamps the pill position when the screen rotates or resizes. */
    fun onDisplayChanged() {
        window?.clampToDisplay()
    }

    /** From the sheet's `onStop`. */
    override fun onSheetHidden() {
        openSheets = (openSheets - 1).coerceAtLeast(0)
        scheduleReattach()
    }

    /**
     * Held by a sheet while a wallet request is in flight, even if the wallet's own screen stops
     * the sheet: the pill never sits over the wallet or Seed Vault prompt.
     */
    override fun holdForWallet(hold: Boolean) {
        walletHolds = if (hold) walletHolds + 1 else (walletHolds - 1).coerceAtLeast(0)
        if (hold) {
            handler.removeCallbacks(reattach)
            detach()
        } else {
            scheduleReattach()
        }
    }

    /** A short delay, so a sheet handing over to the next one (or a rotation) doesn't flash the pill. */
    private fun scheduleReattach() {
        handler.removeCallbacks(reattach)
        if (_running.value && openSheets == 0 && walletHolds == 0) handler.postDelayed(reattach, REATTACH_MS)
    }

    /** Shows the current label and count, and schedules the tuck (none while a copycat holds it out). */
    private fun refreshLabel() {
        val now = SystemClock.elapsedRealtime()
        label = state.label(now)
        count = state.count
        danger = state.danger
        handler.removeCallbacks(tuck)
        val remaining = state.remainingLabelMs(now)
        if (label != null && !danger && remaining > 0L) handler.postDelayed(tuck, remaining)
    }

    /**
     * Feeds the cached verdicts for the tokens on screen to [state]: copycats, and the mints that
     * make two detections one token. True when a copycat appeared for the first time (red pulse).
     */
    private fun applyVerdicts(): Boolean {
        val tokens = (state.target() as? PillTarget.Tokens)?.tokens.orEmpty()
        state.onMints(knownMints(tokens, app.resolves::cached))
        val first = state.onCopycats(copycatsOnScreen(tokens, app.resolves::cached))
        if (first) alarm++
        return first
    }

    /** After the set settles, one batch for the tokens without a verdict. A newer set cancels the wait. */
    private fun scheduleLookup(tokens: List<Detected>) {
        lookupJob?.cancel()
        if (app.resolves.unseen(tokens).isEmpty()) return
        lookupJob = scope.launch {
            delay(SETTLE_MS)
            app.resolves.resolve(tokens, keepInFlight = false)
            applyVerdicts()
            refreshLabel()
        }
    }

    private fun clearLaunch() {
        handler.removeCallbacks(launchWatchdog)
        if (launching) app.consumeClipboardScout()
        launching = false
    }

    private fun stopAfterWindowFailure() {
        stop()
        PillService.stop(app)
    }

    private fun attach() {
        if (window != null) return
        val host = host ?: return
        if (!Settings.canDrawOverlays(app)) {
            LabLog.log("Overlay: permission revoked, stopping the pill")
            stopAfterWindowFailure()
            return
        }
        try {
            val pill = PillWindow(
                host, TYPE_APPLICATION_OVERLAY, pillY,
                onMoved = { pillY = it },
                onTap = ::openSheet,
                onWindowLost = ::stopAfterWindowFailure,
            ) { Pill(label, count, flash, danger, alarm) }
            window = pill
            pill.show()
            LabLog.log("Overlay attached: type=APPLICATION_OVERLAY")
        } catch (e: RuntimeException) {
            stopAfterWindowFailure()
            LabLog.error("Overlay attach", e)
        }
    }

    private fun detach() {
        window?.dismiss()
        window = null
    }

    private fun openSheet() {
        if (launching || !_running.value) return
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
        }
            // No system task-open animation on top of the HUD's own grow out of the pill (SheetHost).
            // ActivityOptions.makeCustomAnimation(0, 0) is not honored for a new task on the Seeker.
            // CLEAR_TASK: a sheet left alive in the sheet task (say, a receipt shared into Telegram) is
            // dropped, so it can't show through behind the new translucent one.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        try {
            launching = true
            host.startActivity(intent)
            handler.postDelayed(launchWatchdog, 2_000)
        } catch (e: RuntimeException) {
            clearLaunch()
            LabLog.error("Pill startActivity", e)
        }
    }

    companion object {
        /** How long a published set must stay unchanged before its tokens are looked up. */
        const val SETTLE_MS = 400L

        /** How long the pill waits after the last sheet leaves the screen before it comes back. */
        const val REATTACH_MS = 250L
    }
}
