package trade.scouter.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import trade.scouter.app.BuildConfig
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.ui.components.ArrowGlyph
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.Skeleton
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

/** A null ticket reserves the quote layout while fetching, without keeping old amounts on screen. */
@Composable
internal fun QuoteSummary(ticket: SwapTicket?, max: Boolean = false, showProvider: Boolean = true) {
    Column(Modifier.fillMaxWidth().glassInset(RoundedCornerShape(16.dp))) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (showProvider && !BuildConfig.HAS_SCANNER && ticket != null) {
                val router = ticket.order.router?.trim()?.takeIf { it.isNotBlank() }
                Text(listOfNotNull("Jupiter quote", router).joinToString(" · "),
                    Modifier.padding(bottom = 8.dp), style = HudType.Label, color = TextSecondary)
            }
            QuoteAmounts(ticket, max)
            GlassDivider(Modifier.padding(vertical = 10.dp))
            QuoteDetail("Minimum received", ticket?.let { order ->
                order.minOutAmount?.let { orderAmountText(it, order.output) } ?: "Unavailable"
            })
            Spacer(Modifier.height(6.dp))
            val impact = ticket?.impactLevel.takeUnless { BuildConfig.HAS_SCANNER }
            val label = when (impact) {
                ImpactLevel.HIGH -> "High price impact"
                ImpactLevel.EXTREME -> "Extreme price impact"
                else -> "Price impact"
            }
            QuoteDetail(
                label, ticket?.let { it.order.priceImpact?.takeIf(Double::isFinite)?.let(::impactText) ?: "Unavailable" },
                when (impact) {
                    ImpactLevel.EXTREME -> Coral
                    ImpactLevel.HIGH -> Amber
                    else -> TextPrimary
                },
            )
        }
        if (ticket == null) {
            Text(
                "Getting a Jupiter quote…",
                Modifier.fillMaxWidth().background(TextSecondary.copy(alpha = 0.055f)).padding(horizontal = 14.dp, vertical = 10.dp),
                style = HudType.Value, color = TextSecondary,
            )
        } else {
            SpotComparison(spotCheck(ticket.order.fairPrice))
            if (ticket.pausedForImpact) {
                Column(Modifier.fillMaxWidth().background(Coral.copy(alpha = 0.10f)).padding(14.dp)) {
                    Text("Quote paused", style = HudType.BodyStrong, color = Coral)
                    Text(
                        "Jupiter reports ${impactText(ticket.order.priceImpact)} impact. No current CoinGecko price is available to check the quote.",
                        Modifier.padding(top = 4.dp), style = HudType.Body, color = TextPrimary,
                    )
                }
            }
        }
    }
}

/** Keep each amount intact. Switch to two full-width lines when a wide pair or larger text needs it. */
@Composable
private fun QuoteAmounts(ticket: SwapTicket?, max: Boolean) {
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            QuoteAmount(if (max) "You pay · MAX" else "You pay", ticket?.let { orderAmountText(it.inAmount, it.input) })
            ArrowGlyph(TextMuted, Modifier.size(width = 14.dp, height = 12.dp))
            QuoteAmount("You receive (est.)", ticket?.let { orderAmountText(it.outAmount, it.output) })
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val (pay, arrow, receive) = measurables.map { it.measure(Constraints(maxWidth = width)) }
        val gap = width - pay.width - receive.width
        if (gap >= arrow.width + 14.dp.roundToPx()) {
            val height = maxOf(pay.height, receive.height)
            layout(width, height) {
                pay.placeRelative(0, 0)
                arrow.placeRelative(pay.width + (gap - arrow.width) / 2, (height - arrow.height) / 2)
                receive.placeRelative(width - receive.width, 0)
            }
        } else {
            val y = pay.height + 10.dp.roundToPx()
            layout(width, y + receive.height) {
                pay.placeRelative(0, 0)
                receive.placeRelative(0, y)
            }
        }
    }
}

@Composable
private fun QuoteAmount(label: String, amount: String?) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = HudType.Label, color = TextSecondary)
        if (amount == null) {
            Skeleton(Modifier.size(width = 116.dp, height = 19.dp))
        } else BasicText(
            buildAnnotatedString {
                append(amount.substringBefore(' '))
                if (' ' in amount) withStyle(SpanStyle(color = TextSecondary, fontSize = 13.sp)) {
                    append(" " + amount.substringAfter(' '))
                }
            },
            style = HudType.Title.copy(color = TextPrimary, fontFeatureSettings = "tnum"),
            autoSize = OrderAmountSize,
        )
    }
}

/** Fit the digits before the symbol, keeping the exact amount readable at large font scales. */
private data object OrderAmountSize : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val digits = text.text.substringBefore(' ').length
        for (size in 16 downTo 14) {
            if (performLayout(constraints, text, size.sp).getLineEnd(0) >= digits) return size.sp
        }
        return HudType.Body.fontSize
    }
}

@Composable
internal fun QuoteDetail(label: String, value: String?, valueColor: Color = TextPrimary) {
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.padding(end = 12.dp), style = HudType.Value, color = TextSecondary)
        if (value == null) {
            Skeleton(Modifier.size(width = 72.dp, height = 12.dp))
        } else Text(value, style = HudType.ValueStrong, color = valueColor)
    }
}

@Composable
private fun SpotComparison(check: SpotCheck) {
    val neutral = !BuildConfig.HAS_SCANNER && check.subCent && !check.warning
    val value = if (neutral) "Under $0.01 apart" else check.value
    val color = when {
        !BuildConfig.HAS_SCANNER && check.warning -> Amber
        neutral -> TextSecondary
        check.position == SpotPosition.BELOW -> Coral
        check.warning -> Amber
        check.position == SpotPosition.ABOVE -> Color(0xFF7DDFB3)
        else -> TextSecondary
    }
    Column(
        Modifier.fillMaxWidth().background(color.copy(alpha = 0.055f))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = if (neutral) "$value at CoinGecko spot" else "Value received. ${check.text}" },
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(check.label, Modifier.padding(end = 10.dp), style = HudType.Value, color = TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!neutral && (check.position == SpotPosition.ABOVE || check.position == SpotPosition.BELOW)) {
                    ArrowGlyph(
                        color,
                        Modifier.size(12.dp, 10.dp).graphicsLayer {
                            rotationZ = if (check.position == SpotPosition.ABOVE) -45f else 45f
                        },
                        stroke = 1.6.dp,
                    )
                }
                Text(value, style = HudType.ValueStrong, color = color)
            }
        }
        check.usdSummary?.let { summary ->
            Text(summary, Modifier.padding(top = 4.dp), style = HudType.Caption, color = TextMuted)
        }
        if (check.warning) {
            Text("Review this quote.", Modifier.padding(top = 6.dp), style = HudType.ValueStrong, color = Amber)
        }
    }
}
