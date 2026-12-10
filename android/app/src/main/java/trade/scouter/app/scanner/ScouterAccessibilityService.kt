package trade.scouter.app.scanner

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp
import java.util.concurrent.atomic.AtomicInteger

/**
 * Matches `$TICKER`s and mint addresses in Telegram and X, on device. Node text is run through
 * [TokenExtractor] node by node and dropped; only the matches leave this class.
 * The package allowlist lives in `res/xml/accessibility_service_config.xml`.
 *
 * Each throttled scan publishes the tokens visible on screen, in screen order, to
 * [ScreenTokensHub] when that list changes (see [ScreenTokenTracker]). It also still emits new
 * tokens to `ScouterApp.detections` with the 60 s dedupe, for the older pill path.
 *
 * The allowlist means no events arrive from other apps, so leaving a watched app is detected by
 * a light check of the active window's package every [PRESENCE_MS] while tokens are published,
 * plus a screen-off receiver.
 *
 * Declared only in the scanner flavor's manifest (`src/scanner`): Play Protect blocks
 * tap-installs of any APK that declares an accessibility service. The class stays in `main`
 * so shared code can reference it; in the store flavor it is never bound.
 */
class ScouterAccessibilityService : AccessibilityService() {
    private val gate = DetectionGate(SystemClock::elapsedRealtime)
    private val handler = Handler(Looper.getMainLooper())
    private val scope = MainScope()
    private var scanEnabled = true
    private var trailingScanPending = false
    private var tracker: ScreenTokenTracker? = null
    private val bounds = Rect()

    /** Runs once the screen has been quiet for [SETTLE_MS], so the final scroll position is scanned. */
    private val settleScan = Runnable { if (scanEnabled) requestScan() }

