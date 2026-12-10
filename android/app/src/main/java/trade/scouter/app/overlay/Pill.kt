package trade.scouter.app.overlay

import androidx.compose.animation.AnimatedVisibility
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
 * - [label] (tokens just seen): it extends leftwards to show "$JUP +2".
 * - [count] (tokens on screen, tucked): a small count under the grip.
 * - [flash] changes on every new sighting: the handle glows once, inside its own bounds, so the
 *   overlay window (and its touch rect) stays exactly the size of the handle.
 */
@Composable
fun EdgeHandle(label: String?, count: Int, flash: Int, modifier: Modifier = Modifier) {
    val glow = remember { Animatable(0f) }
    LaunchedEffect(flash) {
        if (flash == 0) return@LaunchedEffect
        glow.snapTo(0f)
        glow.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        glow.animateTo(0f, tween(1_100, easing = FastOutSlowInEasing))
    }
    Row(
        modifier
            .height(EdgeHeight)
            .glass(EdgeShape, outer = false)
            .drawBehind {
                val g = glow.value
                if (g > 0f) {
                    drawRect(
                        Brush.radialGradient(
                            listOf(Mint.copy(alpha = 0.38f * g), Color.Transparent),
                            center = Offset(size.width, size.height / 2),
                            radius = size.width.coerceAtLeast(size.height),
                        ),
                    )
                }
            }
            .semantics { contentDescription = label?.let { "Scouter: $it" } ?: "Scouter" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = label != null,
            enter = expandHorizontally(tween(240), expandFrom = Alignment.End) + fadeIn(tween(200, 60)),
            exit = shrinkHorizontally(tween(220), shrinkTowards = Alignment.End) + fadeOut(tween(120)),
        ) {
            Text(
                label.orEmpty(),
                Modifier.padding(start = 14.dp, end = 2.dp).widthIn(max = 132.dp),
                style = HudType.ValueStrong.copy(fontSize = HudType.Body.fontSize),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            Modifier.width(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val grip = if (count > 0 && label == null) 14.dp else 22.dp
            Box(Modifier.size(width = 3.dp, height = grip).background(Mint.copy(alpha = 0.9f), RoundedCornerShape(2.dp)))
            if (count > 0 && label == null) {
                Text(
                    count.coerceAtMost(9).toString(),
                    Modifier.padding(top = 5.dp),
                    style = HudType.Badge,
                    color = Mint,
                )
            }
        }
    }
}

/** The overlay's content: the handle in the app theme. */
@Composable
internal fun Pill(label: String?, count: Int, flash: Int) {
    ScouterTheme { EdgeHandle(label, count, flash) }
}

@Preview
@Composable
private fun PillPreview() = Pill("\$JUP +3", 4, 0)

@Preview
@Composable
private fun PillTuckedPreview() = Pill(null, 0, 0)
