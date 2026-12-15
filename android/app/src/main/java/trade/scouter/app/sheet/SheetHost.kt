package trade.scouter.app.sheet

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import trade.scouter.app.R
import trade.scouter.app.overlay.EdgeHandle
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.EmphasizedAccelerate
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.glass

private enum class Slot { Scrim, Tab, Glass, Hud, Sheet }

/**
 * One glass container in the translucent activity's own window, in two shapes:
 * - HUD: a compact card beside the right edge, centred on [anchorY] (the pill's centre on screen),
 *   with a replica of the edge handle where the pill was (the pill window is removed while any
 *   sheet is up, so nothing can sit over the Seed Vault prompt).
 * - Sheet: the bottom trade sheet.
 * [expanded] morphs one into the other as a container transform: bounds and corners animate
 * while the contents cross-fade. With a pill [anchorY] the HUD grows out of the pill (scale and
 * fade with the pill's edge and height as the origin); without one it scales in slightly from the
 * edge; the sheet slides up. A tap outside, back, a drag down on the handle, or a new
 * [dismissRequest] animates out, then [onDismissed]. With animations off, every step is instant.
 */
@Composable
fun SheetHost(
    expanded: Boolean,
    anchorY: Int?,
    tone: GlassTone,
    onDismissed: () -> Unit,
    hud: @Composable () -> Unit,
    sheet: @Composable (dragHandle: Modifier) -> Unit,
    dismissRequest: Int = 0,
    blurred: Boolean = false,
) {
    val horizon = ImageBitmap.imageResource(R.drawable.scouter_horizon)
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val startedExpanded = remember { expanded }
    // The HUD grows out of the pill only when there is a pill to grow from.
    val grows = remember { anchorY != null && !expanded }
    val enter = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val morph = remember { Animatable(if (expanded) 1f else 0f) }
    val drag = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) enter.animateTo(1f, tween(if (startedExpanded) 300 else if (grows) 300 else 220, easing = EmphasizedDecelerate))
    }
    // The full sheet's first composition (chart, form) is heavy. Compose it invisibly for a frame
    // before the morph starts, so the morph does not lose its first ~200 ms to that frame.
    var sheetPrimed by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (expanded && !sheetPrimed) {
            sheetPrimed = true
            withFrameNanos { }
            withFrameNanos { }
        }
        val target = if (expanded) 1f else 0f
        if (reducedMotion) morph.snapTo(target) else morph.animateTo(target, tween(320, easing = Emphasized))
    }

    fun dismiss() {
        if (dismissing) return
        dismissing = true
        scope.launch {
            if (!reducedMotion) enter.animateTo(0f, tween(if (morph.value > 0.5f) 220 else if (grows) 200 else 160, easing = EmphasizedAccelerate))
            onDismissed()
        }
    }
    BackHandler { dismiss() }
    LaunchedEffect(dismissRequest) { if (dismissRequest > 0) dismiss() }

    val insets = WindowInsets.safeDrawing.union(WindowInsets.ime)
    val dragHandle = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta -> scope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) } },
        onDragStopped = { velocity ->
            if (drag.value > DISMISS_DRAG_PX || velocity > FLING_VELOCITY) dismiss() else drag.animateTo(0f, tween(200))
        },
    )

    val blurRadius by animateDpAsState(
        targetValue = if (blurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 14.dp else 0.dp,
        animationSpec = if (reducedMotion) snap() else tween(200, easing = Emphasized),
        label = "sheetBlur",
    )

    SubcomposeLayout(
        Modifier
            .fillMaxSize()
            .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius, BlurredEdgeTreatment.Rectangle) else Modifier),
    ) { constraints ->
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
        val sheetPlaceable = if (p > 0f || sheetPrimed) {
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

        val topRadius = lerp(26f, 32f, p).dp
        val bottomRadius = lerp(26f, 0f, p).dp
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
                    .glass(shape, tone, glow = 0.46f - 0.2f * p)
                    .clip(shape)
                    .drawWithCache {
                        // Keep the highlight above market data. Warnings keep their own warm light.
                        val warn = tone == GlassTone.Caution || tone == GlassTone.Danger
                        val band = IntSize(size.width.roundToInt(), 102.dp.roundToPx())
                        val lift = IntOffset(0, -36.dp.roundToPx())
                        val shade = Brush.verticalGradient(listOf(Color(0x46101621), Color(0x93060910)))
                        onDrawBehind {
                            drawRect(shade)
                            if (!warn) drawImage(horizon, dstOffset = lift, dstSize = band, alpha = 0.22f, blendMode = BlendMode.Screen)
                        }
                    }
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

        // Entrance and exit: the HUD scales and fades from its right edge (out of the pill, when
        // there is one: the pivot is the pill's height on the card, which is clamped to the safe
        // area); the sheet slides.
        val hudness = 1f - p
        val shrink = if (grows) 0.45f else 0.08f
        val scale = 1f - (1f - e) * shrink * hudness
        val slide = (1f - e) * p * (sheetH + bottom)
        // Growing from the pill, the card becomes opaque a little ahead of its size.
        val cardAlpha = lerp(if (grows) (e * 1.6f).coerceAtMost(1f) else e, 1f, p).coerceIn(0f, 1f)
        val pivotY = if (grows && hudH > 0) lerp(((anchor - hudY).toFloat() / hudH).coerceIn(0f, 1f), 0.5f, p) else 0.5f
        val layer: GraphicsLayerScope.() -> Unit = {
            scaleX = scale
            scaleY = scale
            translationY = slide
            alpha = cardAlpha
            transformOrigin = TransformOrigin(1f, pivotY)
        }

        layout(w, h) {
            scrim.placeWithLayer(0, 0) {
                val dim = if (trade.scouter.app.BuildConfig.HAS_SCANNER) lerp(0.24f, 0.46f, p) else lerp(0.53f, 0.62f, p)
                alpha = e * dim
            }
            tab?.placeWithLayer(w - tab.width, anchor - tab.height / 2) { alpha = e * hudness }
            glass.placeWithLayer(x, y, layerBlock = layer)
            hudPlaceable?.placeWithLayer(x, y) {
                layer()
                alpha = cardAlpha * (1f - p / 0.45f).coerceIn(0f, 1f)
            }
            // Placed (invisible) while primed for an expand, so its first draw happens before the morph
            // too; not placed over the HUD once collapsed, where it would take the HUD's touches.
            if (p > 0f || expanded) sheetPlaceable?.placeWithLayer(x, y) {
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