    /** While tokens are published: clears them once another app is in front. */
    private val presenceCheck = object : Runnable {
        override fun run() {
            val t = tracker ?: return
            if (t.current.tokens.isEmpty()) return
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString()
            root?.recycleCompat()
            if (t.onActiveWindow(pkg) != null) publishCleared("left app") else handler.postDelayed(this, PRESENCE_MS)
        }
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (tracker?.clear() != null) publishCleared("screen off")
        }
    }

    override fun onServiceConnected() {
        val watched = serviceInfo?.packageNames?.toSet().orEmpty()
        tracker = ScreenTokenTracker(watched, packageName, ::currentImePackage)
        ContextCompat.registerReceiver(
            this,
            screenOff,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scouterApp.accessibilityService.value = this
        scouterApp.settings.scanEnabled.onEach { enabled ->
            scanEnabled = enabled
            if (!enabled && tracker?.clear() != null) publishCleared("scan off")
        }.launchIn(scope)
        LabLog.log("A11y service connected, watching: ${watched.sorted()}")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!scanEnabled || event.packageName == null) return
        requestScan()
        handler.removeCallbacks(settleScan)
        handler.postDelayed(settleScan, SETTLE_MS)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        runCatching { unregisterReceiver(screenOff) }
        if (tracker?.clear() != null) publishCleared("service stopped")
        val app = scouterApp
        if (app.accessibilityService.value === this) app.accessibilityService.value = null
        LabLog.log("A11y service destroyed")
        super.onDestroy()
    }

    /** Scans now if the throttle allows, else once at the end of the throttle window (so the settled screen is seen). */
    private fun requestScan() {
        if (trailingScanPending) return
        val delay = gate.scanDelay(ACTIVE_WINDOW)
        if (delay == 0L) {
            scan()
        } else {
            trailingScanPending = true
            handler.postDelayed({
                trailingScanPending = false
                if (scanEnabled) requestScan()
            }, delay)
        }
    }

    private fun scan() {
        val t = tracker ?: return
        val root = rootInActiveWindow ?: return // between windows: keep what is shown
        val active = root.packageName?.toString()
        val pkg = when (t.classify(active)) {
            ActiveWindow.WATCHED -> active ?: return root.recycleCompat()
            ActiveWindow.HOLD -> return root.recycleCompat()
            ActiveWindow.ELSEWHERE -> {
                root.recycleCompat()
                if (t.clear() != null) publishCleared("left app")
                return
            }
        }
        val dump = treeDumpsRemaining.getAndUpdate { (it - 1).coerceAtLeast(0) } > 0
        if (dump) LabLog.log("Tree dump for $pkg:")

        val visible = ArrayList<PlacedToken>()
        val all = ArrayList<Detected>()
        val visited = collectTokens(root, visible, all, dump)
        if (dump) LabLog.log("Tree dump end: $visited nodes")

        t.onScan(pkg, visible, SystemClock.elapsedRealtime())?.let { snapshot ->
            ScreenTokensHub.publish(snapshot)
            if (snapshot.tokens.isEmpty()) {
                handler.removeCallbacks(presenceCheck)
                LabLog.log("Screen tokens cleared (none visible)")
            } else {
                LabLog.log(
                    "Screen tokens $pkg: ${snapshot.tokens.joinToString { it.key }}" +
                        " | new: ${snapshot.newlySeen.joinToString { it.key }.ifEmpty { "-" }}",
                )
                handler.removeCallbacks(presenceCheck)
                handler.postDelayed(presenceCheck, PRESENCE_MS)
            }
        }

        // Legacy path, unchanged: every match in the tree in walk order, new ones only.
        val found = gate.fresh(all.distinctBy { it.key })
        if (found.isEmpty()) return
        LabLog.log("Detected in $pkg: ${found.joinToString { it.query }}")
        found.forEach { scouterApp.detections.tryEmit(Detection(it, pkg)) }
    }

    private fun publishCleared(reason: String) {
        handler.removeCallbacks(presenceCheck)
        ScreenTokensHub.publish(ScreenTokens.EMPTY)
        LabLog.log("Screen tokens cleared ($reason)")
    }

    private fun currentImePackage(): String? =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let { ComponentName.unflattenFromString(it)?.packageName }

    /**
     * Depth-first walk in tree order, bounded by [MAX_NODES] and [MAX_DEPTH]. Matches from nodes
     * visible to the user go to [visible] with their node's screen position; every match goes to
     * [all] (the legacy path). Returns nodes visited.
     */
    private fun collectTokens(
        root: AccessibilityNodeInfo,
        visible: MutableList<PlacedToken>,
        all: MutableList<Detected>,
        dump: Boolean,
    ): Int {
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty()) {
            val (node, depth) = stack.removeLast()
            if (visited < MAX_NODES) {
                visited++
                // Never read what the user is typing (compose boxes, search fields): only what's on screen.
                if (!node.isEditable && !node.isPassword) {
                    val matches = node.text.tokens() + node.contentDescription.tokens()
                    if (matches.isNotEmpty()) {
                        all += matches
                        if (node.isVisibleToUser) {
                            node.getBoundsInScreen(bounds)
                            if (!bounds.isEmpty) matches.forEach { visible += PlacedToken(bounds.top, bounds.left, it) }
                        }
                    }
                }
                if (dump) LabLog.log(describe(node, depth))
                if (depth < MAX_DEPTH) {
                    for (i in node.childCount - 1 downTo 0) node.getChild(i)?.let { stack.addLast(it to depth + 1) }
                }
            }
            node.recycleCompat()
        }
        return visited
    }

    /** Structure only: class, view id and field lengths. Never the text itself. */
    private fun describe(node: AccessibilityNodeInfo, depth: Int): String =
        "${"  ".repeat(depth.coerceAtMost(12))}d=$depth ${node.className?.toString()?.substringAfterLast('.')} " +
            "id=${node.viewIdResourceName?.substringAfter(":id/") ?: "-"} " +
            "text=${node.text?.length ?: 0} cd=${node.contentDescription?.length ?: 0}"

    companion object {
        private const val MAX_NODES = 1_500
        private const val MAX_DEPTH = 64

        /** Throttle key: scans always read the active window, whichever watched app sent the event. */
        private const val ACTIVE_WINDOW = "active-window"

        /** Quiet time after the last event before the settle scan; just over the 750 ms throttle. */
        private const val SETTLE_MS = 800L

        /** How often the active window's package is checked while tokens are published. */
        private const val PRESENCE_MS = 1_000L

        /** The Lab sets this to dump the structure of the next N scanned trees to the log. */
        val treeDumpsRemaining = AtomicInteger(0)

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val self = ComponentName(context, ScouterAccessibilityService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
        }
    }
}

private fun CharSequence?.tokens(): List<Detected> = if (isNullOrEmpty()) emptyList() else TokenExtractor.extract(this)

@Suppress("DEPRECATION")
private fun AccessibilityNodeInfo.recycleCompat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recycle()
}
