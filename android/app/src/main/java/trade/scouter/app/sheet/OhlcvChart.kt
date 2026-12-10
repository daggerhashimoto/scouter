package trade.scouter.app.sheet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import trade.scouter.app.data.Candle
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import kotlin.math.max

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

        var hi = candles.maxOf { it.high }
        var lo = candles.minOf { it.low }
        if (hi <= lo) { // flat: pad so the line sits mid-chart
            val pad = if (hi == 0.0) 1.0 else hi * 0.01
            hi += pad
            lo -= pad
        }
        val maxVolume = candles.maxOf { it.volume }.takeIf { it > 0 } ?: 1.0

        val slot = size.width / max(candles.size, MIN_SLOTS)
        val body = (slot * 0.62f).coerceAtLeast(1f)
        fun y(price: Double): Float = (priceTop + priceHeight * (1 - (price - lo) / (hi - lo))).toFloat()

        // Dashed baseline at the first open, so the move over the window reads at a glance.
        drawLine(
            Color.White.copy(alpha = 0.16f),
            Offset(0f, y(first)),
            Offset(size.width, y(first)),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())),
        )

        candles.forEachIndexed { i, c ->
            val up = c.close >= c.open
            val color = if (up) Mint else Crimson
            val cx = slot * i + slot / 2
            drawLine(color.copy(alpha = 0.85f), Offset(cx, y(c.high)), Offset(cx, y(c.low)), strokeWidth = 1.dp.toPx())
            val top = y(max(c.open, c.close))
            val height = (y(minOf(c.open, c.close)) - top).coerceAtLeast(1.dp.toPx())
            drawRect(if (up) color else color.copy(alpha = 0.9f), Offset(cx - body / 2, top), Size(body, height))

            val vh = (volumeHeight * (c.volume / maxVolume)).toFloat()
            drawRect(color.copy(alpha = 0.22f), Offset(cx - body / 2, size.height - vh), Size(body, vh))
        }
        // Last close marker with a soft halo.
        val end = Offset(slot * (candles.size - 1) + slot / 2, y(last))
        val tint = if (last >= first) Mint else Crimson
        drawCircle(tint.copy(alpha = 0.22f), radius = 6.dp.toPx(), center = end)
        drawCircle(tint, radius = 2.6.dp.toPx(), center = end)
    }
}

/** Few candles stay thin instead of stretching across the whole width. */
private const val MIN_SLOTS = 24
