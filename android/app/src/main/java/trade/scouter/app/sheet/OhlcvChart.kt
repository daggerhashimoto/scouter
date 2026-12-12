package trade.scouter.app.sheet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import trade.scouter.app.data.Candle
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.TextMuted

/**
 * Hand-drawn candlestick chart over faint gridlines, with volume along the bottom sixth.
 * Copes with a single candle and with a flat range (high == low).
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
    // The reveal redraws every frame. The series and its bounds do not change during it.
    val range = remember(candles) { chartRange(candles) }
    val maxVolume = remember(candles) { candles.maxOf { it.volume }.takeIf { it > 0 } ?: 1.0 }
    // Draws in once per series (a new timeframe replays it): candles rise from their mid-body left to right.
    val reducedMotion = rememberReducedMotion()
    val reveal = remember(candles.first().time, candles.size) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reveal) { if (!reducedMotion) reveal.animateTo(1f, tween(520, easing = EmphasizedDecelerate)) }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Price chart, ${candles.size} candles" },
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

        var (lo, hi) = range
        if (hi <= lo) { // flat: pad so the line sits mid-chart
            val pad = if (hi == 0.0) 1.0 else hi * 0.01
            hi += pad
            lo -= pad
        }

        val slot = size.width / max(candles.size, MIN_SLOTS)
        val body = (slot * 0.62f).coerceAtLeast(1f)
        // Clamped: a wick beyond the range (see chartRange) runs to the chart edge and stops there.
        fun y(price: Double): Float =
            (priceTop + priceHeight * (1 - (price - lo) / (hi - lo))).toFloat().coerceIn(priceTop, priceTop + priceHeight)

        // Dashed baseline at the first open, so the move over the window reads at a glance.
        drawLine(
            Color.White.copy(alpha = 0.16f),
            Offset(0f, y(first)),
            Offset(size.width, y(first)),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())),
        )

        val p = reveal.value
        val n = candles.size
        val spread = max(n * 0.4f, 1f) // how many candles are in motion at once
        candles.forEachIndexed { i, c ->
            val t = ((p * (n + spread) - i) / spread).coerceIn(0f, 1f)
            if (t <= 0f) return@forEachIndexed
            val up = c.close >= c.open
            val color = if (up) IrisMint else Coral
            val cx = slot * i + slot / 2
            val mid = y((c.open + c.close) / 2)
            fun grow(v: Float) = mid + (v - mid) * t
            drawLine(color.copy(alpha = 0.85f * t), Offset(cx, grow(y(c.high))), Offset(cx, grow(y(c.low))), strokeWidth = 1.dp.toPx())
            val top = grow(y(max(c.open, c.close)))
            val height = (grow(y(minOf(c.open, c.close))) - top).coerceAtLeast(1.dp.toPx())
            drawRect((if (up) color else color.copy(alpha = 0.9f)).copy(alpha = (if (up) 1f else 0.9f) * t), Offset(cx - body / 2, top), Size(body, height))

            val vh = (volumeHeight * (c.volume / maxVolume)).toFloat() * t
            drawRect(color.copy(alpha = 0.35f * t), Offset(cx - body / 2, size.height - vh), Size(body, vh))
        }
        // Last close marker with a soft halo, once the series is in.
        val dot = ((p - 0.8f) / 0.2f).coerceIn(0f, 1f)
        if (dot > 0f) {
            val end = Offset(slot * (candles.size - 1) + slot / 2, y(last))
            val tint = if (last >= first) IrisMint else Coral
            drawCircle(tint.copy(alpha = 0.22f * dot), radius = 6.dp.toPx(), center = end)
            drawCircle(tint.copy(alpha = dot), radius = 2.6.dp.toPx(), center = end)
        }
    }
}

/**
 * The price range to draw, as (low, high): every candle body, plus the wicks that reach no further
 * than twice the bodies' own range beyond them. Longer wicks are clipped at the chart edge. CoinGecko's
 * daily data can hold a single bad print (JUP's top pool, June 2025: a $9,967 high while JUP traded
 * near $0.50) that would otherwise flatten every other candle into a line.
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
