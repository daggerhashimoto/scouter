package trade.scouter.app.ui.components

import androidx.compose.animation.animateColorAsState
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import trade.scouter.app.lab.LabLog
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.GlassHairline
import trade.scouter.app.ui.theme.GlassInset
import trade.scouter.app.ui.theme.GlassInsetBorder
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.VioletText
import trade.scouter.app.ui.theme.glass
import kotlin.math.roundToInt
import trade.scouter.app.wallet.LocalWalletKind

// The Obsidian Glass kit used by the pill, the HUD and the trade sheet.

/** A glass panel: [glass] behind, content clipped to [shape]. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tone: GlassTone = GlassTone.Neutral,
    outer: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.glass(shape, tone, outer).clip(shape), content = content)
}

/** A recessed well inside glass: chart card, quote strip, inputs. */
fun Modifier.glassInset(shape: Shape = RoundedCornerShape(14.dp)): Modifier =
    clip(shape).background(GlassInset).border(1.dp, GlassInsetBorder, shape)

/** Status badges. Copycat is amber by the palette, but takes the danger tone when the verdict is DANGER. */
enum class BadgeKind(val label: String, val color: Color) {
    VERIFIED("VERIFIED", Mint),
    XSTOCK("xSTOCK", VioletText),
    CAUTION("CAUTION", Amber),
    COPYCAT("COPYCAT", Amber),
    COPYCAT_DANGER("COPYCAT", Crimson),
    DANGER("DANGER", Crimson),
    UNVERIFIED("UNVERIFIED", TextMuted),
}

@Composable
fun StatusBadge(kind: BadgeKind, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    val fillAlpha = if (kind == BadgeKind.UNVERIFIED) 0.08f else 0.15f
    Text(
        kind.label,
        modifier
            .clip(shape)
            .background(kind.color.copy(alpha = fillAlpha))
            .border(1.dp, kind.color.copy(alpha = 0.32f), shape)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        style = HudType.Badge,
        color = if (kind == BadgeKind.XSTOCK) VioletText else kind.color,
        maxLines = 1,
    )
}

/** Pill-shaped choice chip; the selected one is filled mint. */
@Composable
fun GlassChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = CircleShape
    val fill by animateColorAsState(if (selected) Mint else Color.White.copy(alpha = 0.04f), label = "chip")
    Box(
        modifier
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, if (selected) Mint else Color.White.copy(alpha = 0.12f), shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = if (selected) HudType.ValueStrong.copy(fontSize = HudType.Cta.fontSize * 0.93f) else HudType.Value.copy(fontSize = HudType.Cta.fontSize * 0.93f),
            color = if (selected) OnMint else TextPrimary,
            maxLines = 1,
        )
    }
}

/** Text tabs: the selected one in mint, the rest muted. [label] turns an option into its text. */
@Composable
fun TextTabs(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (String) -> String = { it },
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { option ->
            val on = option == selected
            Text(
                label(option),
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Tab) { onSelect(option) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                style = HudType.Label.copy(fontSize = HudType.Value.fontSize),
                color = if (on) Mint else TextMuted,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Two- or three-way segmented control on a recessed capsule track. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accent: (T) -> Color = { TextPrimary },
) {
    Row(
        modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .padding(3.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            Text(
                label(option),
                Modifier
                    .clip(CircleShape)
                    .background(if (on) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                style = HudType.Label.copy(fontSize = HudType.Value.fontSize),
                color = if (on) accent(option) else TextMuted,
                maxLines = 1,
            )
        }
    }
}

/** One cell of a [MetricStrip]: a muted label and its value. */
data class Metric(val label: String, val value: String, val color: Color = TextPrimary)

/** "Top pool $1.8M | Top10 14% | Mint revoked": cells separated by thin vertical hairlines. */
@Composable
fun MetricStrip(metrics: List<Metric>, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        metrics.forEachIndexed { i, m ->
            if (i > 0) {
                Box(Modifier.padding(horizontal = 9.dp).width(1.dp).height(12.dp).background(GlassHairline))
            }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = TextMuted)) { append(m.label) }
                    append(" ")
                    withStyle(SpanStyle(color = m.color, fontFeatureSettings = "tnum")) { append(m.value) }
                },
                style = HudType.Label,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** 1 dp hairline across glass. */
@Composable
fun GlassDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(GlassHairline))
}

