package trade.scouter.app.sheet

import trade.scouter.app.BuildConfig

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.withSave
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Obsidian
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.TextFaint
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.Violet
import trade.scouter.app.ui.theme.VioletText

/** Everything one render needs. Paper is violet everywhere, on chain mint: never the same light. */
internal class ReceiptScene(
    val copy: ReceiptCopy,
    val snapshot: ReceiptSnapshot?,
    val logo: Bitmap?,
    val fonts: ReceiptFonts,
    val wordmark: Drawable,
    val horizon: Drawable,
) {
    val paper = copy.paper
    val accent: Color = if (paper) Violet else IrisMint
    val accentText: Color = if (paper) VioletText else IrisMint
    val closes: List<Double>? = receiptChart(snapshot)
    val badge: BadgeKind? = snapshot?.badge
    val warning: String? = snapshot?.warning?.takeIf { badge?.isAlarm() == true }
    val chartLabel: String = listOfNotNull("${copy.unit} / USD", snapshot?.timeframe?.let(Timeframes::label)).joinToString(" · ")
    val primary = TextPrimary.argb()
    val secondary = TextSecondary.argb()
    val muted = Color(0xFFA8B1C2).argb()
    val faint = TextFaint.argb()
}

private const val W = ReceiptImage.WIDTH.toFloat()
private const val H = ReceiptImage.HEIGHT.toFloat()

// ---------------------------------------------------------------------------------------------
// Shared blocks
// ---------------------------------------------------------------------------------------------

/** The status banner pill: violet "PAPER FILL · SIMULATED" or mint "SWAPPED ON SOLANA". */
private fun Canvas.statusPill(s: ReceiptScene, right: Float, cy: Float, height: Float) {
    chip(
        s.copy.status, right, cy, height, s.accent, s.fonts,
        textColor = s.accentText,
        glyph = if (s.paper) Glyph.WARN else Glyph.CHECK,
        glow = s.paper,
        alignRight = true,
        fillAlpha = if (s.paper) 0.22f else 0.12f,
    )
}

/**
 * The hero amount run: amount, unit, and on paper the SIMULATED tag on the same line, fitted
 * as one group to [available] px. Returns the drawn scale (1 = preferred size).
 */
private class AmountRun(s: ReceiptScene, size: Float, available: Float) {
    private val amountPaint = textPaint(s.fonts.semibold, size, s.primary, tabular = true, tracking = -0.035f)
    private val unitPaint = textPaint(s.fonts.semibold, size * 0.40f, s.secondary, tracking = -0.01f)
    private val gap = size * 0.12f
    /** The SIMULATED tag never shrinks with the amount: it is fixed, and the amount fits around it. */
    private val tagH = SIMULATED_TAG_HEIGHT
    private val paper = s.paper
    private val scene = s
    private val tagW = if (paper) gap + scene.chipWidth(SIMULATED_TAG, tagH) else 0f
    private val natural: Float = amountPaint.measureText(s.copy.amount) + gap + unitPaint.measureText(s.copy.unit)
    val scale = fitTextSize(1f, natural, available - tagW, 0.30f)

    init {
        amountPaint.textSize *= scale
        unitPaint.textSize *= scale
    }

    val capHeight: Float get() = amountPaint.capHeight

    /** Drawn width of the whole run. */
    val width: Float get() = natural * scale + tagW

    fun draw(canvas: Canvas, x: Float, baseline: Float) {
        canvas.drawText(scene.copy.amount, x, baseline, amountPaint)
        var at = x + amountPaint.measureText(scene.copy.amount) + gap * scale
        canvas.drawText(scene.copy.unit, at, baseline, unitPaint)
        at += unitPaint.measureText(scene.copy.unit) + gap * scale
        if (paper) {
            at += gap * (1f - scale) // the tag's gap is fixed too
            canvas.chip(SIMULATED_TAG, at, baseline - unitPaint.capHeight / 2, tagH, scene.accent, scene.fonts, textColor = VioletText, fillAlpha = 0.22f, glow = true)
        }
    }
}

private const val SIMULATED_TAG_HEIGHT = 48f

