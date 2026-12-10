package trade.scouter.app.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import trade.scouter.app.data.FairPrice
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.PRESETS_USD
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.components.formatAmount
import trade.scouter.app.ui.components.formatUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.Numeric
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.Violet
import java.math.BigDecimal
import java.math.BigInteger
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Callbacks from the swap form. Seed Vault ones need the host activity, so the activity supplies them. */
class SwapActions(
    val onSide: (Side) -> Unit = {},
    val onQuoteAsset: (QuoteAsset) -> Unit = {},
    val onPreset: (BigDecimal) -> Unit = {},
    val onCustomText: (String) -> Unit = {},
    val onSubmitCustom: () -> Unit = {},
    val onRequote: () -> Unit = {},
    val onPaperFill: () -> Unit = {},
    val onSeedVault: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onCancelConfirm: () -> Unit = {},
    val onDismissReceipt: () -> Unit = {},
)

@Composable
fun SwapSection(state: SwapUiState, token: Asset?, walletAddress: String?, actions: SwapActions) {
    state.receipt?.let {
        ReceiptCard(it, actions.onDismissReceipt)
        return
    }
    GlassCard {
        SectionLabel("Trade")
        if (token == null) {
            Text("Trading needs the token's decimals, which aren't known yet.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            return@GlassCard
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Side.entries.forEach { side ->
                Chip(if (side == Side.BUY) "Buy" else "Sell", state.side == side, if (side == Side.BUY) Mint else Crimson) { actions.onSide(side) }
            }
            Text("with", Modifier.align(Alignment.CenterVertically).padding(horizontal = 4.dp), color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            QuoteAsset.entries.filter { it.mint != token.mint }.forEach { asset ->
                Chip(asset.asset.symbol, state.quoteAsset == asset) { actions.onQuoteAsset(asset) }
            }
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PRESETS_USD.forEach { usd ->
                Chip("$${usd.toPlainString()}", state.usd == usd && state.customText.isEmpty()) { actions.onPreset(usd) }
            }
        }
        OutlinedTextField(
            value = state.customText,
            onValueChange = actions.onCustomText,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            placeholder = { Text("Custom amount in USD") },
            prefix = { Text("$") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { actions.onSubmitCustom() }),
            trailingIcon = {
                if (state.customText.isNotBlank()) TextButton(onClick = actions.onSubmitCustom) { Text("Quote") }
            },
        )

        when {
            state.quoting -> Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Getting a quote…", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
            state.unavailable != null -> Message(state.unavailable, TextMuted)
            state.ticket != null -> QuoteDetails(state.ticket)
            state.usd == null -> Message("Pick an amount to get a quote.", TextMuted)
        }
        state.problem?.let { problem ->
            Message(problem.message, Amber)
            if (state.ticket == null && !state.quoting) {
                TextButton(onClick = actions.onRequote) { Text("Get a new quote") }
            }
        }
        // A cancel in the wallet is neutral: muted, and the quote above stays ready to sign again.
        state.walletNote?.let { Message(it.text, if (it.cancelled) TextMuted else Amber) }

        val ready = state.ticket != null && !state.filling && !state.quoting
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = actions.onPaperFill, enabled = ready, modifier = Modifier.weight(1f)) { Text("Paper fill") }
            OutlinedButton(onClick = actions.onSeedVault, enabled = ready && walletAddress != null, modifier = Modifier.weight(1f)) {
                Text("Sign with Seed Vault")
            }
        }
        if (state.filling) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Working…", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
        }
        Text(
            if (walletAddress == null) {
                "Paper fill records a simulated trade. Connect a wallet on Home to sign real swaps."
            } else {
                "Paper fill records a simulated trade. Seed Vault swaps real funds from ${walletAddress.shortAddress()}."
            },
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
    state.confirming?.let { ConfirmDialog(it, actions.onConfirm, actions.onCancelConfirm) }
}

@Composable
private fun Chip(label: String, selected: Boolean, accent: Color = Mint, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SurfaceRaised, selectedLabelColor = accent),
    )
}

@Composable
private fun Message(text: String, color: Color) {
    Text(text, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
private fun QuoteDetails(ticket: SwapTicket) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Line("You pay", amountText(ticket.inAmount, ticket.input))
        Line("You get", amountText(ticket.outAmount, ticket.output))
        Line("Price impact", ticket.order.priceImpact?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—")
        Line("Route", listOfNotNull(ticket.order.router, ticket.order.swapType).joinToString(" · ").ifEmpty { "—" })
        FairPriceLine(ticket.order.fairPrice)
    }
}

@Composable
private fun FairPriceLine(fair: FairPrice?) {
    val spread = fair?.spreadBps
    if (fair == null || spread == null) {
        Line("Scouter fair-price check", "Unavailable")
        return
    }
    val pct = spread / 100
    val text = when {
        fair.warning -> String.format(Locale.US, "%.2f%% worse than CoinGecko spot", pct)
        spread > 0 -> String.format(Locale.US, "%.2f%% under spot · OK", pct)
        else -> String.format(Locale.US, "%.2f%% better than spot", -pct)
    }
    Line(fair.label, text, if (fair.warning) Amber else Mint)
    if (fair.warning) {
        Text(
            "This quote is well below the CoinGecko price. Thin liquidity or a bad route.",
            style = MaterialTheme.typography.labelSmall,
            color = Amber,
        )
    }
    CoinGeckoAttribution()
}

@Composable
private fun Line(label: String, value: String, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        Text(value, style = Numeric.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), color = color)
    }
}

/** Exact amounts of the order the wallet will sign, before anything leaves the app. */
@Composable
private fun ConfirmDialog(ticket: SwapTicket, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Confirm swap") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Line("You pay", amountText(ticket.inAmount, ticket.input))
                Line("You get about", amountText(ticket.outAmount, ticket.output))
                Line("At least", amountText(ticket.minOutAmount, ticket.output))
                Line("Route", ticket.order.router ?: "—")
                Text(
                    "Your wallet will ask you to approve. This uses real funds.",
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                )
            }
        },
        confirmButton = { Button(onClick = onConfirm) { Text("Sign with Seed Vault") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun ReceiptCard(receipt: SwapReceipt, onDone: () -> Unit) {
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Receipt", Modifier.weight(1f))
            Badge(if (receipt.paper) "Paper fill" else "On chain", if (receipt.paper) Violet else Mint)
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Line("Paid", amountText(receipt.inAmount.toBigIntegerOrNull(), receipt.input))
            Line("Got", amountText(receipt.outAmount.toBigIntegerOrNull(), receipt.output))
            Line("Price", formatUsd(receipt.fillPriceUsd) + " / ${receipt.token.symbol}")
            Line("Time", DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(receipt.timeMillis)))
            receipt.signature?.let { Line("Signature", it.shortAddress()) }
        }
        Text(
            if (receipt.paper) "Simulated at the live quote. No funds moved." else "Swap landed.",
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (receipt.paper) TextMuted else Mint,
        )
        CoinGeckoAttribution(Modifier.padding(top = 4.dp))
        OutlinedButton(onClick = onDone, modifier = Modifier.padding(top = 12.dp)) { Text("New trade") }
    }
}

private fun amountText(amount: BigInteger?, asset: Asset): String =
    if (amount == null) "—" else "${formatAmount(amount.toUiAmount(asset.decimals))} ${asset.symbol}"
