package trade.scouter.app.sheet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.annotation.FontRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withSave
import trade.scouter.app.R
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.HudPriceParts
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

// The share image's drawing kit, on android.graphics.Canvas: the Obsidian Glass HUD language
// (obsidian, one light source, glass with a lit hairline, glowing line) at 1080 px.

internal fun Color.argb(alpha: Float = 1f): Int = copy(alpha = alpha.coerceIn(0f, 1f) * this.alpha).toArgb()

internal class ReceiptFonts(context: Context) {
    val regular = font(context, R.font.inter_regular, Typeface.DEFAULT)
    val medium = font(context, R.font.inter_medium, Typeface.DEFAULT)
    val semibold = font(context, R.font.inter_semibold, Typeface.DEFAULT_BOLD)
    val bold = font(context, R.font.inter_bold, Typeface.DEFAULT_BOLD)

    private fun font(context: Context, @FontRes id: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback
}

internal fun textPaint(face: Typeface, size: Float, color: Int, tabular: Boolean = false, tracking: Float = 0f) =
    Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = face
        textSize = size
        this.color = color
        letterSpacing = tracking
        if (tabular) fontFeatureSettings = "tnum"
    }

/** Width of [text] in [paint] at [size], leaving the paint's own size untouched. */
internal fun Paint.widthAt(text: String, size: Float): Float {
    val keep = textSize
    textSize = size
    val w = measureText(text)
    textSize = keep
    return w
}

/** Shrinks [paint] so [text] fits [max] px (never below [min]); returns the text, ellipsized if it still overflows. */
internal fun Paint.fit(text: String, max: Float, min: Float): String {
    textSize = fitTextSize(textSize, measureText(text), max, min)
    return ellipsize(text, max) { measureText(it) }
}

/** Cap height of [paint]'s face at its size (Inter: 0.727 em). */
internal val Paint.capHeight: Float get() = textSize * 0.727f

// --- Light, surface and texture ---

/** One soft light source: an elliptical glow of [color], gaussian-like falloff. */
internal fun Canvas.aurora(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, peak: Float) {
    val stops = floatArrayOf(0f, 0.18f, 0.38f, 0.58f, 0.78f, 1f)
    val falloff = floatArrayOf(1f, 0.82f, 0.50f, 0.22f, 0.06f, 0f)
    val colors = IntArray(stops.size) { color.argb(peak * falloff[it]) }
    val shader = RadialGradient(cx, cy, rx, colors, stops, Shader.TileMode.CLAMP)
    shader.setLocalMatrix(Matrix().apply { setScale(1f, ry / rx, cx, cy) })
    drawPaint(Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply { this.shader = shader; isDither = true })
}

/** Fine luminance grain over everything: hides 8-bit banding in the dark gradients. */
internal fun Canvas.grain(strength: Int = 7, seed: Int = 7) {
    val size = 160
    val pixels = IntArray(size * size)
    val random = Random(seed)
    for (i in pixels.indices) {
        val a = random.nextInt(strength + 1)
        pixels[i] = if (random.nextBoolean()) (a shl 24) or 0xFFFFFF else (a shl 24)
    }
    val tile = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    drawPaint(Paint().apply { shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) })
    tile.recycle()
}

/** Faint diagonal "SIMULATED" over [bounds]: a crop of a paper fill still says what it is. */
internal fun Canvas.simulatedTexture(bounds: RectF, fonts: ReceiptFonts, color: Int) {
    val paint = textPaint(fonts.bold, 26f, color, tracking = 0.42f)
    val word = "$SIMULATED_TAG     "
    val run = word.repeat(12)
    withSave {
        clipRect(bounds)
        rotate(-24f, bounds.centerX(), bounds.centerY())
        val span = max(bounds.width(), bounds.height()) * 1.6f
        var y = bounds.centerY() - span / 2
        var row = 0
        while (y < bounds.centerY() + span / 2) {
            val shift = if (row % 2 == 0) 0f else paint.measureText(word) / 2
            drawText(run, bounds.centerX() - span / 2 - shift, y, paint)
            y += 128f
            row++
        }
    }
}

/**
 * The glass card: a soft drop shadow, a near-opaque obsidian-glass fill, a glow of [accent] from
 * the top edge inside, and a hairline lit at the top-left fading to nothing at the bottom.
 */
