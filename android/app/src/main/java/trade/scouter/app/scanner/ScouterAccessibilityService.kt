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
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import trade.scouter.app.BuildConfig
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp
import trade.scouter.app.sheet.MAX_SCOUT_TEXT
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
    private var scanEnabled = false
    private var readXPosts = false
    private val postReads = XPostReads()
    private var eventSequence = 0L
    private var interactive = false
    private var trailingScanPending = false
    private var tracker: ScreenTokenTracker? = null
    private val bounds = Rect()
    private val session = ScanSession(start = ::requestScan, stop = ::cancelScans)

    /** The overlay calls this synchronously, even if it stops and restarts in one event loop. */
    internal fun updateScanning() {
        session.update(scanEnabled, interactive, scouterApp.overlay.running.value)
    }

    /** Runs once the screen has been quiet for [SETTLE_MS], so the final scroll position is scanned. */
    private val settleScan = Runnable { requestScan() }

    /** While tokens are published: clears them once another app is in front. */
    private val presenceCheck = object : Runnable {
        override fun run() {
            if (!session.active) return
            val t = tracker ?: return
            if (t.current.tokens.isEmpty()) return
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString()
            root?.recycleCompat()
            if (pkg != "com.twitter.android") postReads.observe(null)
            if (t.onActiveWindow(pkg) != null) {
                publishCleared("left app")
            } else {
                handler.postDelayed(this, if (pkg == null) WINDOW_RECHECK_MS else PRESENCE_MS)
            }
        }
    }

    private val screenChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            interactive = intent.action != Intent.ACTION_SCREEN_OFF
            updateScanning()
            if (intent.action == Intent.ACTION_USER_PRESENT) requestScan()
        }
    }

    private fun cancelScans() {
        postReads.observe(null)
        handler.removeCallbacksAndMessages(null)
        trailingScanPending = false
        tracker?.clear()
        ScreenTokensHub.clear()
        closeXPostReader()
    }

    override fun onServiceConnected() {
        if (tracker != null) return
        interactive = getSystemService(PowerManager::class.java).isInteractive
        val watched = serviceInfo?.packageNames?.toSet().orEmpty()
        tracker = ScreenTokenTracker(watched, packageName, ::currentImePackage)
        ContextCompat.registerReceiver(
            this,
            screenChanges,
            IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scouterApp.accessibilityService.value = this
        scouterApp.settings.scanEnabled.distinctUntilChanged().onEach { enabled ->
            scanEnabled = enabled
            updateScanning()
        }.launchIn(scope)
        scouterApp.settings.readXPosts.distinctUntilChanged().onEach { enabled ->
            readXPosts = enabled
            if (!enabled && postReads.current != null) {
                postReads.observe(null)
                if (tracker?.clear() != null) publishCleared("post reader off")
            }
            requestScan()
        }.launchIn(scope)
        LabLog.log("A11y service connected, watching: ${watched.sorted()}")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!session.active || event.packageName == null) return
        eventSequence++
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || event.packageName != "com.twitter.android") {
            postReads.observe(null)
        }
        requestScan()
        handler.removeCallbacks(settleScan)
        handler.postDelayed(settleScan, SETTLE_MS)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scanEnabled = false
        updateScanning()
        scope.cancel()
        runCatching { unregisterReceiver(screenChanges) }
        val app = scouterApp
        if (app.accessibilityService.value === this) app.accessibilityService.value = null
        LabLog.log("A11y service destroyed")
        super.onDestroy()
    }

    /** Scans now if the throttle allows, else once at the end of the throttle window (so the settled screen is seen). */
    private fun requestScan() {
        if (!session.active || trailingScanPending) return
        val delay = gate.scanDelay(ACTIVE_WINDOW)
        if (delay == 0L) {
            scan()
        } else {
            trailingScanPending = true
            handler.postDelayed({
                trailingScanPending = false
                requestScan()
            }, delay)
        }
    }

    private fun scan() {
        val t = tracker ?: return
        val root = rootInActiveWindow ?: run {
            postReads.observe(null)
            return
        }
        val active = root.packageName?.toString()
        if (active != "com.twitter.android") postReads.observe(null)
        val pkg = when (t.classify(active)) {
            ActiveWindow.WATCHED -> active ?: return root.recycleCompat()
            ActiveWindow.HOLD -> return root.recycleCompat()
            ActiveWindow.ELSEWHERE -> {
                root.recycleCompat()
                if (t.clear() != null) publishCleared("left app")
                return
            }
        }
        val dump = BuildConfig.DEBUG && treeDumpsRemaining.getAndUpdate { (it - 1).coerceAtLeast(0) } > 0
        if (dump) LabLog.log("Tree dump for $pkg:")

        val screen = ScreenMatches(pkg)
        val all = if (scouterApp.detections.subscriptionCount.value > 0) ArrayList<Detected>() else null
        val layout = postLayout(root, pkg)
        // Always check the focused input node so a 1,500-node tree cap can never miss an active reply/password field.
        if (layout != null) {
            val focused = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null) {
                try {
                    if ((focused.isEditable || focused.isPassword) && focused.isVisibleToUser) {
                        focused.getBoundsInScreen(bounds)
                        layout.editor(bounds.top, true)
                    }
                } finally {
                    focused.recycleCompat()
                }
            }
        }
        val visited = collectTokens(root, screen, all, dump, layout)
        if (dump) LabLog.log("Tree dump end: $visited nodes")

        val region = if (screen.hasPostMatch) null else layout?.region()
        updatePostRead(screen, region)
        t.onScan(pkg, screen.visible, SystemClock.elapsedRealtime(), inXPost = screen.hasPostMatch)?.let { snapshot ->
            ScreenTokensHub.publish(snapshot)
            if (snapshot.tokens.isEmpty()) {
                handler.removeCallbacks(presenceCheck)
                LabLog.log("Screen tokens cleared (none visible)")
            } else {
                if (BuildConfig.DEBUG) LabLog.log(
                    "Screen tokens $pkg: ${snapshot.tokens.joinToString { it.key }}" +
                        " | new: ${snapshot.newlySeen.joinToString { it.key }.ifEmpty { "-" }}",
                )
                handler.removeCallbacks(presenceCheck)
                handler.postDelayed(presenceCheck, PRESENCE_MS)
            }
        }

        // Skip the legacy path unless something is actually listening.
        if (all == null) return
        val found = gate.fresh(all)
        if (found.isEmpty()) return
        LabLog.log("Detected in $pkg: ${found.joinToString { it.query }}")
        found.forEach { scouterApp.detections.tryEmit(Detection(it, pkg)) }
    }

    private fun publishCleared(reason: String) {
        handler.removeCallbacks(presenceCheck)
        ScreenTokensHub.publish(ScreenTokens.EMPTY)
        LabLog.log("Screen tokens cleared ($reason)")
    }

    private fun postLayout(root: AccessibilityNodeInfo, pkg: String): XPostLayout? {
        if (Build.VERSION.SDK_INT < 34 ||
            !canReadXPost(pkg, Build.VERSION.SDK_INT, readXPosts, scouterApp.overlay.running.value, scanEnabled)
        ) return null
        root.getBoundsInWindow(bounds)
        if (bounds.isEmpty || bounds.left != 0 || bounds.top != 0) return null
        val width = bounds.width()
        val height = bounds.height()
        // X's virtual Compose nodes have empty window bounds. Convert their screen coordinates
        // using the window root, skipping scaled or clipped windows where the mapping is unclear.
        root.getBoundsInScreen(bounds)
        if (width != bounds.width() || height != bounds.height()) return null
        return XPostLayout(root.windowId, width, height, bounds.left, bounds.top)
    }

    /** Two successive scans must agree before capture. Recheck on a fresh scan before publication. */
    private fun updatePostRead(screen: ScreenMatches, area: PostRegion?) {
        val previous = postReads.current
        val read = postReads.observe(area) ?: return
        screen.applyPostRead(read)
        if (read !== previous) {
            handler.removeCallbacks(settleScan)
            handler.postDelayed(settleScan, SETTLE_MS)
            return
        }
        if (Build.VERSION.SDK_INT < 34 || !postReads.start(read)) return
        val sequence = eventSequence
        var frameInvalidated = false
        // If Android or the reader never answers, resume normal reply scanning.
        val timeout = Runnable { if (postReads.complete(read, emptyList())) requestScan() }
        handler.postDelayed(timeout, POST_TIMEOUT_MS)
        readXPost(this, read.region, cancelled = { postReads.current !== read || read.tags != null }, stillCurrent = {
            if (!session.active || !readXPosts || postReads.current !== read || read.tags != null) return@readXPost false
            if (sequence != eventSequence) {
                frameInvalidated = true
                return@readXPost false
            }
            val root = rootInActiveWindow
            val current = root?.windowId == read.region.windowId && root.packageName?.toString() == "com.twitter.android"
            root?.recycleCompat()
            current
        }) { tags ->
            handler.removeCallbacks(timeout)
            if (postReads.complete(read, tags, frameInvalidated)) {
                if (frameInvalidated) {
                    // Wait for the X layout animation to finish before firing the single retry.
                    handler.removeCallbacks(settleScan)
                    handler.postDelayed(settleScan, SETTLE_MS)
                } else {
                    requestScan()
                }
            }
        }
    }

    private fun currentImePackage(): String? =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let { ComponentName.unflattenFromString(it)?.packageName }

    /**
     * Depth-first walk in tree order, bounded by [walkTree]. Matches from nodes
     * visible to the user go to [screen] with their node's screen position; every match goes to
     * [all] (the legacy path). Returns nodes visited.
     */
    private fun collectTokens(
        root: AccessibilityNodeInfo,
        screen: ScreenMatches,
        all: MutableList<Detected>?,
        dump: Boolean,
        layout: XPostLayout?,
    ): Int = walkTree(root, { it.childCount }, { node, index -> node.getChild(index) }, { it.recycleCompat() }) { node, depth ->
        val skip = node.isEditable || node.isPassword
        val shown = !skip && node.isVisibleToUser
        screen.visit(depth, if (shown) node.viewIdResourceName else null, shown)
        if (layout != null && skip && node.isVisibleToUser) {
            node.getBoundsInScreen(bounds)
            layout.editor(bounds.top, node.isFocused || node.isPassword)
        }
        if (skip) return@walkTree false
        if (dump) LabLog.log(describe(node, depth))
        if (!shown && all == null) return@walkTree false
        val text = node.text
        val description = node.contentDescription
        if (layout != null && shown && screen.isPostRow(depth) &&
            node.className == "android.view.View" && text.isNullOrEmpty() && description.isNullOrEmpty()
        ) {
            node.getBoundsInScreen(bounds)
            if (node.isClickable) {
                layout.header(bounds.left, bounds.top, bounds.right, bounds.bottom)
            } else if (node.childCount == 0) {
                layout.body(node.hashCode(), bounds.left, bounds.top, bounds.right, bounds.bottom)
            }
        }
        val matches = text.tokens()
        val extra = if (TextUtils.equals(description, text)) emptyList() else description.tokens()
        if (matches.isEmpty() && extra.isEmpty()) return@walkTree true
        all?.addAll(matches)
        all?.addAll(extra)
        if (shown) {
            node.getBoundsInScreen(bounds)
            if (bounds.isEmpty) return@walkTree true
            matches.forEach { screen.add(depth, bounds.top, bounds.left, it) }
            extra.forEach { screen.add(depth, bounds.top, bounds.left, it) }
        }
        true
    }

    /** Structure only: class, view id and field lengths. Never the text itself. */
    private fun describe(node: AccessibilityNodeInfo, depth: Int): String =
        "${"  ".repeat(depth.coerceAtMost(12))}d=$depth ${node.className?.toString()?.substringAfterLast('.')} " +
            "id=${node.viewIdResourceName?.substringAfter(":id/") ?: "-"} " +
            "text=${node.text?.length ?: 0} cd=${node.contentDescription?.length ?: 0}"

    companion object {
        /** Throttle key: scans always read the active window, whichever watched app sent the event. */
        private const val ACTIVE_WINDOW = "active-window"

        /** Quiet time after the last event before the settle scan; just over the 750 ms throttle. */
        private const val SETTLE_MS = 800L

        private const val POST_TIMEOUT_MS = 4_000L

        /** How often the active window's package is checked while tokens are published. */
        private const val PRESENCE_MS = 1_000L
        private const val WINDOW_RECHECK_MS = 250L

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

private fun CharSequence?.tokens(): List<Detected> =
    if (isNullOrEmpty()) emptyList() else TokenExtractor.extract(take(MAX_SCOUT_TEXT))

@Suppress("DEPRECATION")
private fun AccessibilityNodeInfo.recycleCompat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recycle()
}
