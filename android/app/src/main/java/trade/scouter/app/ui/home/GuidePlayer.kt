package trade.scouter.app.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import trade.scouter.app.ui.components.CheckGlyph
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.ScouterLogo
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Width in px of the Seeker captures. Every coordinate in a [GuideScene] is measured in this space,
 * relative to the top-left of its screen's image, so scenes read the same on any phone width.
 */
internal const val GuideSourceWidth = 1200f

/** One captured Seeker screen. [height] is in source px; the shipped bitmap may be any resolution. */
@Immutable
internal data class GuideScreen(
    @DrawableRes val image: Int,
    val height: Int,
    /**
     * Collapsed app bar of a scrolling settings list. Until the camera top reaches [pinnedBarFrom] the
     * screen's own top strip (the arrow and icons of the expanded bar) stays pinned and the page
     * scrolls under it; the collapsed bar has replaced it by [pinnedBarFull].
     */
    @DrawableRes val pinnedBar: Int? = null,
    val pinnedBarHeight: Int = 0,
    val pinnedBarFrom: Int = 0,
    val pinnedBarFull: Int = 0,
)

@Immutable
internal data class GuideRect(val left: Int, val top: Int, val right: Int, val bottom: Int, val corner: Int = 40)

internal sealed interface GuideAction {
    /** Nothing to touch: the frame is the point. */
    data object Watch : GuideAction

    /**
     * A press at [x], [y]. The finger arrives from where it last lifted, or from below like a thumb;
     * [fromX], [fromY] name another way in when that path would cross a control it must not suggest.
     */
    data class Tap(val x: Int, val y: Int, val fromX: Int = -1, val fromY: Int = -1) : GuideAction

    /** A drag up the screen, then a fling that carries the camera top to [to]. */
    data class Scroll(val to: Int) : GuideAction

    /** Android's back gesture: a swipe in from the left edge that carries the page away. */
    data object Back : GuideAction
}

/** How a beat's screen replaces the one before it. */
internal enum class GuideEnter {
    /** In-place change on the same page: a switch flips, a menu opens over it. The two captures share most pixels. */
    Fade,

    /**
     * A different screen in the same place, such as a dialog taking over from a page or closing back to
     * it: the old capture is gone before the new one comes up, so the two are never readable at once.
     */
    Replace,

    /** Navigation into a new page, which slides in from the right. */
    Push,

    /** The new screen opens out of the point that was just tapped. */
    Reveal,

    /** A swipe down from the top edge pulls the new screen over the old one, as the shade does. */
    Drop,

    /** Android's back gesture: a swipe from the left edge carries the page off, and the one before it is back. */
    Pop,

    /** A part of the new screen ([GuideBeat.from]) slides out from its right edge over the old screen. */
    Expand,

    /** A part of the old screen ([GuideBeat.from]) draws back into its right edge and leaves the new screen. */
    Retract,
}

/** A small sign on a [GuidePlate]. */
internal enum class GuidePlateMark { None, Check, Lock }

/**
 * What the window shows where there is no capture: Scouter itself, after a dialog closes or a back
 * gesture lands in it, or a screen Android lets nobody capture.
 */
@Immutable
internal data class GuidePlate(
    val text: String,
    val mark: GuidePlateMark = GuidePlateMark.None,
    /** Scouter's logo above the text. Off when the plate stands for a screen that is not Scouter's. */
    val logo: Boolean = true,
    /** A quieter second line. */
    val note: String = "",
    /** Label of the page's own button this plate points down at (see [GuideScene.pageSteps]). */
    val pointer: String = "",
)

/** One moment of the guide: where the camera sits, what the finger does, and which step it teaches. */
@Immutable
internal data class GuideBeat(
    val screen: Int,
    val top: Int,
    val action: GuideAction = GuideAction.Watch,
    val step: Int = 0,
    val enter: GuideEnter = GuideEnter.Fade,
    /** Control the user has to find; outlined while the beat plays. */
    val focus: GuideRect? = null,
    /** Rest in ms after the action. */
    val hold: Int = 900,
    /** The tap closes this screen (a dialog): it fades away before the next beat comes in. */
    val dismiss: Boolean = false,
    /**
     * With [dismiss], or on a back swipe ([GuideAction.Back], [GuideEnter.Pop]): what the swipe or the
     * closed dialog uncovers is shown already under the next beat's step. The caption always names the
     * next thing to do, so a result is read under it; after the last beat nothing is left and it says so.
     */
    val landing: Boolean = false,
    /**
     * Height in source px, from the window's top, where this beat's edge swipe starts. Set it when
     * the usual thumb height would put the fingertip on a row's icon, which reads as a tap on that row.
     */
    val edgeY: Int = -1,
    /**
     * With [GuideEnter.Retract]: the part of the screen before this one that draws back. With
     * [GuideEnter.Replace]: the only part that differs between the two captures, so the rest of the
     * window stays still while that part changes.
     */
    val from: GuideRect? = null,
)

@Immutable
internal data class GuideScene(
    val screens: List<GuideScreen>,
    val beats: List<GuideBeat>,
    /** One short instruction per step, shown under the screen as the matching beat plays. */
    val steps: List<String>,
    /** Height in source px of the window onto each screen. */
    val viewHeight: Int = 860,
    /** Frame held still once the permission is granted. */
    val doneScreen: Int = 0,
    /**
     * Steps whose press is a button of Scouter's own page, under the window, not something in the
     * picture: the plate points down at it and the page marks that button.
     */
    val pageSteps: Set<Int> = emptySet(),
    /**
     * What the plate says while a step rests on it. A step without an entry gets [doneLabel] with a
     * check when the scene has one, else "Back in Scouter".
     */
    val plates: Map<Int, GuidePlate> = emptyMap(),
    val doneTop: Int = 0,
    val doneLabel: String = "",
)