private fun ReceiptScene.chipWidth(label: String, height: Float): Float =
    Canvas().chip(label, 0f, 0f, height, accent, fonts, measureOnly = true).width()

/**
 * Under the hero amount. A buy: quiet "for 0.007142 SOL · $1.00". A sell leads with its proceeds,
 * brighter: "→ 0.0213 SOL · $1.27". [flow] picks the sell form (A only; B keeps "for").
 */
private fun Canvas.counterLine(s: ReceiptScene, x: Float, baseline: Float, size: Float, available: Float, center: Float? = null, flow: Boolean = false) {
    if (flow && !s.copy.buy) {
        val body = textPaint(s.fonts.semibold, size * 1.06f, s.primary, tabular = true)
        val arrowW = body.textSize * 0.80f
        val gap = body.textSize * 0.36f
        body.textSize = fitTextSize(body.textSize, arrowW + gap + body.measureText(s.copy.counter), available, size * 0.6f)
        val aw = body.textSize * 0.80f
        val g = body.textSize * 0.36f
        val text = ellipsize(s.copy.counter, available - aw - g) { body.measureText(it) }
        val start = if (center != null) center - (aw + g + body.measureText(text)) / 2 else x
        flowArrow(start, baseline - body.capHeight / 2, aw, body.textSize * 0.09f, s.accentText.argb())
        drawText(text, start + aw + g, baseline, body)
        return
    }
    val lead = textPaint(s.fonts.medium, size, s.muted)
    val body = textPaint(s.fonts.medium, size, s.secondary, tabular = true)
    val natural = lead.measureText("for ") + body.measureText(s.copy.counter)
    val fitted = fitTextSize(size, natural, available, size * 0.6f)
    lead.textSize = fitted
    body.textSize = fitted
    val text = ellipsize(s.copy.counter, available - lead.measureText("for ")) { body.measureText(it) }
    val start = if (center != null) center - (lead.measureText("for ") + body.measureText(text)) / 2 else x
    drawText("for ", start, baseline, lead)
    drawText(text, start + lead.measureText("for "), baseline, body)
}

/** → : a shaft and an open head, [w] wide, centred on [cy]. */
private fun Canvas.flowArrow(x: Float, cy: Float, w: Float, stroke: Float, color: Int) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; this.color = color; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    drawLine(x, cy, x + w, cy, p)
    drawPath(Path().apply { moveTo(x + w * 0.62f, cy - w * 0.36f); lineTo(x + w, cy); lineTo(x + w * 0.62f, cy + w * 0.36f) }, p)
}

/** Height of the direction chip, in image px (1080 wide). Was 54 with a glow: too much colour. */
private const val DIRECTION_CHIP_H = 38f

/**
 * The direction chip: ↗ BOUGHT / PAPER BUY solid in the accent, ↘ SOLD / PAPER SELL hollow.
 * Shape, glyph and words tell buy from sell; the colour stays the accent (mint on chain, violet on paper).
 */
private fun Canvas.directionChip(s: ReceiptScene, x: Float, cy: Float, height: Float, measureOnly: Boolean = false): RectF {
    val solid = s.copy.buy
    return chip(
        s.copy.direction, x, cy, height, s.accent, s.fonts,
        textColor = if (!solid) s.accentText else if (s.paper) Color.White else OnMint,
        glyph = if (s.copy.buy) Glyph.RISE else Glyph.FALL,
        fillAlpha = if (solid) 1f else 0.10f,
        glow = false, // glow means an alarm (verdict chips); a solid fill is loud enough here
        measureOnly = measureOnly,
        border = 1f,
        borderWidth = if (solid) 2f else 3f,
        // Compact: about the verdict chip's label size, in a tighter, shorter pill.
        textRatio = 0.50f,
        padRatio = 0.30f,
    )
}

/** The alarm reason under the token: a dot and one line in the badge's colour. */
private fun Canvas.warningLine(s: ReceiptScene, x: Float, baseline: Float, available: Float, size: Float = 28f) {
    val badge = s.badge ?: return
    val text = s.warning ?: return
    val paint = textPaint(s.fonts.semibold, size, badge.color.argb())
    drawCircle(x + size * 0.22f, baseline - paint.capHeight / 2, size * 0.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badge.color.argb() })
    val line = paint.fit(text, available - size * 0.8f, size * 0.8f)
    drawText(line, x + size * 0.8f, baseline, paint)
}