internal fun Canvas.glassCard(rect: RectF, radius: Float, accent: Color, glow: Float = 0.16f) {
    // Shadow: lifts the card off the background.
    drawRoundRect(RectF(rect.left + 8f, rect.top + 36f, rect.right - 8f, rect.bottom + 28f), radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(150, 0, 0, 0)
        maskFilter = BlurMaskFilter(56f, BlurMaskFilter.Blur.NORMAL)
    })
    // Faint accent halo around the edge.
    drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent.argb(0.10f)
        maskFilter = BlurMaskFilter(40f, BlurMaskFilter.Blur.OUTER)
    })
    val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        shader = LinearGradient(0f, rect.top, 0f, rect.bottom, intArrayOf(0xF2161B23.toInt(), 0xF50F1318.toInt(), 0xF80B0E12.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    }
    drawRoundRect(rect, radius, radius, fill)
    // Inner glow from the top.
    withSave {
        clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
        aurora(rect.left + rect.width() * 0.30f, rect.top - rect.height() * 0.06f, rect.width() * 0.85f, rect.height() * 0.42f, accent, glow)
    }
    // Hairline: accent-lit top left, white along the top, gone by the bottom right.
    val inset = RectF(rect.left + 1f, rect.top + 1f, rect.right - 1f, rect.bottom - 1f)
    drawRoundRect(inset, radius - 1f, radius - 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        shader = LinearGradient(
            rect.left, rect.top, rect.right * 0.9f, rect.bottom,
            intArrayOf(accent.argb(0.70f), android.graphics.Color.argb(60, 255, 255, 255), android.graphics.Color.argb(22, 255, 255, 255), android.graphics.Color.argb(10, 255, 255, 255)),
            floatArrayOf(0f, 0.28f, 0.62f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    // Specular top edge.
    drawLine(rect.left + radius, rect.top + 1.5f, rect.right - radius, rect.top + 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f
        shader = LinearGradient(rect.left + radius, 0f, rect.right - radius, 0f, intArrayOf(0, android.graphics.Color.argb(90, 255, 255, 255), 0), null, Shader.TileMode.CLAMP)
    })
}

// --- Brand, chips and logo ---

/** The Scouter mark (a scope: ring, centre dot, four ticks) and the wordmark. Returns its right edge. */
internal fun Canvas.wordmark(x: Float, baseline: Float, size: Float, accent: Color, fonts: ReceiptFonts, text: Int): Float {
    val paint = textPaint(fonts.semibold, size, text, tracking = -0.02f)
    val r = size * 0.36f
    val cx = x + r
    val cy = baseline - paint.capHeight / 2
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = size * 0.075f; color = accent.argb(); strokeCap = Paint.Cap.ROUND }
    drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(0.5f); maskFilter = BlurMaskFilter(r * 0.9f, BlurMaskFilter.Blur.OUTER) })
    drawCircle(cx, cy, r, stroke)
    drawCircle(cx, cy, size * 0.08f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb() })
    val t = r * 0.42f
    drawLine(cx, cy - r - t * 0.3f, cx, cy - r + t, stroke)
    drawLine(cx, cy + r - t, cx, cy + r + t * 0.3f, stroke)
    drawLine(cx - r - t * 0.3f, cy, cx - r + t, cy, stroke)
    drawLine(cx + r - t, cy, cx + r + t * 0.3f, cy, stroke)
    val tx = cx + r + size * 0.42f
    drawText("Scouter", tx, baseline, paint)
    return tx + paint.measureText("Scouter")
}

internal enum class Glyph { NONE, CHECK, WARN, DOT, RISE, FALL }

/**
 * A status chip: tinted fill, coloured hairline, bold tracked label, optional glyph. [glow] lights
 * it from behind (alarms). Drawn with its left edge at [x] (or right edge with [alignRight]);
 * [cy] is its vertical centre. Returns its bounds.
 */
