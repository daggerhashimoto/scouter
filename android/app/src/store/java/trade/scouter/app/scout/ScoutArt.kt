package trade.scouter.app.scout

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.VioletText

internal enum class ScoutTool(val title: String, val tint: Color) {
    Screenshot("Screenshot to Scout", IrisMint),
    Quick("Quick Scout", Color(0xFF8CC5FF)),
    Select("Select to Scout", VioletText),
}

/** Three small two-tone marks: a framed chart, an active tile, and a text range. */
@Composable
internal fun ScoutIcon(tool: ScoutTool, modifier: Modifier = Modifier) {
    Canvas(modifier.size(36.dp)) {
        val ink = tool.tint
        val pen = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.minDimension / 36f, pivot = Offset.Zero) {
            when (tool) {
                ScoutTool.Screenshot -> {
                    for (x in listOf(5f, 31f)) for (y in listOf(5f, 31f)) {
                        val dx = if (x == 5f) 7f else -7f
                        val dy = if (y == 5f) 7f else -7f
                        drawPath(Path().apply { moveTo(x + dx, y); lineTo(x, y); lineTo(x, y + dy) }, ink, style = pen)
                    }
                    drawRect(ink.copy(0.12f), Offset(4f, 14f), Size(28f, 9f))
                    drawPath(Path().apply {
                        moveTo(7f, 23f); lineTo(14f, 16f); lineTo(19f, 20f); lineTo(27f, 12f)
                    }, ink, style = pen)
                    drawCircle(ink, 2.4f, Offset(27f, 12f))
                }
                ScoutTool.Quick -> {
                    drawRoundRect(ink.copy(0.28f), Offset(4f, 7f), Size(28f, 22f), CornerRadius(7f), style = pen)
                    drawRoundRect(ink.copy(0.10f), Offset(4f, 7f), Size(28f, 22f), CornerRadius(7f))
                    drawPath(Path().apply {
                        moveTo(21f, 3f); lineTo(10f, 20f); lineTo(17f, 20f)
                        lineTo(15f, 33f); lineTo(26f, 15f); lineTo(19f, 15f); close()
                    }, ink)
                }
                ScoutTool.Select -> {
                    drawRect(ink.copy(0.16f), Offset(7f, 9f), Size(22f, 18f))
                    for (x in listOf(7f, 29f)) {
                        drawLine(ink, Offset(x, 8f), Offset(x, 28f), 1.8f)
                        drawCircle(ink, 3f, Offset(x, if (x == 7f) 7f else 29f))
                    }
                    drawPath(Path().apply {
                        moveTo(13f, 14f); lineTo(23f, 14f); moveTo(18f, 14f); lineTo(18f, 22f)
                    }, ink, style = pen)
                }
            }
        }
    }
}

/** Registration corners and one short read pass. No perpetual motion while reviewing. */
@Composable
internal fun Viewfinder(modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val sweep = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) { if (!reduced) sweep.animateTo(1f, tween(950, easing = Emphasized)) }
    Canvas(modifier) {
        val arm = 13.dp.toPx()
        val stroke = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (x in listOf(0f, size.width)) for (y in listOf(0f, size.height)) {
            val dx = if (x == 0f) arm else -arm
            val dy = if (y == 0f) arm else -arm
            drawPath(Path().apply { moveTo(x + dx, y); lineTo(x, y); lineTo(x, y + dy) }, IrisMint, style = stroke)
        }
        val y = sweep.value * size.height
        if (sweep.value < 1f) {
            val fade = (1f - sweep.value).coerceAtMost(0.25f) * 4f
            val tail = 54.dp.toPx()
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, IrisMint.copy(0.23f * fade)), y - tail, y),
                Offset(0f, y - tail), Size(size.width, tail),
            )
            drawLine(IrisMint.copy(fade), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
    }
}

/** A clipped note with a price trace. The lightning tile is reserved for Quick Settings. */
@Composable
internal fun ClipboardIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(36.dp)) {
        val ink = ScoutTool.Quick.tint
        val pen = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.minDimension / 36f, pivot = Offset.Zero) {
            drawRoundRect(ink.copy(.1f), Offset(6f, 6f), Size(24f, 26f), CornerRadius(5f))
            drawPath(Path().apply {
                moveTo(12f, 6f); lineTo(10f, 6f); quadraticTo(6f, 6f, 6f, 10f)
                lineTo(6f, 27f); quadraticTo(6f, 32f, 11f, 32f)
                lineTo(25f, 32f); quadraticTo(30f, 32f, 30f, 27f)
                lineTo(30f, 10f); quadraticTo(30f, 6f, 26f, 6f); lineTo(24f, 6f)
            }, ink.copy(.8f), style = pen)
            drawRoundRect(ink, Offset(12f, 3f), Size(12f, 6f), CornerRadius(2.5f), style = pen)
            drawPath(Path().apply {
                moveTo(10f, 23f); lineTo(15f, 18f); lineTo(19f, 21f); lineTo(25f, 15f)
            }, ink, style = pen)
            drawCircle(ink, 1.9f, Offset(25f, 15f))
        }
    }
}