/** The verdict chip, big and lit when it is an alarm. */
private fun Canvas.verdictChip(s: ReceiptScene, x: Float, cy: Float, height: Float, alignRight: Boolean, measureOnly: Boolean = false): RectF? {
    val badge = s.badge ?: return null
    val alarm = badge.isAlarm()
    return chip(
        badge.label, x, cy, if (alarm) height * 1.12f else height, badge.color, s.fonts,
        glyph = badge.glyph(), glow = alarm, alignRight = alignRight, fillAlpha = if (badge == BadgeKind.UNVERIFIED) 0.08f else if (alarm) 0.20f else 0.14f,
        measureOnly = measureOnly,
    )
}

/** Price, Route, Time, Tx in a 2 × 2 grid; on chain, "Verify on Solscan" under it. Returns the height. */
private fun Canvas.detailsGrid(s: ReceiptScene, left: Float, right: Float, top: Float, rowGap: Float = 100f, draw: Boolean = true): Float {
    val linkRow = !s.paper && s.copy.tx != null
    val height = rowGap * 2 - 4f + if (linkRow || s.paper) 56f else 0f
    if (!draw) return height
    val col = (right - left) / 2
    val labelSize = 24f
    val valueSize = 34f
    fun cell(i: Int, label: String, value: (Float, Float, Float) -> Unit) {
        val x = left + (i % 2) * (col + 8f)
        val y = top + (i / 2) * rowGap
        label(label, x, y + 22f, s.fonts, s.muted, labelSize)
        value(x, y + 66f, col - 24f)
    }
    val valuePaint = { color: Int -> textPaint(s.fonts.medium, valueSize, color, tabular = true) }
    cell(0, "FILL PRICE") { x, y, w ->
        val p = valuePaint(s.primary)
        p.textSize = fitTextSize(valueSize, p.priceWidth(s.copy.price) + p.measureText(" / ${s.copy.unit}"), w, 20f)
        val used = price(s.copy.price, x, y, p)
        val unit = textPaint(s.fonts.medium, p.textSize, s.muted)
        drawText(ellipsize(" / ${s.copy.unit}", w - used) { unit.measureText(it) }, x + used, y, unit)
    }
    cell(1, "ROUTE") { x, y, w ->
        val p = valuePaint(s.primary)
        drawText(p.fit(s.copy.route, w, 20f), x, y, p)
    }
    cell(2, "TIME") { x, y, w ->
        val p = valuePaint(s.primary)
        drawText(p.fit(s.copy.time, w, 20f), x, y, p)
    }
    cell(3, "TRANSACTION") { x, y, w ->
        if (s.copy.tx != null) {
            val p = valuePaint(s.primary)
            drawText(p.fit(s.copy.tx, w, 20f), x, y, p)
        } else if (s.paper) {
            val p = valuePaint(VioletText.argb())
            drawText(p.fit("None · simulated", w, 20f), x, y, p)
        } else {
            drawText("\u2014", x, y, valuePaint(s.muted))
        }
    }
    if (linkRow) {
        val y = top + rowGap * 2 + 40f
        val p = textPaint(s.fonts.semibold, 28f, IrisMint.argb())
        drawText("Verify on Solscan", left, y, p)
        linkArrow(left + p.measureText("Verify on Solscan") + 14f, y - 2f, 16f, IrisMint.argb())
    } else if (s.paper) {
        val y = top + rowGap * 2 + 40f
        val p = textPaint(s.fonts.medium, 26f, VioletText.argb())
        val notice = if (BuildConfig.HAS_SCANNER) "Simulated fill at a live Jupiter quote · no funds moved" else PRACTICE_COMPLETE
        drawText(p.fit(notice, right - left, 18f), left, y, p)
    }
    return height
}