internal fun Canvas.chip(
    label: String,
    x: Float,
    cy: Float,
    height: Float,
    color: Color,
    fonts: ReceiptFonts,
    textColor: Color = color,
    glyph: Glyph = Glyph.NONE,
    glow: Boolean = false,
    alignRight: Boolean = false,
    fillAlpha: Float = 0.15f,
    measureOnly: Boolean = false,
    border: Float? = null,
    borderWidth: Float = 2f,
    /** Label size and side padding, as fractions of [height]. */
    textRatio: Float = 0.42f,
    padRatio: Float = 0.40f,
): RectF {
    val paint = textPaint(fonts.bold, height * textRatio, textColor.argb(), tracking = 0.10f)
    val padH = height * padRatio
    val glyphW = if (glyph == Glyph.NONE) 0f else height * 0.40f + height * 0.18f
    val w = padH * 2 + glyphW + paint.measureText(label) - paint.letterSpacing * paint.textSize
    val left = if (alignRight) x - w else x
    val rect = RectF(left, cy - height / 2, left + w, cy + height / 2)
    if (measureOnly) return rect
    val r = height * 0.26f
    if (glow) {
        drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.argb(0.55f); maskFilter = BlurMaskFilter(height * 0.55f, BlurMaskFilter.Blur.OUTER) })
    }
    drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.argb(fillAlpha) })
    val i = borderWidth / 2
    drawRoundRect(RectF(rect.left + i, rect.top + i, rect.right - i, rect.bottom - i), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderWidth
        this.color = color.argb(border ?: if (glow) 0.75f else 0.42f)
    })
    var tx = rect.left + padH
    if (glyph != Glyph.NONE) {
        val g = height * 0.40f
        val gy = cy
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = height * 0.065f; this.color = textColor.argb(); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        when (glyph) {
            Glyph.CHECK -> drawPath(Path().apply {
                moveTo(tx + g * 0.08f, gy + g * 0.02f); lineTo(tx + g * 0.38f, gy + g * 0.30f); lineTo(tx + g * 0.92f, gy - g * 0.30f)
            }, stroke)
            Glyph.WARN -> {
                drawPath(Path().apply {
                    moveTo(tx + g / 2, gy - g * 0.48f); lineTo(tx + g, gy + g * 0.42f); lineTo(tx, gy + g * 0.42f); close()
                }, stroke)
                drawLine(tx + g / 2, gy - g * 0.14f, tx + g / 2, gy + g * 0.10f, stroke)
                drawCircle(tx + g / 2, gy + g * 0.27f, height * 0.035f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = textColor.argb() })
            }
            Glyph.DOT -> drawCircle(tx + g / 2, gy, g * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = textColor.argb() })
            Glyph.RISE, Glyph.FALL -> {
                // ↗ or ↘: a diagonal with a two-stroke head at its far end.
                val up = glyph == Glyph.RISE
                val sx = tx + g * 0.06f
                val sy = if (up) gy + g * 0.40f else gy - g * 0.40f
                val ex = tx + g * 0.86f
                val ey = if (up) gy - g * 0.40f else gy + g * 0.40f
                val bold = Paint(stroke).apply { strokeWidth = height * 0.08f }
                drawLine(sx, sy, ex, ey, bold)
                drawPath(Path().apply {
                    moveTo(ex - g * 0.50f, ey); lineTo(ex, ey); lineTo(ex, if (up) ey + g * 0.50f else ey - g * 0.50f)
                }, bold)
            }
            Glyph.NONE -> Unit
        }
        tx += glyphW
    }
    drawText(label, tx, cy + paint.capHeight / 2, paint)
    return rect
}

internal fun BadgeKind.glyph(): Glyph = when (this) {
    BadgeKind.VERIFIED, BadgeKind.XSTOCK -> Glyph.CHECK
    BadgeKind.CAUTION, BadgeKind.COPYCAT, BadgeKind.COPYCAT_DANGER, BadgeKind.DANGER -> Glyph.WARN
    BadgeKind.UNVERIFIED -> Glyph.DOT
}

/**
 * The token logo in a circle with a lit ring and a glow, or a monogram on tinted glass when
 * there is no logo.
 */
