package trade.scouter.app.sheet

import trade.scouter.app.BuildConfig
import trade.scouter.app.scout.rememberScreenshotPicker

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.ArrowGlyph
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.formatAmount
import trade.scouter.app.ui.components.formatUsd
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.Violet
import trade.scouter.app.ui.theme.VioletText
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Mint for a swap that landed on chain, violet for a paper fill: never the same colour. */
fun receiptAccent(receipt: SwapReceipt): Color = if (receipt.paper) Violet else Mint

fun solscanUrl(signature: String): String = "https://solscan.io/tx/$signature"

/** The text shared with the receipt image. A paper fill says it is simulated; a real swap links its transaction. */
fun receiptShareText(receipt: SwapReceipt): String {
    val trade = receiptCopy(receipt)
    val caption = "${trade.verb} ${trade.symbol} with Scouter"
    return when {
        receipt.paper && !BuildConfig.HAS_SCANNER -> "$caption\n$PRACTICE_COMPLETE"
        receipt.paper -> "$caption\nSimulated paper trade. No funds moved."
        receipt.signature != null -> "$caption\n${solscanUrl(receipt.signature)}"
        else -> caption
    }
}

/**
 * [final] as [formatAmount] shows it, counted up to [fraction] of its value, with the same number
 * of decimals throughout so only the digits change (tabular figures keep each digit's width).
 */
fun countUpText(final: BigDecimal, fraction: Float): String {
    val shown = formatAmount(final)
    if (fraction >= 1f) return shown
    val decimals = shown.substringAfter('.', "").length
    val value = final.multiply(BigDecimal(fraction.coerceAtLeast(0f).toDouble())).setScale(decimals, RoundingMode.DOWN)
    return String.format(Locale.US, "%,.${decimals}f", value)
}

/**
 * The success moment, in place of the trade form: a check that draws itself (mint on chain,
 * violet for paper), "Swapped" or "Paper fill", the amount received counting up from 0, then
 * Paid, Price and Time (and Solscan for a real swap), with a confirm haptic. Then Share and the
 * primary exit ([exit]: back to the app underneath, or Done inside Scouter). The entry plays once
 * per receipt and is skipped with animations off.
 */
@Composable
fun SuccessReceipt(receipt: SwapReceipt, exit: ReceiptExit, actions: SwapActions) {
    val accent = receiptAccent(receipt)
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val played = rememberSaveable(receipt.id) { mutableStateOf(false) }
    val animate = remember(receipt.id) { !reducedMotion && !played.value }
    val check = remember(receipt.id) { Animatable(if (animate) 0f else 1f) }
    val count = remember(receipt.id) { Animatable(if (animate) 0f else 1f) }
    val rows = remember(receipt.id) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(receipt.id) {
        if (!played.value) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        played.value = true
        if (animate) {
            launch { check.animateTo(1f, tween(380, delayMillis = 120, easing = EmphasizedDecelerate)) }
            launch { count.animateTo(1f, tween(620, delayMillis = 160, easing = Emphasized)) }
            launch { rows.animateTo(1f, tween(280, delayMillis = 560)) }
        }
    }

    val practice = receipt.paper && !BuildConfig.HAS_SCANNER
    val got = receipt.outAmount.toBigIntegerOrNull()?.toUiAmount(receipt.output.decimals)
    Column(Modifier.fillMaxWidth().glassInset(RoundedCornerShape(16.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckMark(accent, check.value, Modifier.size(34.dp))
            Spacer(Modifier.width(12.dp))
            if (practice) {
                Text(PRACTICE_COMPLETE, Modifier.weight(1f), style = HudType.BodyStrong, color = VioletText)
            } else Column(Modifier.weight(1f)) {
                Text(if (receipt.paper) "Swap simulated" else "Swapped", style = HudType.Title, color = TextPrimary)
                Text(
                    if (receipt.paper) "No funds moved." else "Landed on Solana",
                    style = HudType.Caption,
                    color = if (receipt.paper) VioletText else Mint,
                )
            }
            if (!practice) QuietAction(if (receipt.paper) "Try again" else "New trade", actions.onDismissReceipt, color = TextSecondary)
        }
        Spacer(Modifier.height(16.dp))
        Text(if (receipt.paper) "Simulated output" else "You received", style = HudType.Caption, color = TextMuted)
        FlowRow(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                contentDescription = "Got ${got?.let(::formatAmount) ?: "unknown"} ${receipt.output.symbol}"
            },
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            Text(
                got?.let { countUpText(it, count.value) } ?: "Unavailable",
                style = HudType.Price.copy(fontSize = 30.sp, lineHeight = 36.sp),
                color = TextPrimary,
            )
            Text(" ${receipt.output.symbol}", Modifier.padding(bottom = 4.dp), style = HudType.Symbol, color = TextSecondary)
        }
        Column(
            Modifier
                .padding(top = 12.dp)
                .graphicsLayer {
                    alpha = rows.value
                    translationY = (1f - rows.value) * 8.dp.toPx()
                },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReceiptLine(if (receipt.paper) "Simulated input" else "Paid", receiptAmount(receipt.inAmount, receipt.input.decimals, receipt.input.symbol))
            ReceiptLine("Price", formatUsd(receipt.fillPriceUsd) + " / ${receipt.token.symbol}")
            ReceiptLine("Time", DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(receipt.timeMillis)))
            if (!practice) receipt.signature?.let { sig -> SolscanRow(sig) { actions.onSolscan(sig) } }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ShareButton { actions.onShare(receipt) }
            Spacer(Modifier.width(10.dp))
            PrimaryCta(if (practice) "Done" else exit.label, actions.onExit, Modifier.weight(1f), accent = accent)
        }
        if (practice) {
            val pick = rememberScreenshotPicker(actions.onScreenshotPicked)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QuietAction("Check my screenshot", pick, color = Mint)
                QuietAction("Try again", actions.onDismissReceipt, color = TextSecondary)
            }
        }
    }
}