/** A hairline that fades in and out at its ends. */
private fun Canvas.fadedRule(left: Float, right: Float, y: Float, color: Color, alpha: Float = 0.16f) {
    drawLine(left, y, right, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f
        shader = LinearGradient(left, 0f, right, 0f, intArrayOf(color.argb(0f), color.argb(alpha), color.argb(alpha), color.argb(0f)), floatArrayOf(0f, 0.2f, 0.8f, 1f), Shader.TileMode.CLAMP)
    })
}

/** Reuse Home's optical artwork. The paper palette stays violet, including the reflected light. */
private fun Canvas.receiptBackdrop(s: ReceiptScene, ticket: Boolean = false) {
    drawColor(Obsidian.argb())
    if (s.paper) {
        s.horizon.colorFilter = ColorMatrixColorFilter(
            floatArrayOf(
                0.35f, 0f, 0.65f, 0f, 0f,
                0.45f, 0.16f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
    // In the ticket layout the chart has no panel behind it. End the artwork above the plot.
    s.horizon.alpha = if (ticket) 110 else 255
    s.horizon.setBounds(0, 0, width, if (ticket) 400 else 728)
    s.horizon.draw(this)
}

// ---------------------------------------------------------------------------------------------
// A · Hero card
// ---------------------------------------------------------------------------------------------

/**
 * A: one glass card on obsidian lit by a single aurora (mint on chain, violet on paper). Inside:
 * the token (logo with a lit ring, verb, $SYMBOL, verdict chip), the amount at hero scale, a
 * glowing price line ending in the "filled here" marker, then a quiet 2 × 2 of details.
 */
internal fun Canvas.drawHeroCard(s: ReceiptScene) {
    receiptBackdrop(s)
    aurora(W * 0.74f, -40f, W * 1.05f, H * 0.62f, if (s.paper) Violet else Color(0xFF717FCD), 0.21f)
    aurora(W * 0.10f, H * 1.02f, W * 0.8f, H * 0.32f, s.accent, 0.06f)

    // Header: wordmark and the status banner.
    wordmark(s.wordmark, 60f, 90f)
    statusPill(s, W - 60f, 90f, 60f)

    val card = RectF(44f, 186f, W - 44f, 1196f)
    // An on-chain COPYCAT/DANGER/CAUTION buy lights the card's edge in the alarm colour, not mint.
    val edge = s.badge?.takeIf { it.isAlarm() && !s.paper }?.color ?: s.accent
    glassCard(card, 52f, edge, glow = if (s.paper) 0.20f else 0.14f)
    if (s.paper) simulatedTexture(card, s.fonts, android.graphics.Color.argb(9, 255, 255, 255))

    val l = card.left + 60f
    val r = card.right - 60f
    val details = card.bottom - 48f - detailsGrid(s, l, r, 0f, rowGap = 94f, draw = false)
    if (s.closes != null) heroRows(s, card, l, r, details) else heroMedal(s, card, l, r, details)

    // Details.
    fadedRule(card.left + 24f, card.right - 24f, details - 18f, Color.White, 0.10f)
    detailsGrid(s, l, r, details + 4f, rowGap = 94f)

    receiptCredit(s, 1282f)
    grain()
}

/** A with a chart: the token row, the amount, then the price line down to the details. */
private fun Canvas.heroRows(s: ReceiptScene, card: RectF, l: Float, r: Float, details: Float) {
    val logoR = 62f
    val heroTop = card.top + 50f
    tokenLogo(s.logo, s.copy.unit, l + logoR, heroTop + logoR, logoR, s.accent, s.fonts, s.primary)
    val tx = l + logoR * 2 + 34f
    val chipRect = verdictChip(s, r, heroTop + 26f, 50f, alignRight = true)
    val dirRect = directionChip(s, tx, heroTop + 24f, DIRECTION_CHIP_H)
    s.snapshot?.name?.let { name ->
        val namePaint = textPaint(s.fonts.medium, 28f, s.muted)
        val room = (chipRect?.left ?: r) - 20f - (dirRect.right + 18f)
        if (room > 60f) drawText(namePaint.fit(name, room, 22f), dirRect.right + 18f, heroTop + 24f + namePaint.capHeight / 2, namePaint)
    }
    val symPaint = textPaint(s.fonts.semibold, 80f, s.primary, tracking = -0.025f)
    drawText(symPaint.fit(s.copy.symbol, r - tx, 40f), tx, heroTop + logoR * 2 - 6f, symPaint)
    var y = heroTop + logoR * 2
    if (s.warning != null) {
        warningLine(s, l, y + 58f, r - l)
        y += 66f
    }

    val run = AmountRun(s, 132f, r - l)
    val amountBase = y + 46f + run.capHeight
    run.draw(this, l - 4f, amountBase)
    counterLine(s, l, amountBase + 62f, 36f, r - l, flow = true)

    val top = amountBase + 62f + 30f
    val bottom = details - 30f
    if (bottom - top < 150f) return // never at this size: the budget leaves ≥ 200 px
    val lineRect = RectF(card.left, top + 64f, r - 30f, bottom - 54f)
    val end = chartPoints(s.closes!!, lineRect).last()
    withSave {
        clipPath(Path().apply { addRoundRect(card, 52f, 52f, Path.Direction.CW) })
        guides(RectF(card.left, lineRect.top, card.right, lineRect.bottom), 4, 12)
        glowingLine(s.closes, lineRect, bottom, s.accent)
    }
    chartLabel(s, l, top + 30f, (r - l) * 0.62f)
    dropLine(end, bottom - 8f, s.accent)
    fillMarker(end, s.accent, shape = if (s.copy.buy) MarkerShape.BUY else MarkerShape.SELL)
    markerTag(s.copy.markerLabel, end, s.accent, s.fonts, s.primary, r + 20f)
}

/**
 * A without closes: a centred medal. The logo sits in the scope rings, then the verb, $SYMBOL,
 * the verdict chip and the amount, all centred in the space the chart would have used.
 */
private fun Canvas.heroMedal(s: ReceiptScene, card: RectF, l: Float, r: Float, details: Float) {
    val cx = card.centerX()
    val logoR = if (s.warning != null) 68f else 82f
    val run = AmountRun(s, 128f, r - l)
    val chipH = 50f
    // Stack: logo, gap, verb, symbol, chip, [warning], gap, amount, counter.
    val heights = listOf(logoR * 2, 60f + 42f, 22f + 58f, if (s.badge != null) 26f + chipH else 0f, if (s.warning != null) 50f else 0f, 70f + run.capHeight, 58f)
    val total = heights.sum()
    val regionTop = card.top + 40f
    val regionBottom = details - 30f
    var y = regionTop + ((regionBottom - regionTop) - total) / 2

    val logoC = PointF(cx, y + logoR)
    withSave {
        clipPath(Path().apply { addRoundRect(card, 52f, 52f, Path.Direction.CW) })
        scopeRings(logoC, s.accent, 0.62f)
    }
    tokenLogo(s.logo, s.copy.unit, logoC.x, logoC.y, logoR, s.accent, s.fonts, s.primary)
    y += logoR * 2 + 60f

    // Direction chip and the quiet name, centred as one row.
    val dirW = directionChip(s, 0f, 0f, DIRECTION_CHIP_H, measureOnly = true).width()
    val namePaint = textPaint(s.fonts.medium, 28f, s.muted)
    val name = s.snapshot?.name?.let { namePaint.fit(it, r - l - dirW - 18f, 22f) }
    val rowW = dirW + (name?.let { 18f + namePaint.measureText(it) } ?: 0f)
    val rowX = cx - rowW / 2
    directionChip(s, rowX, y + 8f, DIRECTION_CHIP_H)
    name?.let { drawText(it, rowX + dirW + 18f, y + 8f + namePaint.capHeight / 2, namePaint) }
    y += 42f
    val symPaint = textPaint(s.fonts.semibold, 80f, s.primary, tracking = -0.025f).apply { textAlign = Paint.Align.CENTER }
    drawText(symPaint.fit(s.copy.symbol, r - l, 40f), cx, y + 80f, symPaint)
    y += 22f + 58f
    if (s.badge != null) {
        val w = verdictChip(s, 0f, 0f, chipH, alignRight = false, measureOnly = true)!!.width()
        verdictChip(s, cx - w / 2, y + 26f + chipH / 2, chipH, alignRight = false)
        y += 26f + chipH
    }
    if (s.warning != null) {
        val paint = textPaint(s.fonts.semibold, 28f, s.badge!!.color.argb()).apply { textAlign = Paint.Align.CENTER }
        drawText(paint.fit(s.warning, r - l, 22f), cx, y + 44f, paint)
        y += 50f
    }
    val base = y + 70f + run.capHeight
    run.draw(this, cx - run.width / 2, base)
    counterLine(s, l, base + 58f, 34f, r - l, center = cx, flow = true)
}

/** "BONK / USD · 1H", fitted: the symbol is user data. */
private fun Canvas.chartLabel(s: ReceiptScene, x: Float, baseline: Float, max: Float) {
    val paint = textPaint(s.fonts.semibold, 20f, s.faint, tracking = 0.16f)
    drawText(paint.fit(s.chartLabel, max, 15f), x, baseline, paint)
}

/** Dashed drop from the fill point to [bottom]. */
private fun Canvas.dropLine(p: PointF, bottom: Float, accent: Color) {
    if (bottom <= p.y + 24f) return
    drawLine(p.x, p.y + 22f, p.x, bottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f
        pathEffect = DashPathEffect(floatArrayOf(6f, 8f), 0f)
        shader = LinearGradient(0f, p.y, 0f, bottom, accent.argb(0.7f), accent.argb(0.05f), Shader.TileMode.CLAMP)
    })
}

// ---------------------------------------------------------------------------------------------
// B · Ticket
// ---------------------------------------------------------------------------------------------

/**
 * B: editorial. The price line runs full bleed across the top half with the fill lit where it
 * ends; $SYMBOL is set huge over it, left-aligned. Below, a glass ticket: the amount, a
 * perforation, and a stub with the details. No closes: concentric scope rings around a ghosted
 * logo take the chart's place.
 */
internal fun Canvas.drawTicket(s: ReceiptScene) {
    receiptBackdrop(s, ticket = true)
    val left = 60f
    val right = W - 60f

    // Light and art.
    val markerAt: PointF
    if (s.closes != null) {
        val lineRect = RectF(-10f, 470f, W - 168f, 650f)
        markerAt = chartPoints(s.closes, lineRect).last()
        aurora(markerAt.x, markerAt.y, W * 0.95f, H * 0.50f, s.accent, if (s.paper) 0.36f else 0.26f)
        aurora(W * 0.15f, 0f, W * 0.7f, H * 0.28f, s.accent, 0.08f)
        guides(RectF(0f, 420f, W, 660f), 4, 11)
        glowingLine(s.closes, lineRect, 760f, s.accent, lineWidth = 6f, fadeIn = 0.15f)
        dropLine(markerAt, 690f, s.accent)
        fillMarker(markerAt, s.accent, 1.15f)
        val tag = if (s.paper && !BuildConfig.HAS_SCANNER) "Practice swap" else if (s.paper) "Paper fill here" else "Filled here"
        markerTag(tag, markerAt, s.accent, s.fonts, s.primary, right + 20f)
        chartLabel(s, left, 676f, (right - left) * 0.62f)
    } else {
        markerAt = PointF(W * 0.76f, 420f)
        aurora(markerAt.x, markerAt.y, W * 0.95f, H * 0.5f, s.accent, if (s.paper) 0.34f else 0.24f)
        scopeRings(markerAt, s.accent)
        val layer = saveLayerAlpha(0f, 0f, W, H, 56)
        tokenLogo(s.logo, s.copy.unit, markerAt.x, markerAt.y, 150f, s.accent, s.fonts, s.primary)
        restoreToCount(layer)
    }

    // Header.
    wordmark(s.wordmark, left, 90f)
    statusPill(s, right, 90f, 58f)

    // Editorial type.
    val verb = textPaint(s.fonts.semibold, 26f, s.accentText.argb(), tracking = 0.24f)
    val verbText = s.copy.verb.uppercase()
    drawText(verbText, left, 222f, verb)
    val verbEnd = left + verb.measureText(verbText)
    verdictChip(s, verbEnd + 22f, 222f - verb.capHeight / 2, 46f, alignRight = false)
    val sym = textPaint(s.fonts.bold, 172f, s.primary, tracking = -0.045f)
    drawText(sym.fit(s.copy.symbol, right - left + 8f, 64f), left - 8f, 222f + 34f + sym.capHeight, sym)
    val underY = 222f + 34f + sym.capHeight + 58f
    if (s.warning != null) {
        warningLine(s, left, underY, right - left, 30f)
    } else s.snapshot?.name?.let { name ->
        val p = textPaint(s.fonts.medium, 30f, s.muted)
        drawText(p.fit(name, (right - left) * 0.6f, 22f), left, underY, p)
    }

    // Ticket.
    val ticket = RectF(44f, 712f, W - 44f, 1252f)
    val perfY = 964f
    val notch = 26f
    withSave {
        clipOutPath(Path().apply {
            addCircle(ticket.left, perfY, notch, Path.Direction.CW)
            addCircle(ticket.right, perfY, notch, Path.Direction.CW)
        })
        glassCard(ticket, 40f, s.accent, glow = if (s.paper) 0.16f else 0.10f)
    }
    // Notch edges.
    val notchEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = android.graphics.Color.argb(26, 255, 255, 255) }
    drawArc(RectF(ticket.left - notch, perfY - notch, ticket.left + notch, perfY + notch), -90f, 180f, false, notchEdge)
    drawArc(RectF(ticket.right - notch, perfY - notch, ticket.right + notch, perfY + notch), 90f, 180f, false, notchEdge)
    drawLine(ticket.left + notch + 18f, perfY, ticket.right - notch - 18f, perfY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 5f; strokeCap = Paint.Cap.ROUND; color = android.graphics.Color.argb(64, 255, 255, 255)
        pathEffect = DashPathEffect(floatArrayOf(0.1f, 18f), 0f)
    })

    // After the ticket's glass, so the texture also crosses the amount and the stub.
    if (s.paper) simulatedTexture(RectF(0f, 0f, W, H), s.fonts, android.graphics.Color.argb(9, 255, 255, 255))

    val tl = ticket.left + 56f
    val tr = ticket.right - 56f
    // Logo seal on the ticket's top edge.
    tokenLogo(s.logo, s.copy.unit, tr - 58f, ticket.top, 58f, s.accent, s.fonts, s.primary)
    val run = AmountRun(s, 128f, tr - tl)
    val base = ticket.top + 66f + run.capHeight
    run.draw(this, tl - 4f, base)
    counterLine(s, tl, base + 62f, 34f, tr - tl)

    // Stub.
    detailsGrid(s, tl, tr, perfY + 28f, rowGap = 98f)

    receiptCredit(s, 1312f)
    grain()
}