internal fun Canvas.tokenLogo(logo: Bitmap?, symbol: String, cx: Float, cy: Float, radius: Float, accent: Color, fonts: ReceiptFonts, text: Int) {
    drawCircle(cx, cy, radius + 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(0.45f); maskFilter = BlurMaskFilter(radius * 0.45f, BlurMaskFilter.Blur.OUTER) })
    drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF151A22.toInt() })
    if (logo != null && logo.width > 0 && logo.height > 0) {
        val scale = (radius * 2) / min(logo.width, logo.height)
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate(cx - logo.width * scale / 2, cy - logo.height * scale / 2)
        }
        drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(logo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
        })
    } else {
        drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx - radius * 0.35f, cy - radius * 0.45f, radius * 1.6f, accent.argb(0.42f), accent.argb(0.04f), Shader.TileMode.CLAMP)
        })
        val letters = symbol.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
        val paint = textPaint(fonts.semibold, radius * 0.92f, text, tracking = -0.02f).apply { textAlign = Paint.Align.CENTER }
        drawText(letters, cx, cy + paint.capHeight / 2, paint)
    }
    // Ring: lit from the top left.
    drawCircle(cx, cy, radius - 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        shader = LinearGradient(cx - radius, cy - radius, cx + radius, cy + radius, intArrayOf(accent.argb(0.95f), android.graphics.Color.argb(70, 255, 255, 255), accent.argb(0.20f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    })
}

// --- Chart ---

/** Points of [values] laid across [rect], oldest at the left; a flat series runs through the middle. */
internal fun chartPoints(values: List<Double>, rect: RectF): List<PointF> {
    val hi = values.max()
    val lo = values.min()
    val range = hi - lo
    val step = rect.width() / (values.size - 1).coerceAtLeast(1)
    return values.mapIndexed { i, v ->
        val f = if (range > 0) ((v - lo) / range).toFloat() else 0.5f
        PointF(rect.left + i * step, rect.bottom - f * rect.height())
    }
}

/** A smooth line through [points] that never overshoots them (monotone cubic, Fritsch–Carlson). */
internal fun smoothPath(points: List<PointF>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size < 3) {
        points.drop(1).forEach { path.lineTo(it.x, it.y) }
        return path
    }
    val n = points.size
    val d = FloatArray(n - 1) { (points[it + 1].y - points[it].y) / (points[it + 1].x - points[it].x) }
    val m = FloatArray(n) { i ->
        when (i) {
            0 -> d[0]
            n - 1 -> d[n - 2]
            else -> if (d[i - 1] * d[i] <= 0f) 0f else (d[i - 1] + d[i]) / 2
        }
    }
    for (i in 0 until n - 1) {
        if (d[i] == 0f) {
            m[i] = 0f; m[i + 1] = 0f
        } else {
            val a = m[i] / d[i]
            val b = m[i + 1] / d[i]
            val s = a * a + b * b
            if (s > 9f) {
                val t = 3f / sqrt(s)
                m[i] = t * a * d[i]; m[i + 1] = t * b * d[i]
            }
        }
    }
    for (i in 0 until n - 1) {
        val dx = (points[i + 1].x - points[i].x) / 3
        path.cubicTo(points[i].x + dx, points[i].y + m[i] * dx, points[i + 1].x - dx, points[i + 1].y - m[i + 1] * dx, points[i + 1].x, points[i + 1].y)
    }
    return path
}

/**
 * The price line: an area fill fading down to [fillBottom], a wide soft glow under a crisp line,
 * the line brightening from left to right toward the fill. Returns the last point.
 */
internal fun Canvas.glowingLine(values: List<Double>, rect: RectF, fillBottom: Float, accent: Color, lineWidth: Float = 5f, fadeIn: Float = 0.25f): PointF {
    val points = chartPoints(values, rect)
    val line = smoothPath(points)
    val area = Path(line).apply {
        lineTo(points.last().x, fillBottom)
        lineTo(points.first().x, fillBottom)
        close()
    }
    drawPath(area, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        shader = LinearGradient(0f, rect.top, 0f, fillBottom, intArrayOf(accent.argb(0.36f), accent.argb(0.13f), accent.argb(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    })
    val fade = LinearGradient(rect.left, 0f, rect.right, 0f, intArrayOf(accent.argb(fadeIn), accent.argb(0.85f), accent.argb()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = lineWidth * 4.5f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        shader = LinearGradient(rect.left, 0f, rect.right, 0f, intArrayOf(accent.argb(0.05f), accent.argb(0.40f)), null, Shader.TileMode.CLAMP)
        maskFilter = BlurMaskFilter(lineWidth * 4f, BlurMaskFilter.Blur.NORMAL)
    })
    drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = lineWidth; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        shader = fade
    })
    return points.last()
}

/** Faint dashed horizontal guides across [rect]. */
internal fun Canvas.guides(rect: RectF, count: Int, alpha: Int = 16) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(alpha, 255, 255, 255); strokeWidth = 1.5f; pathEffect = DashPathEffect(floatArrayOf(4f, 10f), 0f)
    }
    for (i in 0 until count) {
        val y = rect.top + rect.height() * i / (count - 1).coerceAtLeast(1)
        drawLine(rect.left, y, rect.right, y, paint)
    }
}