private class GuideFrames(val screens: List<ImageBitmap?>, val bars: List<ImageBitmap?>)

/**
 * Decodes a scene's frames off the main thread. Resets immediately when [scene] or [onlyScreen]
 * changes so a canvas never indexes stale bitmaps, and decodes only [onlyScreen] when showing the
 * static granted frame.
 */
@Composable
private fun rememberGuideFrames(scene: GuideScene, onlyScreen: Int? = null): GuideFrames? {
    val resources = LocalResources.current
    // Hardware bitmaps keep the decoded frames out of the Java heap; the preview renderer cannot draw them.
    val hardware = !LocalInspectionMode.current
    val frames by produceState<GuideFrames?>(null, scene, onlyScreen) {
        value = null
        value = withContext(Dispatchers.Default) {
            val options = BitmapFactory.Options().apply {
                if (hardware) inPreferredConfig = Bitmap.Config.HARDWARE
            }
            fun load(id: Int): ImageBitmap? {
                ensureActive()
                return BitmapFactory.decodeResource(resources, id, options)?.asImageBitmap()
            }
            val screens = scene.screens.mapIndexed { index, screen ->
                if (onlyScreen != null && index != onlyScreen) {
                    null
                } else {
                    load(screen.image) ?: return@withContext null
                }
            }
            val bars = scene.screens.mapIndexed { index, screen ->
                if (onlyScreen != null && index != onlyScreen) null else screen.pinnedBar?.let(::load)
            }
            GuideFrames(screens = screens, bars = bars)
        }
    }
    return frames
}

/** Everything the canvas reads each frame. Positions are in source px inside the viewport. */
@Stable
private class GuideState(scene: GuideScene) {
    var screen by mutableIntStateOf(scene.beats.first().screen)
    val top = Animatable(scene.beats.first().top.toFloat())

    /** Opacity of the settled screen; below 1 only while a new loop dissolves in over the plate. */
    val screenAlpha = Animatable(1f)

    /** Outgoing layer while a transition runs; -1 when settled. */
    var fromScreen by mutableIntStateOf(-1)
    var fromTop by mutableFloatStateOf(0f)
    var fromAlpha by mutableFloatStateOf(1f)
    var enter by mutableStateOf(GuideEnter.Fade)
    val transition = Animatable(1f)
    var revealFrom by mutableStateOf(Offset.Zero)

    /** The beat's [GuideBeat.from] while its transition runs. */
    var part by mutableStateOf<GuideRect?>(null)

    val touch = Animatable(Offset.Zero, Offset.VectorConverter)
    val touchAlpha = Animatable(0f)
    val press = Animatable(0f)

    /** Where the finger last lifted, so its next move starts from there. Not drawn. */
    var lastTouch: Offset? = null

    var focus by mutableStateOf<GuideRect?>(null)
    val focusAlpha = Animatable(0f)

    /** Camera top the outline was placed at. It stays there while it fades, whatever the screen does next. */
    var focusTop by mutableFloatStateOf(0f)

    /** 0 until the first frame has faded in. */
    val intro = Animatable(0f)

    /** Back gesture progress: the settings page slides away to the right. */
    val exit = Animatable(0f)

    /** Opacity of the plate. */
    val plate = Animatable(0f)

    /** Step the plate was put up for. The caption may move on while the plate is still leaving. */
    var plateStep by mutableIntStateOf(-1)

    var step by mutableIntStateOf(scene.beats.first().step)

    /** The fingertip on screen is an edge swipe back: it carries Android's back arrow. */
    var backing by mutableStateOf(false)
}

// A finger that is still down speeds up; once it lets go the content coasts to a stop. Each coast
// starts at the speed its drag ended with, so nothing jumps on release.
private val Drag = FastOutLinearInEasing
private val Coast = CubicBezierEasing(0.2f, 0.46f, 0.3f, 1f)
private val PageCoast = CubicBezierEasing(0.3f, 0.26f, 0.2f, 1f)
private val ShadeCoast = CubicBezierEasing(0.3f, 0.5f, 0.2f, 1f)

