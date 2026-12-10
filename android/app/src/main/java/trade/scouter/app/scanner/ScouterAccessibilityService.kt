package trade.scouter.app.scanner

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp
import java.util.concurrent.atomic.AtomicInteger

/**
 * Matches `$TICKER`s and mint addresses in Telegram and X, on device. Node text is read into a
 * local buffer, run through [TokenExtractor], and dropped; only the matches leave this class.
 * The package allowlist lives in `res/xml/accessibility_service_config.xml`.
 *
 * Declared only in the scanner flavor's manifest (`src/scanner`): Play Protect blocks
 * tap-installs of any APK that declares an accessibility service. The class stays in `main`
 * so shared code can reference it; in the store flavor it is never bound.
 */
class ScouterAccessibilityService : AccessibilityService() {
    private val gate = DetectionGate(SystemClock::elapsedRealtime)
    private val handler = Handler(Looper.getMainLooper())
    private val trailingScans = HashSet<String>()
    private val scope = MainScope()
    private var scanEnabled = true

    override fun onServiceConnected() {
        scouterApp.accessibilityService.value = this
        scouterApp.settings.scanEnabled.onEach { scanEnabled = it }.launchIn(scope)
        LabLog.log("A11y service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (scanEnabled) requestScan(pkg)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        val app = scouterApp
        if (app.accessibilityService.value === this) app.accessibilityService.value = null
        LabLog.log("A11y service destroyed")
        super.onDestroy()
    }

    /** Scans now if the throttle allows, else once at the end of the throttle window (so the settled screen is seen). */
    private fun requestScan(pkg: String) {
        if (pkg in trailingScans) return
        val delay = gate.scanDelay(pkg)
        if (delay == 0L) {
            scan(pkg)
        } else {
            trailingScans += pkg
            handler.postDelayed({
                trailingScans -= pkg
                requestScan(pkg)
            }, delay)
        }
    }

    private fun scan(pkg: String) {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return root.recycleCompat()
        val dump = treeDumpsRemaining.getAndUpdate { (it - 1).coerceAtLeast(0) } > 0
        if (dump) LabLog.log("Tree dump for $pkg:")

        val text = StringBuilder()
        val visited = collectText(root, text, dump)
        val found = gate.fresh(TokenExtractor.extract(text))
        text.setLength(0) // discard the screen text immediately

        if (dump) LabLog.log("Tree dump end: $visited nodes")
        if (found.isEmpty()) return
        LabLog.log("Detected in $pkg: ${found.joinToString { it.query }}")
        found.forEach { scouterApp.detections.tryEmit(Detection(it, pkg)) }
    }

    /** Depth-first walk in screen order, bounded by [MAX_NODES] and [MAX_DEPTH]. Returns nodes visited. */
    private fun collectText(root: AccessibilityNodeInfo, out: StringBuilder, dump: Boolean): Int {
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty()) {
            val (node, depth) = stack.removeLast()
            if (visited < MAX_NODES) {
                visited++
                // Never read what the user is typing (compose boxes, search fields): only what's on screen.
                if (!node.isEditable && !node.isPassword) {
                    node.text?.let { out.append(it).append('\n') }
                    node.contentDescription?.let { out.append(it).append('\n') }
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

@Suppress("DEPRECATION")
private fun AccessibilityNodeInfo.recycleCompat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recycle()
}