private fun receiptAmount(baseUnits: String, decimals: Int, symbol: String): String =
    baseUnits.toBigIntegerOrNull()?.let { "${formatAmount(it.toUiAmount(decimals))} $symbol" } ?: "—"

@Composable
private fun ReceiptLine(label: String, value: String) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.padding(end = 8.dp), style = HudType.Body, color = TextMuted)
        Text(value, style = HudType.Value.copy(fontSize = HudType.Body.fontSize), color = TextPrimary)
    }
}

@Composable
private fun SolscanRow(signature: String, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = "View on Solscan", onClick = onOpen)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("View on Solscan", style = HudType.BodyStrong, color = Mint)
        Spacer(Modifier.width(6.dp))
        ArrowGlyph(Mint, Modifier.size(width = 11.dp, height = 9.dp).graphicsLayer { rotationZ = -45f })
        Spacer(Modifier.weight(1f))
        Text(signature.shortAddress(), style = HudType.Value, color = TextMuted, maxLines = 1)
    }
}

/** Secondary 54 dp button beside the primary exit. */
@Composable
private fun ShareButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .height(54.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShareGlyph(TextPrimary, Modifier.size(width = 16.dp, height = 18.dp))
        Spacer(Modifier.width(10.dp))
        Text("Share", style = HudType.Cta, color = TextPrimary)
    }
}

/** An arrow rising out of a tray. */
@Composable
private fun ShareGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = 1.7.dp.toPx()
        val w = size.width
        val h = size.height
        val stroke = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(w / 2, s), Offset(w / 2, h * 0.62f), s, StrokeCap.Round)
        drawPath(Path().apply { moveTo(w * 0.22f, h * 0.28f); lineTo(w / 2, s); lineTo(w * 0.78f, h * 0.28f) }, color, style = stroke)
        drawPath(Path().apply { moveTo(s, h * 0.5f); lineTo(s, h - s); lineTo(w - s, h - s); lineTo(w - s, h * 0.5f) }, color, style = stroke)
    }
}

/** A ring and a check, drawn as one stroke up to [progress]. */
@Composable
private fun CheckMark(color: Color, progress: Float, modifier: Modifier = Modifier) {
    Box(modifier.clip(androidx.compose.foundation.shape.CircleShape).background(color.copy(alpha = 0.14f * progress))) {
        Canvas(Modifier.matchParentSize()) {
            val s = 2.4.dp.toPx()
            val ring = (progress / 0.55f).coerceIn(0f, 1f)
            val tick = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)
            drawArc(color, -90f, 360f * ring, useCenter = false, style = Stroke(s * 0.7f, cap = StrokeCap.Round))
            if (tick > 0f) {
                val path = Path().apply {
                    moveTo(size.width * 0.29f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.66f)
                    lineTo(size.width * 0.72f, size.height * 0.37f)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val partial = Path()
                measure.getSegment(0f, measure.length * tick, partial, true)
                drawPath(partial, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