private suspend fun GuideState.play(scene: GuideScene, reduced: Boolean) = coroutineScope {
    val view = scene.viewHeight.toFloat()

    // A tap's lift is still pending while the screen answers it. Every gesture waits for that lift
    // before it takes the fingertip over, so two animations never fight for it.
    var lifting: Job? = null

    /** The fingertip fades as it leaves the glass, still moving the way it was going. */
    fun lift(carry: Offset = Offset.Zero) {
        launch { press.animateTo(0f, tween(110)) }
        launch { touchAlpha.animateTo(0f, tween(140)) }
        if (carry != Offset.Zero) {
            launch { touch.animateTo(touch.value + carry, tween(140, easing = LinearOutSlowInEasing)) }
        }
    }

    suspend fun tap(action: GuideAction.Tap) {
        lifting?.join()
        backing = false
        val target = Offset(action.x.toFloat(), action.y - top.value)
        if (reduced) {
            // No motion: the fingertip rests on the control; it leaves in the frame the screen answers in (clearTouch).
            touch.snapTo(target)
            press.snapTo(1f)
            touchAlpha.snapTo(1f)
            delay(1200)
            lastTouch = target
            return
        } else {
            val from = if (action.fromX >= 0) {
                Offset(action.fromX.toFloat(), action.fromY - top.value)
            } else {
                lastTouch ?: Offset(
                    min(target.x + 110f, GuideSourceWidth - 40f),
                    min(target.y + 300f, view + 60f),
                )
            }
            touch.snapTo(from)
            launch { touchAlpha.animateTo(1f, tween(140)) }
            val travel = (280 + (target - from).getDistance() * 0.24f).roundToInt().coerceIn(320, 520)
            touch.animateTo(target, tween(travel, easing = FastOutSlowInEasing))
            delay(90)
        }
        press.animateTo(1f, tween(110))
        // Held down long enough to be seen as a press before anything answers it.
        delay(PressHold)
        lastTouch = target
        // The screen answers while the finger is still down; it lifts a moment later.
        lifting = launch {
            delay(160)
            lift()
        }
    }

    /** No motion: a resting fingertip goes in the same frame as the screen it pressed. */
    suspend fun clearTouch() {
        if (!reduced) return
        touchAlpha.snapTo(0f)
        press.snapTo(0f)
    }

    suspend fun scroll(action: GuideAction.Scroll) {
        lifting?.join()
        backing = false
        val to = action.to.toFloat()
        if (reduced) {
            // No motion: the fingertip rests where the drag starts, then the list is at the row.
            touch.snapTo(Offset(ScrollX, view * 0.74f))
            press.snapTo(0f)
            touchAlpha.snapTo(1f)
            delay(800)
            touchAlpha.snapTo(0f)
            top.snapTo(to)
            return
        }
        // The list follows the finger exactly while it is down, then coasts to the row.
        val from = Offset(ScrollX, view * 0.74f)
        val dragBy = min(view * 0.36f, (to - top.value) * 0.5f)
        val start = top.value
        touch.snapTo(from)
        touchAlpha.animateTo(1f, tween(140))
        press.animateTo(1f, tween(80))
        coroutineScope {
            launch { touch.animateTo(from - Offset(0f, dragBy), tween(300, easing = Drag)) }
            launch { top.animateTo(start + dragBy, tween(300, easing = Drag)) }
        }
        lift(carry = Offset(0f, -dragBy * 0.16f))
        top.animateTo(to, tween(840, easing = Coast))
        lastTouch = null
    }

    /** The fingertip comes down at the edge a swipe starts from and rests there, so the swipe is seen to start. */
    suspend fun land(at: Offset) {
        touch.snapTo(at)
        press.snapTo(0f)
        touchAlpha.animateTo(1f, tween(140))
        delay(EdgeRest - 250L)
        press.animateTo(1f, tween(110))
    }

    /** Thumb height of an edge swipe, unless the beat names one. */
    fun edgeY(beat: GuideBeat): Float = if (beat.edgeY >= 0) beat.edgeY.toFloat() else view * 0.70f

    /** [after] is the step the caption moves to once the page is let go and Scouter shows, or null. */
    suspend fun back(beat: GuideBeat, after: Int?) {
        lifting?.join()
        backing = true
        plateStep = step
        plate.snapTo(1f)
        val y = edgeY(beat)
        if (reduced) {
            // No motion: the fingertip rests at the edge the swipe starts from, then the page is gone.
            touch.snapTo(Offset(BackStart, y))
            press.snapTo(0f)
            touchAlpha.snapTo(1f)
            delay(800)
            touchAlpha.snapTo(0f)
            exit.snapTo(1f)
            after?.let { step = it }
            return
        }
        // The page is held by the finger for the first part of the swipe, then let go.
        val startX = BackStart
        land(Offset(startX, y))
        coroutineScope {
            launch { touch.animateTo(Offset(SwipeTo, y), tween(SwipeDrag, easing = Drag)) }
            launch { exit.animateTo((SwipeTo - startX) / GuideSourceWidth, tween(SwipeDrag, easing = Drag)) }
        }
        lift(carry = Offset((SwipeTo - startX) * 0.13f, 0f))
        // The plate is what the eye is on from here: its caption comes with it.
        after?.let { step = it }
        exit.animateTo(1f, tween(320, easing = PageCoast))
        lastTouch = null
    }

    /** The same swipe when a settings page is under this one: [transition] carries the page away. */
    suspend fun pop(beat: GuideBeat, after: Int?) {
        lifting?.join()
        backing = true
        val y = edgeY(beat)
        val startX = BackStart
        land(Offset(startX, y))
        coroutineScope {
            launch { touch.animateTo(Offset(SwipeTo, y), tween(SwipeDrag, easing = Drag)) }
            launch { transition.animateTo((SwipeTo - startX) / GuideSourceWidth, tween(SwipeDrag, easing = Drag)) }
        }
        lift(carry = Offset((SwipeTo - startX) * 0.13f, 0f))
        // The page under it is what the eye is on from here: its caption comes with it.
        after?.let { step = it }
        transition.animateTo(1f, tween(320, easing = PageCoast))
        lastTouch = null
    }

    suspend fun drop() {
        lifting?.join()
        backing = false
        val x = GuideSourceWidth * 0.5f
        val dragTo = view * 0.5f
        land(Offset(x, DropStart))
        coroutineScope {
            launch { touch.animateTo(Offset(x, dragTo), tween(SwipeDrag, easing = Drag)) }
            launch { transition.animateTo(dragTo / view, tween(SwipeDrag, easing = Drag)) }
        }
        lift(carry = Offset(0f, (dragTo - DropStart) * 0.13f))
        transition.animateTo(1f, tween(340, easing = ShadeCoast))
        lastTouch = null
    }

    /** First frame of a loop: faded in once; later loops dip through the stage so no two screens mix. */
    suspend fun restart(beat: GuideBeat) {
        lifting?.join()
        lastTouch = null
        touchAlpha.snapTo(0f)
        press.snapTo(0f)
        step = beat.step
        val first = intro.value < 1f
        if (!first && !reduced) {
            coroutineScope {
                launch { screenAlpha.animateTo(0f, tween(120, easing = LinearEasing)) }
                launch { plate.animateTo(0f, tween(120, easing = LinearEasing)) }
            }
        }
        fromScreen = -1
        screen = beat.screen
        top.snapTo(beat.top.toFloat())
        transition.snapTo(1f)
        plate.snapTo(0f)
        if (first) {
            exit.snapTo(0f)
            screenAlpha.snapTo(1f)
            if (reduced) intro.snapTo(1f) else intro.animateTo(1f, tween(260))
        } else {
            screenAlpha.snapTo(0f)
            exit.snapTo(0f)
            if (reduced) {
                screenAlpha.snapTo(1f)
            } else {
                delay(40)
                screenAlpha.animateTo(1f, tween(140, easing = LinearEasing))
            }
        }
    }

    /** [after] is the step the caption moves to once a back swipe has let this beat's screen show, or null. */
    suspend fun enter(beat: GuideBeat, after: Int? = null) {
        step = beat.step
        if (reduced && (beat.enter == GuideEnter.Drop || beat.enter == GuideEnter.Pop)) {
            // No motion: the fingertip rests at the edge the swipe starts from.
            lifting?.join()
            press.snapTo(0f)
            backing = beat.enter == GuideEnter.Pop
            touch.snapTo(
                if (beat.enter == GuideEnter.Drop) Offset(GuideSourceWidth * 0.5f, DropStart) else Offset(BackStart, edgeY(beat)),
            )
            touchAlpha.snapTo(1f)
            delay(800)
            touchAlpha.snapTo(0f)
        }
        clearTouch()
        // A capture that takes the plate's place: the plate's words leave first, so they never show through it.
        val kind = if (reduced) GuideEnter.Fade else beat.enter
        val overPlate = screenAlpha.value == 0f && plate.value > 0f && (kind == GuideEnter.Replace || kind == GuideEnter.Fade)
        if (overPlate && !reduced) plate.animateTo(0f, tween(140, easing = LinearEasing))
        fromScreen = screen
        fromTop = top.value
        fromAlpha = screenAlpha.value
        enter = kind
        part = beat.from
        revealFrom = lastTouch ?: Offset(GuideSourceWidth / 2f, view / 2f)
        screen = beat.screen
        top.snapTo(beat.top.toFloat())
        // Nothing to fade out when the plate was up: Replace starts at its half-way point.
        transition.snapTo(if (overPlate && enter == GuideEnter.Replace) 0.5f else 0f)
        screenAlpha.snapTo(1f)
        if (enter == GuideEnter.Replace) {
            // The fingertip leaves with the screen it pressed, not over the next one.
            lifting?.cancel()
            lifting = launch { lift() }
        }
        when {
            // No motion: the next screen is simply there.
            reduced -> transition.snapTo(1f)
            enter == GuideEnter.Push -> transition.animateTo(1f, tween(380, easing = Emphasized))
            enter == GuideEnter.Fade -> transition.animateTo(1f, tween(160, easing = LinearEasing))
            enter == GuideEnter.Replace -> transition.animateTo(1f, tween(if (overPlate) 160 else 300, easing = LinearEasing))
            enter == GuideEnter.Reveal -> transition.animateTo(1f, tween(420, easing = LinearEasing))
            enter == GuideEnter.Expand -> transition.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            enter == GuideEnter.Retract -> transition.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
            enter == GuideEnter.Drop -> drop()
            enter == GuideEnter.Pop -> pop(beat, after)
        }
        if (reduced) after?.let { step = it }
        fromScreen = -1
        // The new screen covers the stage again: nothing may show through it at the next change.
        if (exit.value == 0f) plate.snapTo(0f)
    }

    while (true) {
        scene.beats.forEachIndexed { index, beat ->
            // A new instruction or a new screen is read before the finger moves; a camera move only has to settle.
            val lead = when {
                index == 0 || reduced -> 0L
                // A swipe's result is on screen already; its own rest at the edge is the rest of the pause.
                beat.action == GuideAction.Back -> SwipeLead
                beat.step != step || beat.screen != screen -> ReadLead
                beat.top.toFloat() != top.value -> 320L
                else -> 0L
            }
            val swipeIn = beat.screen != screen && (beat.enter == GuideEnter.Pop || beat.enter == GuideEnter.Drop)
            // The outline stays only when this beat points at the same control in the same place.
            val keep = index > 0 && beat.focus != null && beat.focus == focus && beat.top.toFloat() == top.value
            val fading = when {
                keep || focusAlpha.value == 0f -> null
                // No motion: the old outline goes in the frame the screen changes.
                reduced -> {
                    focusAlpha.snapTo(0f)
                    null
                }
                else -> launch { focusAlpha.animateTo(0f, tween(110)) }
            }
            when {
                index == 0 -> restart(beat)
                beat.screen != screen -> {
                    if (swipeIn && !reduced) {
                        // The swipe is this step's own gesture, so its instruction shows first.
                        step = beat.step
                        delay(SwipeLead)
                    }
                    enter(
                        beat,
                        after = if (beat.landing && beat.enter == GuideEnter.Pop) scene.beats.getOrNull(index + 1)?.step else null,
                    )
                }
                else -> {
                    step = beat.step
                    clearTouch()
                    // Nothing covers the change here, so the old outline is gone before the new one shows.
                    fading?.join()
                    if (top.value != beat.top.toFloat()) {
                        if (reduced) {
                            top.snapTo(beat.top.toFloat())
                        } else {
                            top.animateTo(beat.top.toFloat(), tween(720, easing = FastOutSlowInEasing))
                        }
                    }
                }
            }

            fading?.join()
            focus = beat.focus
            focusTop = beat.top.toFloat()
            val outline = when {
                beat.focus == null -> null
                // No motion: the outline is there in the frame the screen is.
                reduced -> launch { focusAlpha.snapTo(1f) }
                else -> launch { focusAlpha.animateTo(1f, tween(200)) }
            }
            val gesture = beat.action != GuideAction.Watch
            if (gesture && !swipeIn) delay(lead)
            when (val action = beat.action) {
                is GuideAction.Tap -> tap(action)
                is GuideAction.Scroll -> scroll(action)
                // Landing in Scouter ends the step: the caption moves on, past the last step when none is left.
                GuideAction.Back -> back(
                    beat,
                    after = if (beat.landing) scene.beats.getOrNull(index + 1)?.step ?: scene.steps.size else null,
                )
                GuideAction.Watch -> Unit
            }
            if (beat.dismiss) {
                // The caption names the next thing to do: it comes in with the plate.
                val onPlate = scene.beats.getOrNull(index + 1)?.takeIf { beat.landing }
                // A closed dialog leaves first; only then does what was under it show.
                if (reduced) {
                    outline?.join()
                    lifting?.join()
                    touchAlpha.snapTo(0f)
                    focusAlpha.snapTo(0f)
                    screenAlpha.snapTo(0f)
                    onPlate?.let { step = it.step }
                    plateStep = step
                    if (beat.landing) plate.snapTo(1f)
                } else {
                    launch { focusAlpha.animateTo(0f, tween(110)) }
                    lift()
                    screenAlpha.animateTo(0f, tween(180, easing = LinearEasing))
                    lifting?.join()
                    onPlate?.let { step = it.step }
                    plateStep = step
                    if (beat.landing) plate.animateTo(1f, tween(200, easing = LinearEasing))
                }
            }
            // Without motion each still is held longer; a tap's own pause already covers its beat.
            val still = beat.action == GuideAction.Watch || beat.action == GuideAction.Back
            delay(if (reduced && still && beat.hold >= 200) beat.hold + 900L else beat.hold.toLong())
            outline?.join()
        }
    }
}