/** A paper quote is not a completed Jupiter swap. Keep this visible even when shared without text. */
private fun Canvas.receiptCredit(s: ReceiptScene, baseline: Float) {
    val route = if (s.paper) "Quote via Jupiter" else "Swap via Jupiter"
    val note = "Powered by CoinGecko API   ·   $route"
    val paint = textPaint(s.fonts.medium, 30f, s.secondary).apply { textAlign = Paint.Align.CENTER }
    drawText(note, W / 2, baseline, paint)
}

/** Concentric scope rings with ticks: the no-chart art for B. */
private fun Canvas.scopeRings(c: PointF, accent: Color, scale: Float = 1f) {
    listOf(200f to 0.30f, 290f to 0.18f, 400f to 0.10f, 530f to 0.05f).forEach { (r, a) ->
        drawCircle(c.x, c.y, r * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = accent.argb(a) })
    }
    val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3f; color = accent.argb(0.35f); strokeCap = Paint.Cap.ROUND }
    val a = 230f * scale
    val b = 262f * scale
    drawLine(c.x, c.y - a, c.x, c.y - b, tick)
    drawLine(c.x, c.y + a, c.x, c.y + b, tick)
    drawLine(c.x - a, c.y, c.x - b, c.y, tick)
    drawLine(c.x + a, c.y, c.x + b, c.y, tick)
    drawCircle(c.x, c.y, 200f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent.argb(0.25f); maskFilter = BlurMaskFilter(60f * scale, BlurMaskFilter.Blur.OUTER) })
}
