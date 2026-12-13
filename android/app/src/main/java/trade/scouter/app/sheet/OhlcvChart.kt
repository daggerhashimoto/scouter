package trade.scouter.app.sheet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import trade.scouter.app.data.Candle
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.TextFaint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary

/**
 * Hand-drawn candlestick chart with volume along the bottom sixth, high/low price markers,
 * time bounds, and interactive touch scrubbing with Seeker segment-tick haptics.
 */
@Composable
fun OhlcvChart(candles: List<Candle>, modifier: Modifier = Modifier, height: Dp = 150.dp) {
    if (candles.isEmpty()) {
        Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text("No chart data for this pool", style = HudType.Label, color = TextMuted)
        }
        return
    }
    val first = candles.first().open
    val last = candles.last().close
    val range = remember(candles) { chartRange(candles) }
    val maxVolume = remember(candles) { candles.maxOf { it.volume }.takeIf { it > 0 } ?: 1.0 }
    val reducedMotion = rememberReducedMotion()
    val reveal = remember(candles.first().time, candles.size) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reveal) { if (!reducedMotion) reveal.animateTo(1f, tween(520, easing = EmphasizedDecelerate)) }

    var activeIndex by remember(candles) { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 10f)) }

    fun indexForX(x: Float, width: Float): Int {
        if (width <= 0f || candles.isEmpty()) return 0
        val slot = width / max(candles.size, MIN_SLOTS)
        return (x / slot).toInt().coerceIn(0, candles.lastIndex)
    }

    fun select(idx: Int?) {
        if (idx != null && idx != activeIndex) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
        activeIndex = idx
    }

    val active = activeIndex?.let { candles.getOrNull(it) }
    val (loRaw, hiRaw) = range

    Column(modifier.fillMaxWidth()) {
        // Live scrubbed candle readout, or compact High / Low axis markers at rest.
        Row(
            Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (active != null) {
                val closeText = hudPriceText(active.close)
                val deltaPct = if (first > 0.0) ((active.close - first) / first) * 100.0 else null
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        closeText,
                        Modifier.spokenPrices(closeText),
                        style = HudType.ValueStrong.copy(color = TextPrimary),
                        maxLines = 1,
                    )
                    if (deltaPct != null && deltaPct.isFinite()) {
                        Text(signedPercent(deltaPct), style = HudType.Caption, color = changeColor(deltaPct))
                    }
                }
                Text(formatCandleTime(active.time, candles), style = HudType.Caption, color = TextMuted)
            } else {
                val hiText = hudPriceText(hiRaw)
                val loText = hudPriceText(loRaw)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("H", style = HudType.Caption, color = TextFaint)
                    BasicText(hiText, Modifier.spokenPrices(hiText), style = HudType.Caption.copy(color = TextMuted), maxLines = 1)
                    Text("L", style = HudType.Caption, color = TextFaint)
                    BasicText(loText, Modifier.spokenPrices(loText), style = HudType.Caption.copy(color = TextMuted), maxLines = 1)
                }
                Text("Drag to inspect", style = HudType.Caption, color = TextFaint)
            }
        }

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(candles) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> select(indexForX(offset.x, size.width.toFloat())) },
                        onDragEnd = { activeIndex = null },
                        onDragCancel = { activeIndex = null },
                        onHorizontalDrag = { change, _ -> select(indexForX(change.position.x, size.width.toFloat())) },
                    )
                }
                .pointerInput(candles) {
                    detectTapGestures(
                        onPress = { offset ->
                            select(indexForX(offset.x, size.width.toFloat()))
                            tryAwaitRelease()
                            activeIndex = null
                        },
                    )
                }
                .semantics { contentDescription = "Interactive price chart, ${candles.size} candles" },
        ) {
            val volumeHeight = size.height * 0.16f
            val priceTop = 4.dp.toPx()
            val priceHeight = size.height - volumeHeight - 6.dp.toPx() - priceTop

            val grid = Color.White.copy(alpha = 0.05f)
            for (i in 0..3) {
                val gy = priceTop + priceHeight * i / 3f
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            }
            for (i in 1..3) {
                val gx = size.width * i / 4f
                drawLine(grid, Offset(gx, priceTop), Offset(gx, priceTop + priceHeight), strokeWidth = 0.75.dp.toPx())
            }

            var lo = loRaw
            var hi = hiRaw
            if (hi <= lo) {
                val pad = if (hi == 0.0) 1.0 else hi * 0.01
                hi += pad
                lo -= pad
            }

            val slot = size.width / max(candles.size, MIN_SLOTS)
            val body = (slot * 0.62f).coerceAtLeast(1f)
            fun y(price: Double): Float =
                (priceTop + priceHeight * (1 - (price - lo) / (hi - lo))).toFloat().coerceIn(priceTop, priceTop + priceHeight)

            drawLine(
                Color.White.copy(alpha = 0.16f),
                Offset(0f, y(first)),
                Offset(size.width, y(first)),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dash,
            )

            val p = reveal.value
            val n = candles.size
            val spread = max(n * 0.4f, 1f)
            candles.forEachIndexed { i, c ->
                val t = ((p * (n + spread) - i) / spread).coerceIn(0f, 1f)
                if (t <= 0f) return@forEachIndexed
                val up = c.close >= c.open
                val color = if (up) IrisMint else Coral
                val dim = if (activeIndex != null && activeIndex != i) 0.42f else 1f
                val cx = slot * i + slot / 2
                val mid = y((c.open + c.close) / 2)
                fun grow(v: Float) = mid + (v - mid) * t
                drawLine(color.copy(alpha = 0.85f * t * dim), Offset(cx, grow(y(c.high))), Offset(cx, grow(y(c.low))), strokeWidth = 1.dp.toPx())
                val top = grow(y(max(c.open, c.close)))
                val rectH = (grow(y(minOf(c.open, c.close))) - top).coerceAtLeast(1.dp.toPx())
                drawRect(color.copy(alpha = (if (up) 1f else 0.9f) * t * dim), Offset(cx - body / 2, top), Size(body, rectH))

                val vh = (volumeHeight * (c.volume / maxVolume)).toFloat() * t
                drawRect(color.copy(alpha = 0.35f * t * dim), Offset(cx - body / 2, size.height - vh), Size(body, vh))
            }

            // Crosshair when scrubbing, otherwise the pulsing last-close marker.
            val scrubbed = activeIndex
            if (scrubbed != null && scrubbed in candles.indices) {
                val c = candles[scrubbed]
                val cx = slot * scrubbed + slot / 2
                val cy = y(c.close)
                val tint = if (c.close >= c.open) IrisMint else Coral
                drawLine(Color.White.copy(alpha = 0.34f), Offset(cx, priceTop), Offset(cx, size.height), strokeWidth = 1.dp.toPx(), pathEffect = dash)
                drawLine(tint.copy(alpha = 0.32f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx(), pathEffect = dash)
                drawCircle(tint.copy(alpha = 0.28f), radius = 7.dp.toPx(), center = Offset(cx, cy))
                drawCircle(tint, radius = 3.dp.toPx(), center = Offset(cx, cy))
            } else {
                val dot = ((p - 0.8f) / 0.2f).coerceIn(0f, 1f)
                if (dot > 0f) {
                    val end = Offset(slot * (candles.size - 1) + slot / 2, y(last))
                    val tint = if (last >= first) IrisMint else Coral
                    drawCircle(tint.copy(alpha = 0.22f * dot), radius = 6.dp.toPx(), center = end)
                    drawCircle(tint.copy(alpha = dot), radius = 2.6.dp.toPx(), center = end)
                }
            }
        }

        // X-axis start and end time bounds.
        if (candles.size >= 2) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatCandleTime(candles.first().time, candles), style = HudType.Caption, color = TextFaint)
                Text(formatCandleTime(candles.last().time, candles), style = HudType.Caption, color = TextFaint)
            }
        }
    }
}

