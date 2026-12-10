package trade.scouter.app.sheet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch
import trade.scouter.app.overlay.EdgeHandle
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.glass
import kotlin.math.roundToInt

/** Material 3 emphasized curves. Compose scales every duration by the system animator scale. */
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private enum class Slot { Scrim, Tab, Glass, Hud, Sheet }

/**
 * One glass container in the translucent activity's own window, in two shapes:
 * - HUD: a compact card beside the right edge, centred on [anchorY] (the pill's centre on screen),
 *   with a replica of the edge handle where the pill was (the pill window is removed while any
 *   sheet is up, so nothing can sit over the Seed Vault prompt).
 * - Sheet: the bottom trade sheet.
 * [expanded] morphs one into the other as a container transform: bounds and corners animate
 * while the contents cross-fade. The HUD enters by scaling and fading from the edge; the sheet
 * slides up. A tap outside, back, or a drag down on the handle animates out, then [onDismissed].
 */
@Composable
fun SheetHost(
    expanded: Boolean,
    anchorY: Int?,
    tone: GlassTone,
    onDismissed: () -> Unit,
    hud: @Composable () -> Unit,
    sheet: @Composable (dragHandle: Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val startedExpanded = remember { expanded }
    val enter = remember { Animatable(0f) }
    val morph = remember { Animatable(if (expanded) 1f else 0f) }
    val drag = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { enter.animateTo(1f, tween(if (startedExpanded) 300 else 220, easing = EmphasizedDecelerate)) }
    LaunchedEffect(expanded) { morph.animateTo(if (expanded) 1f else 0f, tween(320, easing = Emphasized)) }

    fun dismiss() {
        if (dismissing) return
        dismissing = true
        scope.launch {
            enter.animateTo(0f, tween(if (morph.value > 0.5f) 220 else 160, easing = EmphasizedAccelerate))
            onDismissed()
        }
    }
    BackHandler { dismiss() }

    val insets = WindowInsets.safeDrawing.union(WindowInsets.ime)
    val dragHandle = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta -> scope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) } },
        onDragStopped = { velocity ->
            if (drag.value > DISMISS_DRAG_PX || velocity > FLING_VELOCITY) dismiss() else drag.animateTo(0f, tween(200))
        },
    )

    SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val p = morph.value
        val e = enter.value
        val top = insets.getTop(this) + 8.dp.roundToPx()
        val bottom = insets.getBottom(this) + 8.dp.roundToPx()

        // HUD rect: right-aligned beside the edge handle, centred on the anchor, inside the safe area.
        val hudW = minOf(340.dp.roundToPx(), w - 46.dp.roundToPx())
        val hudRight = w - 30.dp.roundToPx()
        val hudPlaceable = if (p < 1f) {
            subcompose(Slot.Hud, hud).firstOrNull()?.measure(Constraints(hudW, hudW, 0, (h - top - bottom).coerceAtLeast(0)))
        } else {
            null
        }
        val sheetMax = (h * 0.94f).roundToInt()
        val sheetPlaceable = if (p > 0f) {
            subcompose(Slot.Sheet) { sheet(dragHandle) }.firstOrNull()?.measure(Constraints(w, w, 0, sheetMax))
        } else {
            null
        }

        val anchor = anchorY ?: (h * 0.42f).roundToInt()
        val hudH = hudPlaceable?.height ?: 0
        val hudX = hudRight - hudW
        val hudY = (anchor - hudH / 2).coerceIn(top, (h - bottom - hudH).coerceAtLeast(top))
        val sheetH = sheetPlaceable?.height ?: hudH
        val sheetY = h - sheetH + drag.value.roundToInt()

        val x = if (hudPlaceable == null) 0 else lerp(hudX.toFloat(), 0f, p).roundToInt()
        val y = if (hudPlaceable == null) sheetY else if (sheetPlaceable == null) hudY else lerp(hudY.toFloat(), sheetY.toFloat(), p).roundToInt()
        val rw = if (hudPlaceable == null) w else if (sheetPlaceable == null) hudW else lerp(hudW.toFloat(), w.toFloat(), p).roundToInt()
        val rh = if (hudPlaceable == null) sheetH else if (sheetPlaceable == null) hudH else lerp(hudH.toFloat(), sheetH.toFloat(), p).roundToInt()

        val topRadius = lerp(20f, 28f, p).dp
        val bottomRadius = lerp(20f, 0f, p).dp
        val shape = RoundedCornerShape(topStart = topRadius, topEnd = topRadius, bottomStart = bottomRadius, bottomEnd = bottomRadius)

        val scrim = subcompose(Slot.Scrim) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) { detectTapGestures { dismiss() } },
            )
        }.first().measure(Constraints.fixed(w, h))
        val glass = subcompose(Slot.Glass) {
            Box(
                Modifier
                    // The full sheet is a reading surface: fade in an opaque base so chat text never ghosts through.
                    .background(Color(0xFF0F1318).copy(alpha = p), shape)
                    .glass(shape, tone, glow = 1f - 0.6f * p)
                    // Swallow taps on the card so they don't fall through to the scrim.
                    .pointerInput(Unit) { detectTapGestures { } },
            )
        }.first().measure(Constraints.fixed(rw.coerceAtLeast(0), rh.coerceAtLeast(0)))
        val tab = if (anchorY != null && p < 1f) {
            subcompose(Slot.Tab) {
                EdgeHandle(
                    null,
                    0,
                    0,
                    Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { dismiss() },
                )
            }.firstOrNull()?.measure(Constraints())
        } else {
            null
        }

        // Entrance and exit: the HUD scales and fades from its right edge; the sheet slides.
        val hudness = 1f - p
        val scale = 1f - (1f - e) * 0.08f * hudness
        val slide = (1f - e) * p * (sheetH + bottom)
        val cardAlpha = lerp(e, 1f, p).coerceIn(0f, 1f)
        val layer: GraphicsLayerScope.() -> Unit = {
            scaleX = scale
            scaleY = scale
            translationY = slide
            alpha = cardAlpha
            transformOrigin = TransformOrigin(1f, 0.5f)
        }

        layout(w, h) {
            scrim.placeWithLayer(0, 0) { alpha = e * lerp(0.14f, 0.40f, p) }
            tab?.placeWithLayer(w - tab.width, anchor - tab.height / 2) { alpha = e * hudness }
            glass.placeWithLayer(x, y, layerBlock = layer)
            hudPlaceable?.placeWithLayer(x, y) {
                layer()
                alpha = cardAlpha * (1f - p / 0.45f).coerceIn(0f, 1f)
            }
            sheetPlaceable?.placeWithLayer(x, y) {
                layer()
                // Scrolled content must stay inside the rounded top corners.
                this.shape = shape
                clip = true
                alpha = cardAlpha * ((p - 0.3f) / 0.7f).coerceIn(0f, 1f)
            }
        }
    }
}

private const val DISMISS_DRAG_PX = 360f
private const val FLING_VELOCITY = 1_500f