/** Which way the fill went, for the marker's core: a dot (unknown), ▲ (buy) or ▼ (sell). */
internal enum class MarkerShape { DOT, BUY, SELL }

/** The "filled here" marker: a halo, a ring and a bright core at [p] ([shape]: dot, ▲ or ▼). */
internal fun Canvas.fillMarker(p: PointF, accent: Color, scale: Float = 1f, shape: MarkerShape = MarkerShape.DOT) {
    if (shape != MarkerShape.DOT) {
        drawCircle(p.x, p.y, 34f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(0.40f); maskFilter = BlurMaskFilter(24f * scale, BlurMaskFilter.Blur.NORMAL) })
        drawCircle(p.x, p.y, 22f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF0141920.toInt() })
        drawCircle(p.x, p.y, 22f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f * scale; color = accent.argb() })
        val t = 11f * scale
        val dir = if (shape == MarkerShape.BUY) -1f else 1f // ▲ points up, ▼ down
        drawPath(Path().apply {
            moveTo(p.x, p.y + dir * t)
            lineTo(p.x + t * 0.95f, p.y - dir * t * 0.62f)
            lineTo(p.x - t * 0.95f, p.y - dir * t * 0.62f)
            close()
        }, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(); strokeJoin = Paint.Join.ROUND; style = Paint.Style.FILL_AND_STROKE; strokeWidth = 2f })
        return
    }
    drawCircle(p.x, p.y, 30f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(0.40f); maskFilter = BlurMaskFilter(22f * scale, BlurMaskFilter.Blur.NORMAL) })
    drawCircle(p.x, p.y, 17f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(0.18f) })
    drawCircle(p.x, p.y, 17f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * scale; color = accent.argb(0.85f) })
    drawCircle(p.x, p.y, 8f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    drawCircle(p.x, p.y, 8f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(0.55f) })
}

/** A small glass tag with [label], its tip pointing at [anchor] from above. */
internal fun Canvas.markerTag(label: String, anchor: PointF, accent: Color, fonts: ReceiptFonts, text: Int, maxRight: Float, size: Float = 24f) {
    val paint = textPaint(fonts.semibold, size, text, tracking = 0.02f)
    val w = paint.measureText(label) + size * 1.3f
    val h = size * 1.9f
    val right = min(maxRight, anchor.x + w / 2)
    val rect = RectF(right - w, anchor.y - 40f - h, right, anchor.y - 40f)
    drawRoundRect(rect, h / 2, h / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6141920.toInt() })
    drawRoundRect(rect, h / 2, h / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = accent.argb(0.55f) })
    drawText(label, rect.left + size * 0.65f, rect.centerY() + paint.capHeight / 2, paint)
}

// --- Text runs ---

/** Draws a subscript-zero price with its left edge at [x]; returns its width. */
internal fun Canvas.price(parts: HudPriceParts, x: Float, baseline: Float, paint: Paint): Float {
    drawText(parts.lead, x, baseline, paint)
    var at = x + paint.measureText(parts.lead)
    if (parts.zeros > 0) {
        val size = paint.textSize
        val small = Paint(paint).apply { textSize = size * SUBSCRIPT_SCALE }
        val zeros = parts.zeros.toString()
        drawText(zeros, at, baseline + size * SUBSCRIPT_DROP, small)
        at += small.measureText(zeros)
        drawText(parts.digits, at, baseline, paint)
        at += paint.measureText(parts.digits)
    }
    return at - x
}

internal fun Paint.priceWidth(parts: HudPriceParts): Float = priceWidth(parts, { s, size -> widthAt(s, size) }, textSize)

/** A tracked uppercase micro-label. */
internal fun Canvas.label(text: String, x: Float, baseline: Float, fonts: ReceiptFonts, color: Int, size: Float = 22f, align: Paint.Align = Paint.Align.LEFT) {
    drawText(text, x, baseline, textPaint(fonts.semibold, size, color, tracking = 0.16f).apply { textAlign = align })
}

/** A short arrow pointing up-right (an external link), [size] px square, its bottom-left at ([x], [y]). */
internal fun Canvas.linkArrow(x: Float, y: Float, size: Float, color: Int) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = size * 0.14f; this.color = color; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    drawLine(x, y, x + size, y - size, p)
    drawPath(Path().apply { moveTo(x + size * 0.35f, y - size); lineTo(x + size, y - size); lineTo(x + size, y - size * 0.35f) }, p)
}