private val TIME_INTRADAY = DateTimeFormatter.ofPattern("MMM d HH:mm", Locale.US)
private val TIME_MULTI_DAY = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val TIME_LONG = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)

private fun formatCandleTime(epochSec: Long, candles: List<Candle>): String {
    val spanSec = (candles.lastOrNull()?.time ?: epochSec) - (candles.firstOrNull()?.time ?: epochSec)
    val formatter = when {
        spanSec >= 180L * 86_400L -> TIME_LONG
        spanSec >= 7L * 86_400L -> TIME_MULTI_DAY
        else -> TIME_INTRADAY
    }
    return runCatching {
        Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()).format(formatter)
    }.getOrDefault("")
}

/**
 * The price range to draw, as (low, high): every candle body, plus the wicks that reach no further
 * than twice the bodies' own range beyond them. Longer wicks are clipped at the chart edge.
 */
internal fun chartRange(candles: List<Candle>): Pair<Double, Double> {
    val bodyHi = candles.maxOf { max(it.open, it.close) }
    val bodyLo = candles.minOf { min(it.open, it.close) }
    val reach = (2 * (bodyHi - bodyLo)).takeIf { it > 0 } ?: (abs(bodyHi) * 0.5).takeIf { it > 0 } ?: 1.0
    val hi = candles.maxOf { c -> c.high.takeIf { it <= bodyHi + reach } ?: bodyHi }.coerceAtLeast(bodyHi)
    val lo = candles.minOf { c -> c.low.takeIf { it >= bodyLo - reach } ?: bodyLo }.coerceAtMost(bodyLo)
    return lo to hi
}

/** Few candles stay thin instead of stretching across the whole width. */
private const val MIN_SLOTS = 24