/** The one primary action: mint outline on a mint-tinted fill, as on the trade sheet. */
@Composable
fun PrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = Mint,
    leading: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val alpha = if (enabled) 1f else 0.42f
    Row(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.08f))))
            .border(1.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.45f))), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Text(text, style = HudType.Cta, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Secondary, quiet action: text with an optional leading glyph. */
@Composable
fun QuietAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = TextPrimary,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, style = HudType.Value, color = color, maxLines = 1)
        trailing?.invoke(this)
    }
}

/** Loading placeholder with a slow sheen. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(6.dp)) {
    val shift by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart),
        label = "shift",
    )
    Box(
        modifier.clip(shape).drawBehind {
            val w = size.width
            drawRect(Color.White.copy(alpha = 0.05f))
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent),
                    start = Offset(w * shift - w * 0.5f, 0f),
                    end = Offset(w * shift, size.height),
                ),
            )
        },
    )
}

/** Close-price line with a soft fill below it, tinted by direction. Draws itself in from the left once. */
@Composable
fun Sparkline(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    if (values.size < 2) return
    val reducedMotion = rememberReducedMotion()
    val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reducedMotion) reveal.animateTo(1f, tween(500, easing = EmphasizedDecelerate)) }
    Canvas(modifier.semantics { contentDescription = "Price trend" }) {
        val shown = reveal.value
        val hi = values.max()
        val lo = values.min()
        val range = (hi - lo).takeIf { it > 0 } ?: 1.0
        val pad = 2.dp.toPx()
        val h = size.height - pad * 2
        val step = size.width / (values.size - 1)
        fun y(v: Double) = (pad + h * (1 - (v - lo) / range)).toFloat()
        val line = Path()
        values.forEachIndexed { i, v -> if (i == 0) line.moveTo(0f, y(v)) else line.lineTo(i * step, y(v)) }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        // Revealed left to right; the end dot lands as the line reaches it.
        clipRect(right = size.width * shown + 2.dp.toPx()) {
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0f))))
            drawPath(line, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val dot = ((shown - 0.85f) / 0.15f).coerceIn(0f, 1f)
        if (dot > 0f) drawCircle(color.copy(alpha = dot), 2.4.dp.toPx() * (0.5f + 0.5f * dot), Offset(size.width, y(values.last())))
    }
}

/**
 * "Hold to swap anyway": the deliberate CTA for a real swap of a DANGER or COPYCAT token. Holding
 * fills it left to right over [HoldGate.DURATION_MS] with a light tick at each step; lifting early
 * drains it. Completing plays the confirm haptic and calls [onConfirmed] once. The timing is
 * [HoldGate]'s, on the wall clock, so "remove animations" can't shorten it. A plain tap does
 * nothing; TalkBack's double-tap-and-hold (the long-click action) confirms.
 */