/** Where an edge swipe back starts, in source px: as near the edge as the whole fingertip still shows. */
private const val BackStart = 54f

/** Where a list drag starts, in source px: the empty right margin, so it does not read as a tap on a row. */
private const val ScrollX = 1100f

/** Time in ms to read a new instruction, or take in a new screen, before the fingertip moves. */
private const val ReadLead = 1300L

/** Pause in ms before the fingertip comes down for a back swipe or a pull-down, whose instruction is new. */
private const val SwipeLead = 300L

/** Time in ms from the fingertip appearing at an edge to the swipe starting. */
private const val EdgeRest = 600L

/** Time in ms a tap stays pressed before the screen answers it. */
private const val PressHold = 120L

/** Time in ms the finger holds the page during a swipe, before it lets go. */
private const val SwipeDrag = 420

/** How far across the screen the finger carries a page before it lets go, in source px: a little over half. */
private const val SwipeTo = 660f

/** Where a pull-down starts, in source px from the top: as near the edge as the whole fingertip still shows. */
private const val DropStart = 54f

/** Inside of Scouter's own panels, which a part-of-the-screen change dips through. */
private val PanelDip = Color(0xFF0B0E14)

private val StageShape = RoundedCornerShape(24.dp)
private val StageTop = Color(0xFF101520)
private val StageBottom = Color(0xFF080B11)
private val ScreenBlack = Color(0xFF05070A)

