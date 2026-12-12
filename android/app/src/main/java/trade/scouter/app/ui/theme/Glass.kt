package trade.scouter.app.ui.theme

import android.graphics.BlurMaskFilter
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/** What a glass surface is saying. The accent tints the hairline, the inner wash and the edge glow. */
enum class GlassTone(val accent: Color?) {
    Neutral(null),
    Verified(IrisMint),
    Caution(Amber),
    Danger(Crimson),
    XStock(Violet),
}

/**
 * Fake "Obsidian Glass": the Seeker has no cross-window blur, so this is a near-opaque surface
 * that still reads as glass over a dark or a light backdrop.
 * - Fill: [GlassTop] → [GlassBottom], lighter at the top.
 * - A faint sheen across the top edge, and a soft wash of the tone's accent from the top-right.
 * - A 1 dp gradient hairline: white 14 % → 5 %, or the accent for a toned surface.
 * - [outer]: a soft drop shadow (separates it from a light backdrop) and an accent glow around
 *   the edge. Both draw outside the bounds, so turn [outer] off where the window must stay tight
 *   (the pill); [glow] then only scales the inner wash.
 */
fun Modifier.glass(
    shape: Shape,
    tone: GlassTone = GlassTone.Neutral,
    outer: Boolean = true,
    glow: Float = 1f,
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    val accent = tone.accent
    val stroke = 1.dp.toPx()

    val fill = Brush.verticalGradient(listOf(GlassTop, GlassBottom))
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.055f),
        (28.dp.toPx() / size.height).coerceIn(0.05f, 1f) to Color.Transparent,
    )
    val washRadius = size.maxDimension.coerceAtLeast(1f) * 0.9f
    val wash = Brush.radialGradient(
        listOf((accent ?: Color.White).copy(alpha = if (accent != null) 0.11f * glow else 0.025f), Color.Transparent),
        center = Offset(size.width * 0.92f, 0f),
        radius = washRadius,
    )
    val border = if (accent != null) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.50f), accent.copy(alpha = 0.14f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.15f), Color.White.copy(alpha = 0.05f)))
    }

    val shadowPaint = Paint().asFrameworkPaint().apply {
        isAntiAlias = true
        color = Color.Black.copy(alpha = 0.55f).toArgb()
        maskFilter = BlurMaskFilter(26.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    val glowPaint = accent?.let {
        Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            color = it.copy(alpha = 0.20f * glow).toArgb()
            maskFilter = BlurMaskFilter(18.dp.toPx(), BlurMaskFilter.Blur.OUTER)
        }
    }
    val framework = path.asAndroidPath()

    onDrawWithContent {
        if (outer) {
            drawIntoCanvas { canvas ->
                translate(top = 10.dp.toPx()) { canvas.nativeCanvas.drawPath(framework, shadowPaint) }
                glowPaint?.let { canvas.nativeCanvas.drawPath(framework, it) }
            }
        }
        drawPath(path, fill)
        clipPath(path) {
            drawRect(wash)
            drawRect(sheen)
        }
        drawContent()
        // Inset by half the stroke so the full 1 dp line sits inside the shape and stays crisp.
        clipPath(path) { drawPath(path, border, style = Stroke(width = stroke * 2)) }
    }
}
