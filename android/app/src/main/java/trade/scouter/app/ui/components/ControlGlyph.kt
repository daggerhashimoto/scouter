package trade.scouter.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import trade.scouter.app.ui.theme.IrisMint

enum class ControlGlyph { Wallet, Scan, Pill, Notification }

/** Small line icons for Home and Settings. Paths share a 24-unit grid. */
@Composable
fun ControlIcon(glyph: ControlGlyph) {
    val tint = when (glyph) {
        ControlGlyph.Wallet -> Color(0xFFC6CCFF)
        ControlGlyph.Notification -> Color(0xFFFFDCA3)
        ControlGlyph.Pill -> Color(0xFF9DCCFF)
        ControlGlyph.Scan -> IrisMint
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(44.dp)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.18f), tint.copy(alpha = 0.04f))), shape)
            .border(1.dp, tint.copy(alpha = 0.16f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(23.dp)) {
            val pen = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            scale(size.width / 24f, pivot = Offset.Zero) {
                when (glyph) {
                    ControlGlyph.Wallet -> {
                        drawPath(Path().apply {
                            moveTo(19f, 7f)
                            lineTo(19f, 5f)
                            quadraticTo(19f, 2.6f, 16.5f, 3.2f)
                            lineTo(5f, 5.3f)
                            quadraticTo(2.8f, 5.8f, 3f, 8f)
                        }, tint, style = pen)
                        drawRoundRect(tint, Offset(3f, 7f), Size(18f, 14f), CornerRadius(3f), style = pen)
                        drawRoundRect(tint, Offset(14f, 12f), Size(7f, 4f), CornerRadius(2f), style = pen)
                    }
                    ControlGlyph.Scan -> {
                        for (i in listOf(-1f, 1f)) {
                            for (j in listOf(-1f, 1f)) {
                                drawPath(Path().apply {
                                    moveTo(12f + i * 4f, 12f + j * 9f)
                                    quadraticTo(12f + i * 9f, 12f + j * 9f, 12f + i * 9f, 12f + j * 4f)
                                }, tint, style = pen)
                            }
                        }
                        drawLine(tint, Offset(3f, 12f), Offset(21f, 12f), 1.8f, StrokeCap.Round)
                    }
                    ControlGlyph.Pill -> {
                        drawRoundRect(tint, Offset(5f, 2f), Size(14f, 20f), CornerRadius(3.5f), style = pen)
                        drawLine(tint, Offset(9.8f, 18.5f), Offset(14.2f, 18.5f), 1.5f, StrokeCap.Round)
                        drawLine(tint, Offset(15.6f, 8f), Offset(15.6f, 13f), 2.1f, StrokeCap.Round)
                    }
                    ControlGlyph.Notification -> {
                        drawPath(Path().apply {
                            moveTo(5f, 17.5f)
                            quadraticTo(3f, 17.5f, 4f, 15.5f)
                            quadraticTo(5.5f, 13f, 5.5f, 9.5f)
                            cubicTo(5.5f, 0.8f, 18.5f, 0.8f, 18.5f, 9.5f)
                            quadraticTo(18.5f, 13f, 20f, 15.5f)
                            quadraticTo(21f, 17.5f, 19f, 17.5f)
                            close()
                            moveTo(10f, 20.5f)
                            quadraticTo(12f, 22.6f, 14f, 20.5f)
                        }, tint, style = pen)
                    }
                }
            }
        }
    }
}