/**
 * A window onto real Seeker screens that plays [scene] on a loop: a fingertip travels to the control
 * and presses it, and the screen answers with the next real capture. The current instruction sits
 * under the window. With [granted] the guide rests on its finished frame. [onPageStep] gets the
 * step while the guide is back in Scouter pointing at one of the page's own buttons
 * ([GuideScene.pageSteps]), and -1 the rest of the time.
 */
@Composable
internal fun GuideStage(
    scene: GuideScene,
    modifier: Modifier = Modifier,
    granted: Boolean = false,
    accent: Color = IrisMint,
    onPageStep: ((Int) -> Unit)? = null,
) {
    val reduced = rememberReducedMotion()
    val frames = rememberGuideFrames(scene, onlyScreen = if (granted) scene.doneScreen else null)
    val state = remember(scene) { GuideState(scene) }
    val edge = if (granted) Mint else accent

    LaunchedEffect(scene, frames != null, granted, reduced) {
        if (frames != null && !granted) state.play(scene, reduced)
    }
    if (onPageStep != null) {
        val report by rememberUpdatedState(onPageStep)
        LaunchedEffect(state) {
            snapshotFlow {
                val onPlate = state.plate.value > 0.5f && state.screenAlpha.value < 0.5f
                if (onPlate && state.plateStep in scene.pageSteps) state.plateStep else -1
            }.collect { report(it) }
        }
        DisposableEffect(state) { onDispose { report(-1) } }
    }

    Column(
        modifier
            .fillMaxWidth()
            .clip(StageShape)
            .background(Brush.verticalGradient(listOf(StageTop, StageBottom)))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(edge.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f))),
                StageShape,
            )
            .clearAndSetSemantics {
                contentDescription = if (granted) {
                    scene.doneLabel
                } else {
                    scene.steps.mapIndexed { i, text -> "Step ${i + 1}: $text" }.joinToString(". ")
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(GuideSourceWidth / scene.viewHeight)
                .background(ScreenBlack),
        ) {
            if (!granted) GuidePlateView(scene, state)
            if (frames != null) {
                Canvas(Modifier.fillMaxSize()) {
                    if (granted) {
                        drawScreen(scene, frames, scene.doneScreen, scene.doneTop.toFloat())
                    } else {
                        drawGuide(scene, frames, state, accent)
                    }
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, StageBottom.copy(alpha = 0.88f)),
                            startY = size.height - 12.dp.toPx(),
                            endY = size.height,
                        ),
                    )
                    if (!granted) drawRect(ScreenBlack.copy(alpha = 1f - state.intro.value))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.07f)))
        GuideCaption(scene = scene, step = state.step, granted = granted, accent = accent, reduced = reduced)
    }
}

