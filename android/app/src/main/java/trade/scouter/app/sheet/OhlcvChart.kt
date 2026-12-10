package trade.scouter.app.sheet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import trade.scouter.app.data.Candle
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.Hairline
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import kotlin.math.max

/**
 * Hand-drawn candlestick chart with volume bars along the bottom fifth.
 * Copes with a single candle and with a flat range (high == low).
 */
@Composable
fun OhlcvChart(candles: List<Candle>, modifier: Modifier = Modifier) {
    if (candles.isEmpty()) {
        Box(modifier.fillMaxWidth().height(CHART_HEIGHT), contentAlignment = Alignment.Center) {
            Text("No chart data for this pool", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        return
    }
    val first = candles.first().open
    val last = candles.last().close
    Canvas(
        modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT)
            .semantics { contentDescription = "Price chart, ${candles.size} candles" },
    ) {
        val volumeHeight = size.height * 0.2f
        val priceHeight = size.height - volumeHeight - 4.dp.toPx()

        var hi = candles.maxOf { it.high }
        var lo = candles.minOf { it.low }
        if (hi <= lo) { // flat: pad so the line sits mid-chart
            val pad = if (hi == 0.0) 1.0 else hi * 0.01
            hi += pad
            lo -= pad
        }
        val maxVolume = candles.maxOf { it.volume }.takeIf { it > 0 } ?: 1.0

        val slot = size.width / max(candles.size, MIN_SLOTS)
        val body = (slot * 0.6f).coerceAtLeast(1f)
        fun y(price: Double): Float = (priceHeight * (1 - (price - lo) / (hi - lo))).toFloat()

        // Baseline at the first open, so the move over the window reads at a glance.
        drawLine(Hairline, Offset(0f, y(first)), Offset(size.width, y(first)), strokeWidth = 1.dp.toPx())

        candles.forEachIndexed { i, c ->
            val color = if (c.close >= c.open) Mint else Crimson
            val cx = slot * i + slot / 2
            drawLine(color, Offset(cx, y(c.high)), Offset(cx, y(c.low)), strokeWidth = 1.dp.toPx())
            val top = y(max(c.open, c.close))
            val height = (y(minOf(c.open, c.close)) - top).coerceAtLeast(1.dp.toPx())
            drawRect(color, Offset(cx - body / 2, top), Size(body, height))

            val vh = (volumeHeight * (c.volume / maxVolume)).toFloat()
            drawRect(color.copy(alpha = 0.35f), Offset(cx - body / 2, size.height - vh), Size(body, vh))
        }
        // Last close marker.
        drawCircle(if (last >= first) Mint else Crimson, radius = 3.dp.toPx(), center = Offset(slot * (candles.size - 1) + slot / 2, y(last)))
    }
}

private val CHART_HEIGHT = 160.dp

/** Few candles stay thin instead of stretching across the whole width. */
private const val MIN_SLOTS = 24
