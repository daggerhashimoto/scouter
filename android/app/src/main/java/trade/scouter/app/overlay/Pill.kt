package trade.scouter.app.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.Obsidian
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.glass

/** Left corners rounded, right edge flush with the screen. */
val EdgeShape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)

/** Height of the edge handle; the HUD centres on it. */
val EdgeHeight = 56.dp

/**
 * The edge handle: a slim glass tab flush with the right screen edge, with a short mint grip.
 * - [label] (tokens just seen): it extends leftwards to show "$JUP +2". A new leading token or
 *   count rolls the label vertically instead of cutting.
 * - [count] (tokens on screen, tucked): a small count under the grip.
 * - [flash] changes on every new sighting: the handle glows once, inside its own bounds, so the
 *   overlay window (and its touch rect) stays exactly the size of the handle.
 * - [danger] (a copycat on screen): crimson tint, hairline and grip, a warning glyph before the
 *   label. [alarm] changes when a copycat first appears: one red pulse (none under reduced motion).
 */
@Composable
fun EdgeHandle(
    label: String?,
    count: Int,
    flash: Int,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    alarm: Int = 0,
) {
    val reducedMotion = rememberReducedMotion()
    val glow = remember { Animatable(0f) }
    val red = remember { Animatable(0f) }
    LaunchedEffect(flash) {
        if (flash == 0) return@LaunchedEffect
        glow.snapTo(0f)
        glow.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        glow.animateTo(0f, tween(1_100, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(alarm) {
        if (alarm == 0 || reducedMotion) return@LaunchedEffect
        red.snapTo(0f)
        red.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        red.animateTo(0f, tween(1_300, easing = FastOutSlowInEasing))
    }
    val accent = if (danger) Crimson else Mint
    // The last label stays while the handle tucks, so the text doesn't vanish before the shrink.
    val lastLabel = remember { arrayOf(PillText("", false)) }
    if (label != null) lastLabel[0] = PillText(label, danger)
    val shown = lastLabel[0]
    Row(
        modifier
            .height(EdgeHeight)
            .glass(EdgeShape, tone = if (danger) GlassTone.Danger else GlassTone.Neutral, outer = false)
            .drawBehind {
                val g = glow.value
                val r = red.value
                if (g > 0f || r > 0f) {
                    val color = if (r > 0f) Crimson.copy(alpha = 0.55f * r) else accent.copy(alpha = 0.38f * g)
                    drawRect(
                        Brush.radialGradient(
                            listOf(color, Color.Transparent),
                            center = Offset(size.width, size.height / 2),
                            radius = size.width.coerceAtLeast(size.height),
                        ),
                    )
                }
            }
            .semantics {
                contentDescription = when {
                    label == null -> "Scouter"
                    danger -> "Scouter warning: copycat ${label.substringBefore(' ')} on screen"
                    else -> "Scouter: $label"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = label != null,
            enter = expandHorizontally(tween(240), expandFrom = Alignment.End) + fadeIn(tween(200, 60)),
            exit = shrinkHorizontally(tween(220), shrinkTowards = Alignment.End) + fadeOut(tween(120)),
        ) {
            AnimatedContent(
                targetState = shown,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (slideInVertically(tween(ROLL_MS, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(ROLL_MS))) togetherWith
                            (slideOutVertically(tween(ROLL_MS, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(ROLL_MS / 2)))
                    }.using(SizeTransform(clip = true) { _, _ -> tween(ROLL_MS, easing = FastOutSlowInEasing) })
                },
                contentAlignment = Alignment.CenterEnd,
                label = "pillLabel",
            ) { text ->
                Row(Modifier.padding(start = 12.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (text.danger) WarningGlyph(Modifier.padding(end = 6.dp).size(13.dp))
                    Text(
                        text.text,
                        Modifier.widthIn(max = 132.dp),
                        style = HudType.ValueStrong.copy(fontSize = HudType.Body.fontSize),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Column(
            Modifier.width(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val grip = if (count > 0 && label == null) 14.dp else 22.dp
            Box(Modifier.size(width = 3.dp, height = grip).background(accent.copy(alpha = 0.9f), RoundedCornerShape(2.dp)))
            if (count > 0 && label == null) {
                Text(
                    count.coerceAtMost(9).toString(),
                    Modifier.padding(top = 5.dp),
                    style = HudType.Badge,
                    color = accent,
                )
            }
        }
    }
}

private data class PillText(val text: String, val danger: Boolean)

private const val ROLL_MS = 200

/** A crimson warning triangle with a dark "!", drawn so it never renders as a colour emoji. */
@Composable
private fun WarningGlyph(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val triangle = Path().apply {
            moveTo(w / 2f, h * 0.04f)
            lineTo(w, h * 0.94f)
            lineTo(0f, h * 0.94f)
            close()
        }
        drawPath(triangle, Crimson)
        drawPath(triangle, Crimson, style = Stroke(width = w * 0.12f, join = StrokeJoin.Round))
        val stroke = w * 0.13f
        drawLine(Obsidian, Offset(w / 2f, h * 0.36f), Offset(w / 2f, h * 0.62f), stroke, StrokeCap.Round)
        drawCircle(Obsidian, stroke * 0.55f, Offset(w / 2f, h * 0.78f))
    }
}

/** The overlay's content: the handle in the app theme. */
@Composable
internal fun Pill(label: String?, count: Int, flash: Int, danger: Boolean = false, alarm: Int = 0) {
    ScouterTheme { EdgeHandle(label, count, flash, danger = danger, alarm = alarm) }
}

@Preview
@Composable
private fun PillPreview() = Pill("\$JUP +3", 4, 0)

@Preview
@Composable
private fun PillTuckedPreview() = Pill(null, 0, 0)

@Preview
@Composable
private fun PillCopycatPreview() = Pill("\$TSLAx +1", 2, 0, danger = true)