private val DefaultPlate = GuidePlate("Back in Scouter")

/** The plate under the captures: see [GuidePlate]. */
@Composable
private fun GuidePlateView(scene: GuideScene, state: GuideState) {
    val named = scene.plates[state.plateStep]
    val plate = named ?: DefaultPlate
    val result = named == null && scene.doneLabel.isNotEmpty()
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = state.plate.value }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (plate.logo) {
                ScouterLogo(Modifier.height(28.dp))
            } else if (plate.mark == GuidePlateMark.Lock) {
                LockGlyph(TextPrimary.copy(alpha = 0.86f), Modifier.size(width = 30.dp, height = 36.dp))
            }
            Spacer(Modifier.height(14.dp))
            if (result || plate.mark == GuidePlateMark.Check) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CheckGlyph(Mint, Modifier.size(14.dp), stroke = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (result) scene.doneLabel else plate.text,
                        style = AppType.BodyStrong,
                        color = Mint,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    plate.text,
                    style = AppType.BodyStrong,
                    color = if (plate.logo) TextMuted else TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (plate.note.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    plate.note,
                    style = HudType.Label,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (state.plateStep in scene.pageSteps) {
            // The next press is a real button of the page, under this window: its name, and an arrow that
            // leaves through the window's lower edge. White, as the outline the page puts on that button.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (plate.pointer.isNotEmpty()) {
                    Text(
                        plate.pointer,
                        modifier = Modifier
                            .border(1.5.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                        style = AppType.BodyStrong,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Canvas(Modifier.size(width = 30.dp, height = 40.dp)) {
                    val w = 2.25.dp.toPx()
                    val mid = size.width / 2f
                    val tip = Offset(mid, size.height - w)
                    val wing = size.width / 2f - w
                    val ink = Color.White.copy(alpha = 0.95f)
                    drawLine(ink, Offset(mid, w), tip, w, StrokeCap.Round)
                    drawLine(ink, tip - Offset(wing, wing), tip, w, StrokeCap.Round)
                    drawLine(ink, tip - Offset(-wing, wing), tip, w, StrokeCap.Round)
                }
            }
        }
    }
}

/** A padlock, for the screen Android keeps out of captures. */
@Composable
private fun LockGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width * 0.085f
        val bodyTop = size.height * 0.44f
        drawRoundRect(
            color = color,
            topLeft = Offset(w / 2f, bodyTop),
            size = androidx.compose.ui.geometry.Size(size.width - w, size.height - bodyTop - w / 2f),
            cornerRadius = CornerRadius(size.width * 0.16f),
            style = Stroke(w),
        )
        val shackle = size.width * 0.56f
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset((size.width - shackle) / 2f, w / 2f),
            size = androidx.compose.ui.geometry.Size(shackle, shackle),
            style = Stroke(w, cap = StrokeCap.Butt),
        )
        val legTop = w / 2f + shackle / 2f
        drawLine(color, Offset((size.width - shackle) / 2f, legTop), Offset((size.width - shackle) / 2f, bodyTop), w)
        drawLine(color, Offset((size.width + shackle) / 2f, legTop), Offset((size.width + shackle) / 2f, bodyTop), w)
        drawCircle(color, w * 0.95f, Offset(size.width / 2f, bodyTop + (size.height - bodyTop) * 0.46f))
    }
}

private fun DrawScope.drawScreen(
    scene: GuideScene,
    frames: GuideFrames,
    index: Int,
    top: Float,
    dx: Float = 0f,
    dy: Float = 0f,
    alpha: Float = 1f,
) {
    if (alpha <= 0f) return
    val scale = size.width / GuideSourceWidth
    val screen = scene.screens.getOrNull(index) ?: return
    val image = frames.screens.getOrNull(index) ?: return
    val width = size.width.roundToInt()
    clipRect {
        translate(left = dx, top = dy - top * scale) {
            drawImage(
                image = image,
                dstSize = IntSize(width, (screen.height * scale).roundToInt()),
                alpha = alpha,
                filterQuality = FilterQuality.Medium,
            )
        }
        val bar = frames.bars[index]
        if (bar != null && top > 0f && screen.pinnedBarFull > screen.pinnedBarFrom) {
            val collapsed = ((top - screen.pinnedBarFrom) / (screen.pinnedBarFull - screen.pinnedBarFrom)).coerceIn(0f, 1f)
            val barSize = IntSize(width, (screen.pinnedBarHeight * scale).roundToInt())
            translate(left = dx, top = dy) {
                if (collapsed < 1f) {
                    val strip = (screen.pinnedBarHeight * image.width / GuideSourceWidth).roundToInt()
                    drawImage(
                        image = image,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(image.width, strip),
                        dstOffset = IntOffset.Zero,
                        dstSize = barSize,
                        alpha = alpha,
                        filterQuality = FilterQuality.Medium,
                    )
                }
                if (collapsed > 0f) {
                    drawImage(image = bar, dstSize = barSize, alpha = alpha * collapsed, filterQuality = FilterQuality.Medium)
                }
            }
        }
    }
}