@Composable
fun HoldToConfirm(
    text: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = Crimson,
    leading: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val confirmed by rememberUpdatedState(onConfirmed)
    val gate = remember { HoldGate() }
    var progress by remember { mutableFloatStateOf(0f) }
    var drain by remember { mutableStateOf<Job?>(null) }

    fun complete() {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        LabLog.log("Hold to confirm: completed")
        progress = 1f
        confirmed()
        // Re-arm after a moment, e.g. if the confirm dialog is cancelled.
        drain = scope.launch {
            delay(900)
            gate.reset()
            animate(progress, 0f, animationSpec = tween(260)) { v, _ -> progress = v }
        }
    }

    val alpha = if (enabled) 1f else 0.42f
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(accent.copy(alpha = 0.08f))
            .drawBehind {
                if (progress > 0f) drawRect(accent.copy(alpha = 0.34f), size = size.copy(width = size.width * progress))
                // Tick marks where the haptic ticks land.
                for (i in 1 until gate.ticks) {
                    val x = size.width * i / gate.ticks
                    drawLine(accent.copy(alpha = if (progress * gate.ticks >= i) 0.55f else 0.22f), Offset(x, size.height - 7.dp.toPx()), Offset(x, size.height - 3.dp.toPx()), 1.dp.toPx())
                }
            }
            .border(1.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.45f))), shape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                stateDescription = "Touch and hold to confirm"
                if (!enabled) disabled()
                onLongClick(label = text) {
                    if (enabled && gate.accessibilityHold() == HoldEvent.COMPLETE) complete()
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    drain?.cancel()
                    gate.press(SystemClock.uptimeMillis())
                    val frames = scope.launch {
                        while (true) {
                            withFrameMillis { }
                            val now = SystemClock.uptimeMillis()
                            val event = gate.update(now)
                            progress = gate.progress(now)
                            when (event) {
                                HoldEvent.TICK -> haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                HoldEvent.COMPLETE -> {
                                    complete()
                                    break
                                }
                                else -> Unit
                            }
                        }
                    }
                    waitForUpOrCancellation()
                    frames.cancel()
                    when (gate.release(SystemClock.uptimeMillis())) {
                        HoldEvent.COMPLETE -> complete()
                        HoldEvent.RESET -> {
                            val from = progress
                            drain = scope.launch { animate(from, 0f, animationSpec = tween(220, easing = FastOutSlowInEasing)) { v, _ -> progress = v } }
                        }
                        else -> Unit
                    }
                }
            }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Text(text, style = HudType.Cta, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The slider's thumb position in px, its travel, and the commit gate. Main thread only. */
private class SlideState {
    val gate = SwipeGate()
    var offset by mutableFloatStateOf(0f)

    /** Thumb travel in px: the track width less the thumb and its inset on both sides. */
    var travel = 1f
    var motion: Job? = null
    val fraction: Float get() = (offset / travel).coerceIn(0f, 1f)
}

/**
 * "Swipe to Trade": drag anywhere on the track. The rules are [SwipeGate]'s: release past 62 %, a
 * rightward fling, or a drag to 95 % commits; anything else springs back. On commit the thumb runs
 * to the end and then [onComplete] fires, once. A tap on the track (or the accessibility click)
 * commits too. Only navigates; it never signs anything.
 */
@Composable
fun SwipeToTrade(label: String, tone: GlassTone, onComplete: () -> Unit, modifier: Modifier = Modifier) {
    val loud = tone == GlassTone.Danger || tone == GlassTone.Caution
    val accent = tone.accent ?: Mint
    val trackShape = CircleShape
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val complete by rememberUpdatedState(onComplete)
    val state = remember { SlideState() }

    fun commit() {
        state.motion?.cancel()
        state.motion = scope.launch {
            val remaining = 1f - state.fraction
            try {
                animate(state.offset, state.travel, animationSpec = tween((70 + 110 * remaining).roundToInt(), easing = FastOutSlowInEasing)) { v, _ ->
                    state.offset = v
                }
            } finally {
                complete() // even if the run to the end is cut short: the commit already happened
            }
            // Normally the HUD has morphed into the sheet by now and this is gone. If not, re-arm.
            delay(RESET_AFTER_COMMIT_MS)
            state.gate.reset()
            animate(state.offset, 0f, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { v, _ -> state.offset = v }
        }
    }

    fun springBack(velocityPx: Float) {
        state.motion?.cancel()
        state.motion = scope.launch {
            animate(state.offset, 0f, initialVelocity = velocityPx.coerceAtMost(0f), animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)) { v, _ ->
                state.offset = v.coerceIn(0f, state.travel)
            }
        }
    }

    fun tap() {
        if (state.gate.onTap() == SwipeEvent.COMMIT) commit()
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(trackShape)
            .then(
                if (loud) {
                    Modifier.background(accent.copy(alpha = 0.12f)).border(1.dp, accent.copy(alpha = 0.55f), trackShape)
                } else {
                    Modifier.background(Brush.verticalGradient(listOf(Color(0xFF3AF7AA), Mint, Color(0xFF0FD487))))
                },
            )
            .clickable(role = Role.Button, onClickLabel = label, onClick = ::tap)
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    if (!state.gate.committed) {
                        val previous = state.fraction
                        state.offset = (state.offset + delta).coerceIn(0f, state.travel)
                        when (state.gate.onDrag(previous, state.fraction)) {
                            SwipeEvent.ARMED -> haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            SwipeEvent.COMMIT -> {
                                LabLog.log("Swipe committed mid-drag at ${(state.fraction * 100).roundToInt()}%")
                                commit()
                            }
                            else -> Unit
                        }
                    }
                },
                onDragStarted = { if (!state.gate.committed) state.motion?.cancel() },
                onDragStopped = { velocityPx ->
                    val event = state.gate.onRelease(state.fraction, velocityPx / density.density)
                    LabLog.log("Swipe release at ${(state.fraction * 100).roundToInt()}%, ${(velocityPx / density.density).roundToInt()} dp/s: $event")
                    when (event) {
                        SwipeEvent.COMMIT -> commit()
                        SwipeEvent.SPRING_BACK -> springBack(velocityPx)
                        else -> Unit
                    }
                },
            ),
    ) {
        val thumb = 44.dp
        val inset = 4.dp
        // The thumb starts `inset` in from the left and must stop `inset` in from the right.
        state.travel = with(density) { (maxWidth - thumb - inset * 2).toPx() }.coerceAtLeast(1f)
        Row(
            Modifier.align(Alignment.Center).graphicsLayer { alpha = (1f - state.fraction * 1.6f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(label, style = HudType.Cta, color = if (loud) accent else OnMint)
            ArrowGlyph(if (loud) accent else OnMint, Modifier.size(width = 14.dp, height = 12.dp))
        }
        Box(
            Modifier
                .padding(inset)
                .offset { IntOffset(state.offset.coerceIn(0f, state.travel).roundToInt(), 0) }
                .size(thumb)
                .clip(CircleShape)
                .background(if (loud) accent.copy(alpha = 0.22f) else OnMint.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center,
        ) {
            ChevronGlyph(if (loud) accent else Mint, Modifier.size(width = 9.dp, height = 14.dp))
        }
    }
}

/** After a commit, how long the slider waits before re-arming in case it is still on screen. */
private const val RESET_AFTER_COMMIT_MS = 1_200L

/** → drawn as a path, so it matches stroke weights everywhere. */
@Composable
fun ArrowGlyph(color: Color, modifier: Modifier = Modifier, stroke: Dp = 1.8.dp) {
    Canvas(modifier) {
        val s = stroke.toPx()
        val midY = size.height / 2
        drawLine(color, Offset(0f, midY), Offset(size.width - s / 2, midY), s, StrokeCap.Round)
        val head = Path().apply {
            moveTo(size.width - size.height / 2, 0f + s / 2)
            lineTo(size.width - s / 2, midY)
            lineTo(size.width - size.height / 2, size.height - s / 2)
        }
        drawPath(head, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** › pointing right; [flip] points it left (back). */
@Composable
fun ChevronGlyph(color: Color, modifier: Modifier = Modifier, flip: Boolean = false, stroke: Dp = 2.dp) {
    Canvas(modifier) {
        val s = stroke.toPx()
        val (from, to) = if (flip) size.width - s to s else s to size.width - s
        val p = Path().apply {
            moveTo(from, s)
            lineTo(to, size.height / 2)
            lineTo(from, size.height - s)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** ⌄ for collapsible sections; [up] flips it. */
@Composable
fun DisclosureGlyph(color: Color, up: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.graphicsLayer { rotationZ = if (up) 180f else 0f }) {
        val s = 1.6.dp.toPx()
        val p = Path().apply {
            moveTo(s, size.height * 0.3f)
            lineTo(size.width / 2, size.height * 0.75f)
            lineTo(size.width - s, size.height * 0.3f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A drawn fingerprint: nested open arcs, for the wallet action (Seed Vault on a Seeker). */
@Composable
fun FingerprintGlyph(color: Color, modifier: Modifier = Modifier) {
    val label = LocalWalletKind.current.action
    Canvas(modifier.semantics { contentDescription = label }) {
        val s = 1.5.dp.toPx()
        val c = Offset(size.width / 2, size.height * 0.56f)
        val rings = listOf(0.14f to (200f to 300f), 0.27f to (190f to 330f), 0.40f to (185f to 345f), 0.52f to (200f to 300f))
        rings.forEach { (r, sweep) ->
            val radius = size.minDimension * r
            drawArc(
                color,
                startAngle = sweep.first - 180f,
                sweepAngle = sweep.second - sweep.first + 40f,
                useCenter = false,
                topLeft = Offset(c.x - radius, c.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(s, cap = StrokeCap.Round),
            )
        }
        drawLine(color, Offset(c.x, c.y - size.minDimension * 0.04f), Offset(c.x, c.y + size.minDimension * 0.30f), s, StrokeCap.Round)
    }
}

/**
 * A HUD price with the zero run of a tiny price written as a subscript count, so
 * `$0.000001872` reads `$0.0₅1872` and fits beside the sparkline.
 */
fun hudPriceText(value: Double?): AnnotatedString {
    val parts = hudPriceParts(value)
    return buildAnnotatedString {
        // Screen readers would say "$0.071774" for `$0.0₇1774`: tag the range with the plain value for [spokenPrices].
        if (parts.zeros > 0) pushStringAnnotation(SPOKEN_TAG, hudPricePlain(value))
        append(parts.lead)
        if (parts.zeros > 0) {
            withStyle(SpanStyle(fontSize = 0.58.em, baselineShift = BaselineShift(-0.16f))) { append(parts.zeros.toString()) }
            append(parts.digits)
            pop()
        }
    }
}

private const val SPOKEN_TAG = "spoken"

/**
 * What a screen reader should say for [this] text: every [hudPriceText] price in it is replaced by
 * its plain value (`$0.0₇1774` → `$0.00000001774`). Null when the text has no subscript price.
 */
fun AnnotatedString.spokenText(): String? {
    val prices = getStringAnnotations(SPOKEN_TAG, 0, length).sortedBy { it.start }
    if (prices.isEmpty()) return null
    val shown = text
    return buildString {
        var at = 0
        prices.forEach { price ->
            if (price.start < at) return@forEach
            append(shown, at, price.start)
            append(price.item)
            at = price.end
        }
        append(shown, at, shown.length)
    }
}

/**
 * For a Text showing [text]: a contentDescription that reads its subscript-zero prices in full.
 * Use it wherever [hudPriceText] is shown, alone or inside a longer line. A no-op for other text.
 */
fun Modifier.spokenPrices(text: AnnotatedString): Modifier {
    val spoken = text.spokenText() ?: return this
    return semantics { contentDescription = spoken }
}

/** Tone for a whole status: the HUD card's hairline and glow follow it. */
fun BadgeKind.tone(): GlassTone = when (this) {
    BadgeKind.VERIFIED -> GlassTone.Verified
    BadgeKind.XSTOCK -> GlassTone.XStock
    BadgeKind.CAUTION, BadgeKind.COPYCAT -> GlassTone.Caution
    BadgeKind.COPYCAT_DANGER, BadgeKind.DANGER -> GlassTone.Danger
    BadgeKind.UNVERIFIED -> GlassTone.Neutral
}
