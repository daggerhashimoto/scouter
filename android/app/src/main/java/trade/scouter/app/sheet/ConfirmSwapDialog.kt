package trade.scouter.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.ui.components.FingerprintGlyph
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassSurface
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.tone
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Surface
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.wallet.LocalWalletKind

/** Review the wallet's prepared order. Only the matching token's risk information comes from the sheet. */
@Composable
internal fun ConfirmSwapDialog(ticket: SwapTicket, intel: IntelState, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val token = intel.takeIf { it.mint == ticket.token.mint }
    val badge = token?.let(::statusBadge)
    val tone = badge?.tone() ?: GlassTone.Neutral
    val accent = swapActionAccent(badge)
    val shape = RoundedCornerShape(26.dp)
    Dialog(onDismissRequest = onCancel) {
        GlassSurface(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().background(Surface, shape),
            shape = shape,
            tone = tone,
            outer = false,
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
            ) {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Confirm swap", Modifier.padding(end = 8.dp).semantics { heading() }, style = HudType.Title, color = TextPrimary)
                    TagBadge("Mainnet", Amber)
                }
                Spacer(Modifier.height(16.dp))
                Column(
                    Modifier.fillMaxWidth().glassInset(RoundedCornerShape(16.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SwapAmount("You pay", orderAmountText(ticket.inAmount, ticket.input))
                    GlassDivider()
                    SwapAmount("You receive (estimated)", orderAmountText(ticket.outAmount, ticket.output))
                }
                Spacer(Modifier.height(14.dp))
                OrderDetail("Minimum received", orderAmountText(ticket.minOutAmount, ticket.output))
                Spacer(Modifier.height(8.dp))
                OrderDetail("Route", ticket.order.router?.takeIf { it.isNotBlank() } ?: "—")
                if (tone == GlassTone.Danger || tone == GlassTone.Caution) {
                    Spacer(Modifier.height(12.dp))
                    ReasonLine(listOfNotNull(badge?.label, token?.let(::reasonLine)).joinToString(" · "), accent)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = TextPrimary, fontWeight = HudType.BodyStrong.fontWeight)) {
                            append("This swap uses real funds. ")
                        }
                        append("Your wallet will ask you to approve it.")
                    },
                    style = HudType.Body,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryCta(
                    text = LocalWalletKind.current.signWith,
                    onClick = onConfirm,
                    accent = accent,
                    leading = { FingerprintGlyph(accent, Modifier.size(22.dp).clearAndSetSemantics {}) },
                )
                QuietAction("Cancel", onCancel, Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp), color = TextSecondary)
            }
        }
    }
}

@Composable
private fun SwapAmount(label: String, amount: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = HudType.Label, color = TextSecondary)
        BasicText(amount, style = HudType.Title.copy(color = TextPrimary, fontFeatureSettings = "tnum"), autoSize = OrderAmountSize)
    }
}

/** Allow the symbol to wrap. Fit the number first, without ever clipping digits on very narrow screens. */
private data object OrderAmountSize : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val digits = text.text.substringBefore(' ').length
        for (size in HudType.Title.fontSize.value.toInt() downTo HudType.Body.fontSize.value.toInt()) {
            if (performLayout(constraints, text, size.sp).getLineEnd(0) >= digits) return size.sp
        }
        return HudType.Body.fontSize
    }
}

/** Move a long amount onto its own line before breaking the number. */
@Composable
private fun OrderDetail(label: String, value: String) {
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.padding(end = 12.dp), style = HudType.Value, color = TextSecondary)
        Text(value, style = HudType.ValueStrong, color = TextPrimary)
    }
}
