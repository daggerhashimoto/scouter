package trade.scouter.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.ScouterCheck
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verdict
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.components.ageHours
import trade.scouter.app.ui.components.formatAge
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.formatPercent
import trade.scouter.app.ui.components.formatUsd
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.Mono
import trade.scouter.app.ui.theme.Numeric
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary

/** Callbacks from the intel half of the sheet. */
class IntelActions(
    val onPick: (Candidate) -> Unit = {},
    val onShowPicker: () -> Unit = {},
    val onTimeframe: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (Detected) -> Unit = {},
    val onSearch: (String) -> Unit = {},
)

/** Sheet body: header, then picker or intel (chart, Scouter check, safety grid), then the swap form. */
@Composable
fun SheetContent(
    request: SheetRequest,
    intel: IntelState,
    actions: IntelActions,
    swapSection: @Composable () -> Unit,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (request.token == null) {
            when {
                request.readClipboard -> Loading("Checking your clipboard…")
                request.source == SheetRequest.SOURCE_CLIPBOARD -> ClipboardSearch(actions.onSearch)
                else -> {
                    Text("Nothing to scout", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "No \$TICKER or mint address found. Share a message that contains one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                }
            }
            return@Column
        }
        Header(request, intel, actions)
        when {
            intel.resolving -> Loading("Finding ${queryLabel(request.token)}…")
            intel.picking && intel.resolve != null -> CandidatePicker(intel.resolve, actions.onPick)
            intel.hud == null && intel.loading -> Loading("Loading market data…")
            intel.error != null && intel.hud == null -> ErrorCard(intel.error, actions.onRetry)
            intel.hud != null -> {
                if (intel.isCopycat) CopycatBanner(intel, actions.onOpen)
                if (intel.error != null) ErrorCard(intel.error, actions.onRetry)
                MarketCard(intel.hud, intel.timeframe, intel.loading, actions.onTimeframe)
                intel.hud.scouterCheck?.let { VerdictCard(it) }
                SafetyGrid(intel.hud)
                swapSection()
            }
        }
    }
}

/** Clipboard mode found nothing: say how the pill works, and offer a search box. */
@Composable
private fun ClipboardSearch(onSearch: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val submit = { if (input.isNotBlank()) onSearch(input) }
    Text("Scout a token", style = MaterialTheme.typography.titleLarge)
    Text(
        "Copy a contract address or \$TICKER, then tap the pill.",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
    )
    OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("\$TICKER or mint address") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
    )
    Button(onClick = submit, enabled = input.isNotBlank()) { Text("Scout") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(request: SheetRequest, intel: IntelState, actions: IntelActions) {
    val hud = intel.hud
    val symbol = displaySymbol(hud?.symbol ?: intel.selected?.symbol)
    val name = hud?.name ?: intel.selected?.name
    val image = hud?.image ?: intel.selected?.icon
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (image != null) {
            AsyncImage(
                model = image,
                contentDescription = null,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(SurfaceRaised),
            )
        } else {
            Box(Modifier.size(44.dp).clip(CircleShape).background(SurfaceRaised))
        }
        Column(Modifier.weight(1f)) {
            Text(
                symbol?.let { "$$it" } ?: queryLabel(request.token),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(name, "via ${sourceLabel(request.source)}").joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (hud != null) {
            Column(horizontalAlignment = Alignment.End) {
                Text(formatUsd(hud.priceUsd), style = Numeric)
                Text(formatPercent(hud.change.h24), style = Numeric.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), color = changeColor(hud.change.h24))
            }
        }
    }
    val resolve = intel.resolve
    if (intel.mint != null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            intel.selected?.let { VerificationChip(it.scouterCheck) }
            if (resolve != null && resolve.clonesFiltered > 0) Badge("${resolve.clonesFiltered} clones filtered", Amber)
            if (hud?.stale == true) Badge("cached", TextMuted)
            if (resolve != null && resolve.candidates.size > 1 && !intel.picking && request.token is Detected.Cashtag) {
                Badge("Other matches", TextPrimary, onClick = actions.onShowPicker)
            }
        }
    }
    intel.mint?.let { Text(it, style = Mono, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun VerificationChip(check: Verification) = when (check) {
    Verification.VERIFIED -> Badge("Verified", Mint)
    Verification.UNVERIFIED -> Badge("Unverified", Amber)
    Verification.COPYCAT -> Badge("Copycat", Crimson)
}

@Composable
fun Badge(text: String, color: Color, onClick: (() -> Unit)? = null) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}

@Composable
private fun Loading(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    GlassCard {
        Text(message, style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
    }
}

@Composable
private fun CandidatePicker(resolve: ResolveResponse, onPick: (Candidate) -> Unit) {
    var showClones by remember { mutableStateOf(false) }
    val (clones, others) = resolve.candidates.partition { it.scouterCheck == Verification.COPYCAT }
    GlassCard {
        SectionLabel("Pick a token")
        if (resolve.candidates.isEmpty()) {
            Text("No matches.", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        Column(Modifier.padding(top = 8.dp)) {
            others.forEach { CandidateRow(it, onPick) }
            if (clones.isNotEmpty()) {
                TextButton(onClick = { showClones = !showClones }) {
                    Text(if (showClones) "Hide clones" else "${resolve.clonesFiltered} clones filtered · show")
                }
                if (showClones) clones.forEach { CandidateRow(it, onPick) }
            }
        }
        if (resolve.partial) {
            Text("Jupiter is unavailable; showing Scouter's built-in list.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
        CoinGeckoAttribution(Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun CandidateRow(candidate: Candidate, onPick: (Candidate) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onPick(candidate) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(candidate.icon, null, Modifier.size(28.dp).clip(CircleShape).background(SurfaceRaised))
        Column(Modifier.weight(1f)) {
            Text(
                "${displaySymbol(candidate.symbol) ?: "?"} · ${candidate.name}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${candidate.mint.shortAddress()} · liq ${formatCompactUsd(candidate.liquidityUsd)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
        VerificationChip(candidate.scouterCheck)
    }
}

@Composable
private fun CopycatBanner(intel: IntelState, onOpen: (Detected) -> Unit) {
    val symbol = displaySymbol(intel.hud?.symbol ?: intel.selected?.symbol) ?: return
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Crimson.copy(alpha = 0.12f))
            .padding(12.dp),
    ) {
        Text("Copycat token", style = MaterialTheme.typography.titleMedium, color = Crimson)
        Text(
            "Uses the \$$symbol ticker but isn't the verified \$$symbol. Check the mint before you trade.",
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = { onOpen(Detected.Cashtag(symbol)) }) { Text("Open the verified \$$symbol") }
    }
}

@Composable
private fun MarketCard(hud: TokenHud, timeframe: String, loading: Boolean, onTimeframe: (String) -> Unit) {
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Market", Modifier.weight(1f))
            if (loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SheetViewModel.TIMEFRAMES.forEach { tf ->
                FilterChip(
                    selected = tf == timeframe,
                    onClick = { onTimeframe(tf) },
                    label = { Text(tf) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SurfaceRaised, selectedLabelColor = Mint),
                )
            }
        }
        OhlcvChart(hud.candleList, Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("Top pool liq.", formatCompactUsd(hud.liquidityUsd))
            Stat("Vol 24h", formatCompactUsd(hud.volume24hUsd))
            if (hud.marketCapUsd != null) Stat("Mcap", formatCompactUsd(hud.marketCapUsd))
            Stat("FDV", formatCompactUsd(hud.fdvUsd))
        }
        CoinGeckoAttribution(Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = Numeric.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize))
    }
}

@Composable
fun VerdictCard(check: ScouterCheck) {
    val color = verdictColor(check.verdict)
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Always "Scouter check": it is Scouter's own read, not an audit.
            SectionLabel("Scouter check", Modifier.weight(1f))
            Badge(check.verdict.name, color)
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            check.reasons.forEach { reason ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", color = TextMuted)
                    Text(reason, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text(
            "Scouter's read of CoinGecko and Jupiter data. Do your own research.",
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun SafetyGrid(hud: TokenHud) {
    val cells = buildList {
        add(authorityCell("Mint authority", hud.mintAuthority, hud.isTrusted))
        add(authorityCell("Freeze authority", hud.freezeAuthority, hud.isTrusted))
        val liq = hud.liquidityUsd
        add(SafetyCell("Top pool liquidity", formatCompactUsd(liq), when { liq == null -> TextMuted; liq < 10_000 -> Crimson; liq < 100_000 -> Amber; else -> Mint }))
        val pool = hud.topPool
        val hours = ageHours(pool?.createdAt)
        add(SafetyCell("Pool age", formatAge(pool?.createdAt) ?: if (pool == null) "No pool" else "—", when { pool == null -> Crimson; hours == null -> TextMuted; hours < 24 -> Amber; else -> Mint }))
        hud.holders?.top10Pct?.let { add(SafetyCell("Top 10 holders", formatPercent(it, signed = false), if (it > 50) Amber else Mint)) }
        hud.holders?.count?.let { add(SafetyCell("Holders", String.format(java.util.Locale.US, "%,d", it), TextPrimary)) }
    }
    GlassCard {
        SectionLabel("Safety")
        cells.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { cell ->
                    Column(Modifier.weight(1f)) {
                        Text(cell.label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(cell.value, style = Numeric.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), color = cell.color)
                    }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
        hud.topPool?.let { pool ->
            Text(
                listOfNotNull(pool.name, pool.dex).joinToString(" · "),
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
        CoinGeckoAttribution(Modifier.padding(top = 8.dp))
    }
}

private data class SafetyCell(val label: String, val value: String, val color: Color)

/** Active authority is a red flag only on untrusted tokens; stablecoins and xStocks keep theirs. */
private fun authorityCell(label: String, active: Boolean?, trusted: Boolean) = when (active) {
    null -> SafetyCell(label, "Unknown", TextMuted)
    false -> SafetyCell(label, "Revoked", Mint)
    true -> if (trusted) SafetyCell(label, "Active (issuer)", TextPrimary) else SafetyCell(label, "Active", Crimson)
}

fun verdictColor(verdict: Verdict): Color = when (verdict) {
    Verdict.SAFE -> Mint
    Verdict.CAUTION -> Amber
    Verdict.DANGER -> Crimson
}

fun changeColor(change: Double?): Color = when {
    change == null -> TextMuted
    change >= 0 -> Mint
    else -> Crimson
}

private fun queryLabel(token: Detected?): String = when (token) {
    is Detected.Cashtag -> "$" + token.symbol
    is Detected.Mint -> token.address.shortAddress()
    null -> ""
}

private fun sourceLabel(source: String) = when (source) {
    "org.telegram.messenger", "org.telegram.messenger.web" -> "Telegram"
    "com.twitter.android" -> "X"
    SheetRequest.SOURCE_SANDBOX -> "Sandbox"
    SheetRequest.SOURCE_SHARE -> "Share sheet"
    SheetRequest.SOURCE_SEARCH -> "Search"
    SheetRequest.SOURCE_CLIPBOARD -> "Clipboard"
    SheetRequest.SOURCE_SPOTTED -> "Spotted"
    else -> source
}

@Preview
@Composable
private fun VerdictCardPreview() {
    ScouterTheme {
        VerdictCard(ScouterCheck(Verdict.DANGER, listOf("Very thin liquidity: \$16 in the top pool", "Not verified on Jupiter")))
    }
}