/** Share of the width the finger drags a page before it lets go of it. */
private const val BackGrab = 0.38f

/**
 * A page under Android's back gesture at progress [p]: it shrinks a little into a round-cornered
 * card while the finger holds it, then is carried off to the right.
 */
private fun DrawScope.drawLeaving(scene: GuideScene, frames: GuideFrames, index: Int, top: Float, p: Float, alpha: Float) {
    val grab = (p / BackGrab).coerceAtMost(1f)
    val shrink = 1f - 0.07f * grab
    val card = Path().apply {
        addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(22.dp.toPx() * grab)))
    }
    withTransform({
        translate(left = size.width * p)
        scale(shrink, shrink, Offset(size.width / 2f, size.height / 2f))
    }) {
        clipPath(card) { drawScreen(scene, frames, index, top, alpha = alpha) }
    }
}

private fun DrawScope.drawGuide(scene: GuideScene, frames: GuideFrames, state: GuideState, accent: Color) {
    val scale = size.width / GuideSourceWidth
    val top = state.top.value
    val exit = state.exit.value

    if (state.fromScreen >= 0) {
        val p = state.transition.value
        when (state.enter) {
            GuideEnter.Push -> {
                drawScreen(scene, frames, state.fromScreen, state.fromTop, dx = -size.width * 0.24f * p, alpha = state.fromAlpha)
                drawRect(Color.Black.copy(alpha = 0.42f * p))
                drawScreen(scene, frames, state.screen, top, dx = size.width * (1f - p))
            }

            GuideEnter.Fade -> {
                drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha)
                drawScreen(scene, frames, state.screen, top, alpha = p)
            }

            GuideEnter.Replace -> {
                // Out by the half-way point, then in: never both.
                val out = (1f - p * 2f).coerceIn(0f, 1f)
                val part = state.part
                if (part == null) {
                    if (out > 0f) {
                        drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha * out)
                    } else {
                        drawScreen(scene, frames, state.screen, top, alpha = (p * 2f - 1f).coerceIn(0f, 1f))
                    }
                } else {
                    // Outside the part both captures show the same thing: a cross-fade there moves nothing.
                    drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha)
                    drawScreen(scene, frames, state.screen, top, alpha = p)
                    val shape = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = part.left * scale,
                                top = (part.top - top) * scale,
                                right = part.right * scale,
                                bottom = (part.bottom - top) * scale,
                                cornerRadius = CornerRadius(part.corner * scale),
                            ),
                        )
                    }
                    clipPath(shape) {
                        drawRect(PanelDip)
                        if (out > 0f) {
                            drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha * out)
                        } else {
                            drawScreen(scene, frames, state.screen, top, alpha = (p * 2f - 1f).coerceIn(0f, 1f))
                        }
                    }
                }
            }

            GuideEnter.Reveal -> {
                drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha)
                val origin = state.revealFrom * scale
                val reach = max(
                    max(origin.getDistance(), (origin - Offset(size.width, 0f)).getDistance()),
                    max((origin - Offset(0f, size.height)).getDistance(), (origin - Offset(size.width, size.height)).getDistance()),
                )
                val opening = Path().apply { addOval(Rect(origin, reach * p)) }
                clipPath(opening) { drawScreen(scene, frames, state.screen, top, alpha = (p * 5f).coerceAtMost(1f)) }
            }

            GuideEnter.Drop -> {
                drawScreen(
                    scene, frames, state.fromScreen, state.fromTop,
                    alpha = state.fromAlpha * (1f - p * 2.4f).coerceIn(0f, 1f),
                )
                clipRect(bottom = size.height * p) {
                    drawScreen(scene, frames, state.screen, top, dy = -size.height * (1f - p))
                }
            }

            GuideEnter.Pop -> {
                // The page before waits underneath, dimmed, and fills the window: the shrinking page
                // uncovers its edges first.
                drawScreen(scene, frames, state.screen, top)
                drawRect(Color.Black.copy(alpha = 0.46f * (1f - p)))
                drawLeaving(scene, frames, state.fromScreen, state.fromTop, p, state.fromAlpha)
            }

            GuideEnter.Expand -> {
                drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha)
                val part = state.part
                if (part == null) {
                    drawScreen(scene, frames, state.screen, top, alpha = p)
                } else {
                    // Mirror of Retract: the new pill slides out leftward from its right edge handle
                    // while its rounded left cap opens cleanly to part.left.
                    val left = part.right - (part.right - part.left) * p
                    val fade = (p / 0.25f).coerceIn(0f, 1f)
                    val shape = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = left * scale,
                                top = (part.top - top) * scale,
                                right = (GuideSourceWidth + part.corner) * scale,
                                bottom = (part.bottom - top) * scale,
                                cornerRadius = CornerRadius(part.corner * scale),
                            ),
                        )
                    }
                    clipPath(shape) {
                        drawScreen(scene, frames, state.screen, top, alpha = fade)
                    }
                }
            }

            GuideEnter.Retract -> {
                drawScreen(scene, frames, state.screen, top)
                val part = state.part
                if (part == null) {
                    drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha * (1f - p))
                } else {
                    // The old screen survives only inside the part that is drawing back: its left end
                    // closes on its right end, which runs past the clip so only the left end is round.
                    // The end reaches home at 80%; what is left of the old screen there fades out.
                    val left = part.left + (part.right - part.left) * (p / 0.8f).coerceAtMost(1f)
                    val fade = ((1f - p) / 0.3f).coerceIn(0f, 1f)
                    val shape = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = left * scale,
                                top = (part.top - state.fromTop) * scale,
                                right = (part.right + part.corner) * scale,
                                bottom = (part.bottom - state.fromTop) * scale,
                                cornerRadius = CornerRadius(part.corner * scale),
                            ),
                        )
                    }
                    clipPath(shape) {
                        drawScreen(scene, frames, state.fromScreen, state.fromTop, alpha = state.fromAlpha * fade)
                    }
                }
            }
        }
    } else if (exit == 0f) {
        drawScreen(scene, frames, state.screen, top, alpha = state.screenAlpha.value)
    } else if (exit < 1f) {
        drawLeaving(scene, frames, state.screen, top, exit, state.screenAlpha.value)
    }

    val focus = state.focus
    val focusAlpha = state.focusAlpha.value * (1f - exit)
    if (focus != null && focusAlpha > 0f) {
        val topLeft = Offset(focus.left * scale, (focus.top - state.focusTop) * scale)
        val extent = androidx.compose.ui.geometry.Size((focus.right - focus.left) * scale, (focus.bottom - focus.top) * scale)
        val corner = CornerRadius(focus.corner * scale)
        // The control itself is left as Android drew it: an outline finds it, a wash answers the press
        // (it darkens a light button and tints a dark row).
        // The dark edge keeps the outline readable on Android's own tinted rows and buttons.
        drawRoundRect(Color.Black.copy(alpha = 0.12f * state.press.value * focusAlpha), topLeft, extent, corner)
        drawRoundRect(accent.copy(alpha = 0.14f * state.press.value * focusAlpha), topLeft, extent, corner)
        drawRoundRect(Color.Black.copy(alpha = 0.55f * focusAlpha), topLeft, extent, corner, style = Stroke(4.5.dp.toPx()))
        drawRoundRect(accent.copy(alpha = 0.95f * focusAlpha), topLeft, extent, corner, style = Stroke(2.dp.toPx()))
    }

    val touchAlpha = state.touchAlpha.value
    if (touchAlpha > 0f) {
        val press = state.press.value
        val center = state.touch.value * scale
        // Mostly a ring: whatever sits under the fingertip stays readable through it.
        val radius = 14.dp.toPx() * (1f - 0.16f * press)
        drawCircle(Color.Black.copy(alpha = 0.30f * touchAlpha), radius, center, style = Stroke(4.dp.toPx()))
        // A press darkens a light control and lightens a dark one, so it shows on either.
        drawCircle(Color.Black.copy(alpha = 0.26f * press * touchAlpha), radius, center)
        drawCircle(Color.White.copy(alpha = (0.06f + 0.18f * press) * touchAlpha), radius, center)
        drawCircle(Color.White.copy(alpha = 0.94f * touchAlpha), radius, center, style = Stroke(1.75.dp.toPx()))
        if (state.backing) {
            // Android's back arrow, so the edge swipe reads as "back" and not as a stray touch.
            val arm = 4.5.dp.toPx()
            val tip = center - Offset(arm * 0.5f, 0f)
            val arrow = Color.White.copy(alpha = 0.94f * touchAlpha)
            drawLine(arrow, tip, tip + Offset(arm, -arm), 2.dp.toPx(), StrokeCap.Round)
            drawLine(arrow, tip, tip + Offset(arm, arm), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** The instruction for the beat on screen: a step number, one line of what to do, and where you are. */
@Composable
private fun GuideCaption(scene: GuideScene, step: Int, granted: Boolean, accent: Color, reduced: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (granted) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Mint.copy(alpha = 0.16f))
                    .border(1.dp, Mint.copy(alpha = 0.40f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CheckGlyph(Mint, Modifier.size(12.dp), stroke = 1.8.dp)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                scene.doneLabel,
                style = AppType.BodyStrong,
                color = Mint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            return@Row
        }
        // One past the last step: every step is done and the plate shows the result.
        val current = step.coerceIn(0, scene.steps.size)
        val line: @Composable (Int) -> Unit = { index ->
            val done = index >= scene.steps.size
            val tint = if (done) Mint else accent
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.16f))
                        .border(1.dp, tint.copy(alpha = 0.40f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        CheckGlyph(Mint, Modifier.size(12.dp), stroke = 1.8.dp)
                    } else {
                        Text("${index + 1}", style = HudType.ValueStrong, color = accent)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (done) "Done" else scene.steps[index],
                    style = AppType.BodyStrong,
                    color = if (done) Mint else TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (reduced) {
            // No motion: the line changes in the frame the screen does, with nothing of the old one left.
            Box(Modifier.weight(1f)) { line(current) }
        } else {
            AnimatedContent(
                targetState = current,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    // The old line is gone before the new one arrives: two instructions never overlap.
                    (slideInVertically(tween(200, delayMillis = 70, easing = EmphasizedDecelerate)) { it / 3 } +
                        fadeIn(tween(150, delayMillis = 70))) togetherWith fadeOut(tween(70))
                },
                label = "guideCaption",
            ) { index -> line(index) }
        }
        if (scene.steps.size > 1) {
            Spacer(Modifier.width(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(scene.steps.size) { i ->
                    Box(
                        Modifier
                            .size(width = if (i == current) 14.dp else 5.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(if (i == current) accent else Color.White.copy(alpha = if (i < current) 0.34f else 0.14f)),
                    )
                }
            }
        }
    }
}
