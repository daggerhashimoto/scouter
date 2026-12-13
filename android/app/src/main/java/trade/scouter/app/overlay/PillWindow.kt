package trade.scouter.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.abs

/**
 * One add/remove cycle of the edge pill: a ComposeView in its own WindowManager window,
 * pinned to the right edge and draggable vertically. Touches are handled on the View with
 * raw screen coordinates, since local coordinates shift as the window moves.
 */
internal class PillWindow(
    val host: Context,
    windowType: Int,
    initialY: Int,
    private val onMoved: (y: Int) -> Unit,
    private val onTap: () -> Unit,
    private val onWindowLost: () -> Unit,
    content: @Composable () -> Unit,
) {
    private val windowManager = host.getSystemService(WindowManager::class.java)
    private val owner = OverlayViewOwner()
    private val touchSlop = ViewConfiguration.get(host).scaledTouchSlop

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        windowType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.END
        y = initialY
    }

    private val view = ComposeView(host).apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
        setContent(content)
        setOnClickListener { onTap() }
        setOnTouchListener(DragToMove())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (v.width > 0 && v.height > 0) {
                    v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
                }
            }
        }
    }

    private fun maxY(): Int {
        val displayH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.height()
        } else {
            host.resources.displayMetrics.heightPixels
        }
        val pillH = view.height.takeIf { it > 0 } ?: (56 * host.resources.displayMetrics.density).toInt()
        return (displayH - pillH).coerceAtLeast(0)
    }

    fun clampToDisplay() {
        val clamped = params.y.coerceIn(0, maxY())
        if (clamped == params.y || !view.isAttachedToWindow) return
        params.y = clamped
        runCatching { windowManager.updateViewLayout(view, params) }
        onMoved(clamped)
    }

    /** Throws if the window can't be added (no permission, dead host token). */
    fun show() {
        params.y = params.y.coerceIn(0, maxY())
        owner.resume()
        windowManager.addView(view, params)
    }

    /** The handle's vertical centre on screen in px, so the HUD can open beside it. */
    fun anchorCenterY(): Int {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        return location[1] + view.height / 2
    }

    fun dismiss() {
        runCatching { windowManager.removeViewImmediate(view) }
        owner.destroy()
    }

    private inner class DragToMove : View.OnTouchListener {
        private var downRawY = 0f
        private var downY = 0
        private var dragging = false

        @SuppressLint("ClickableViewAccessibility") // taps go through performClick()
        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawY = event.rawY
                    downY = params.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - downRawY
                    if (!dragging && abs(dy) > touchSlop) dragging = true
                    if (dragging) {
                        params.y = (downY + dy).toInt().coerceIn(0, maxY())
                        if (!view.isAttachedToWindow) return true
                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: RuntimeException) {
                            // Permission or the host window can disappear in the middle of a drag.
                            onWindowLost()
                        }
                    }
                }
                MotionEvent.ACTION_UP -> if (dragging) onMoved(params.y) else v.performClick()
                MotionEvent.ACTION_CANCEL -> if (dragging) onMoved(params.y)
            }
            return true
        }
    }
}
