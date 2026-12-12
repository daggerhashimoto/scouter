package trade.scouter.app.sheet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.FairPrice
import trade.scouter.app.data.TokenHud
import trade.scouter.app.scanner.Detected
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.PRESETS_USD
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.SOL_FEE_RESERVE_LAMPORTS
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.swap.planSwap
import trade.scouter.app.swap.spendAsset
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.DisclosureGlyph
import trade.scouter.app.ui.components.FingerprintGlyph
import trade.scouter.app.wallet.LocalWalletKind
import trade.scouter.app.wallet.WalletKind
import trade.scouter.app.ui.components.GlassChip
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.HoldToConfirm
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.ScouterLogo
import trade.scouter.app.ui.components.Segmented
import trade.scouter.app.ui.components.Skeleton
import trade.scouter.app.ui.components.StatusBadge
import trade.scouter.app.ui.components.TextTabs
import trade.scouter.app.ui.components.ageHours
import trade.scouter.app.ui.components.formatAge
import trade.scouter.app.ui.components.formatAmount
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.home.walletDisplayName
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.Surface
import trade.scouter.app.ui.theme.TextFaint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import java.math.BigDecimal
import java.math.BigInteger
import java.util.Locale

/** Callbacks from the intel half of the sheet. */
class IntelActions(
    val onPick: (Candidate) -> Unit = {},
    val onShowPicker: () -> Unit = {},
    val onTimeframe: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (Detected) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onBack: () -> Unit = {},
    val onPickRow: (Detected) -> Unit = {},
)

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
    val onMax: () -> Unit = {},
    /** Renders the receipt image and opens the share sheet. */
    val onShare: (SwapReceipt) -> Unit = {},
    /** The receipt's primary button: closes the sheet (back to the app underneath, or Done). */
    val onExit: () -> Unit = {},
    /** Opens a transaction signature on Solscan. */
    val onSolscan: (String) -> Unit = {},
)

/**
 * The trade sheet (ref 8): pair title, chart card, amount chips, one quote strip and the Seed
 * Vault CTA above the fold; everything else in a collapsed Details section. Scrolls as a fallback.
 * [dragHandle] goes on the handle area so a downward drag there dismisses the sheet.
 */
@Composable
fun TradeSheetContent(
    request: SheetRequest,
    intel: IntelState,
    list: TokenListState,
    swap: SwapUiState,
    walletAddress: String?,
    intelActions: IntelActions,
    swapActions: SwapActions,
    dragHandle: Modifier,
    bag: WalletBag? = null,
    exit: ReceiptExit = ReceiptExit.DONE,
    initialDetails: Boolean = false,
    walletSkrDomain: String? = null,
) {
    val reducedMotion = rememberReducedMotion()
    // The sheet is bottom-anchored: animating its height moves its top edge smoothly instead of jumping.
    Column(Modifier.fillMaxWidth().then(if (reducedMotion) Modifier else Modifier.animateContentSize(tween(280, easing = Emphasized)))) {
        // Pinned above the scroll area, so the sheet can still be dragged down after scrolling.
        Column(dragHandle.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(width = 36.dp, height = 4.dp).background(Color.White.copy(alpha = 0.18f), CircleShape))
            Spacer(Modifier.height(10.dp))
            ScouterLogo(Modifier.height(16.dp))
        }
        TradeSheetBody(request, intel, list, swap, walletAddress, walletSkrDomain, intelActions, swapActions, bag, exit, initialDetails)
    }
}

@Composable
private fun TradeSheetBody(
    request: SheetRequest,
    intel: IntelState,
    list: TokenListState,
    swap: SwapUiState,
    walletAddress: String?,
    walletSkrDomain: String?,
    intelActions: IntelActions,
    swapActions: SwapActions,
    bag: WalletBag?,
    exit: ReceiptExit,
    initialDetails: Boolean,
) {
    val reducedMotion = rememberReducedMotion()
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 20.dp),
    ) {
        val hudActions = HudActions(
            onPickRow = intelActions.onPickRow,
            onPickCandidate = intelActions.onPick,
            onRetry = intelActions.onRetry,
            onSearch = intelActions.onSearch,
            onBack = intelActions.onBack,
        )
        val loading = request.token != null && intel.hud == null && !intel.picking && intel.error == null &&
            (intel.resolving || intel.loading)
        val phase = when {
            request.token == null || intel.picking || (intel.hud == null && !loading) -> SheetPhase.STATES
            intel.hud == null -> SheetPhase.SKELETON
            else -> SheetPhase.TRADE
        }
        // Opened straight into the sheet (search, Spotted): a trade-shaped skeleton cross-fades to the form.
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(200, delayMillis = 60)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false) { _, _ -> tween(260, easing = Emphasized) }
                }
            },
            label = "sheet",
        ) { shown ->
            Column(Modifier.fillMaxWidth()) {
                when (shown) {
                    // Not ready to trade: the same states the HUD shows, at sheet width.
                    SheetPhase.STATES -> Column(Modifier.padding(bottom = 16.dp)) { HudStates(request, intel, list, hudActions) }
                    SheetPhase.SKELETON -> TradeSkeleton(queryLabel(request.token))
                    SheetPhase.TRADE -> intel.hud?.let { Trade(request, intel, it, swap, walletAddress, walletSkrDomain, intelActions, swapActions, bag, exit, initialDetails) }
                }
            }
        }
    }
    swap.confirming?.let { ConfirmDialog(it, swapActions.onConfirm, swapActions.onCancelConfirm) }
}

@Composable
private fun ColumnScope.Trade(
    request: SheetRequest,
    intel: IntelState,
    hud: TokenHud,
    swap: SwapUiState,
    walletAddress: String?,
    walletSkrDomain: String?,
    intelActions: IntelActions,
    swapActions: SwapActions,
    bag: WalletBag?,
    exit: ReceiptExit,
    initialDetails: Boolean,
) {
    val token = intel.asset
    val badge = statusBadge(intel)
    val symbol = displaySymbol(hud.symbol ?: intel.selected?.symbol)
    val pay = if (token != null && token.mint == swap.quoteAsset.mint) QuoteAsset.entries.first { it.mint != token.mint } else swap.quoteAsset

    TokenHeader(
        symbol = symbol,
        name = null,
        image = intel.selected?.icon ?: hud.image,
        badge = badge,
        xStock = showsXStockTag(intel),
        onBack = intelActions.onBack.takeIf { request.tokens.size > 1 },
        pairQuote = pay.asset.symbol,
    )
    Spacer(Modifier.height(6.dp))
    SubLine(hud, swap.ticket?.order?.fairPrice)
    Spacer(Modifier.height(14.dp))

    // Chart card
    Column(Modifier.fillMaxWidth().glassInset(RoundedCornerShape(16.dp)).padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextTabs(Timeframes.tabs(hud.timeframes), intel.timeframe, intelActions.onTimeframe, Modifier.weight(1f), label = Timeframes::label)
            if (intel.loading) Skeleton(Modifier.size(width = 28.dp, height = 6.dp), CircleShape)
            if (hud.stale) Text("cached", Modifier.padding(start = 8.dp), style = HudType.Caption, color = TextMuted)
        }
        OhlcvChart(hud.candleList, Modifier.padding(start = 6.dp, top = 6.dp), height = 132.dp)
    }
    intel.error?.let { error ->
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(error, Modifier.weight(1f), style = HudType.Caption, color = Amber, maxLines = 2)
            QuietAction("Retry", intelActions.onRetry, color = Mint)
        }
    }
    Spacer(Modifier.height(12.dp))

    // The form keeps the last state it had, so it doesn't blank out while the receipt replaces it.
    val lastForm = remember { arrayOfNulls<SwapUiState>(1) }
    if (swap.receipt == null) lastForm[0] = swap
    val reducedMotion = rememberReducedMotion()
    // The CTA area becomes the result: the form fades out, the receipt scales in, the height follows.
    AnimatedContent(
        targetState = swap.receipt,
        contentKey = { it?.id },
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn(tween(220, delayMillis = 70)) + scaleIn(tween(320, easing = EmphasizedDecelerate), initialScale = 0.94f)) togetherWith
                    fadeOut(tween(130)) using SizeTransform(clip = false) { _, _ -> tween(300, easing = Emphasized) }
            }
        },
        label = "receipt",
    ) { receipt ->
        Column(Modifier.fillMaxWidth()) {
            if (receipt != null) {
                SuccessReceipt(receipt, exit, swapActions)
                Spacer(Modifier.height(12.dp))
            } else if (token == null) {
                Text(
                    "Trading needs the token's decimals, which aren't known yet.",
                    Modifier.fillMaxWidth().glassInset().padding(14.dp),
                    style = HudType.Body,
                    color = TextMuted,
                )
                Spacer(Modifier.height(12.dp))
            } else {
                TradeForm(request, intel, hud, lastForm[0] ?: swap, walletAddress, walletSkrDomain, intelActions, swapActions, bag, token, pay, badge, symbol, initialDetails)
            }
        }
    }
    Footer(request)
}

@Composable
private fun TradeForm(
    request: SheetRequest,
    intel: IntelState,
    hud: TokenHud,
    swap: SwapUiState,
    walletAddress: String?,
    walletSkrDomain: String?,
    intelActions: IntelActions,
    swapActions: SwapActions,
    bag: WalletBag?,
    token: Asset,
    pay: QuoteAsset,
    badge: BadgeKind?,
    symbol: String?,
    initialDetails: Boolean,
) {
    // Side and pay-with
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Segmented(
            Side.entries,
            swap.side,
            label = { if (it == Side.BUY) "Buy" else "Sell" },
            onSelect = swapActions.onSide,
            accent = { if (it == Side.BUY) Mint else Crimson },
        )
        Spacer(Modifier.weight(1f))
        Text(if (swap.side == Side.BUY) "with" else "for", Modifier.padding(end = 8.dp), style = HudType.Label, color = TextMuted)
        Segmented(
            QuoteAsset.entries.filter { it.mint != token.mint },
            pay,
            label = { it.asset.symbol },
            onSelect = swapActions.onQuoteAsset,
        )
    }
    Spacer(Modifier.height(10.dp))

    // Amount chips
    var customOpen by rememberSaveable { mutableStateOf(false) }
    val custom = customOpen || swap.customText.isNotEmpty()
    // MAX only with a connected wallet and a known balance to spend (see maxSpend).
    if (maxSpend(walletAddress, bag, swap.side, token, pay) != null) {
        MaxChipRow(
            swap = swap,
            custom = custom,
            onPreset = { usd ->
                customOpen = false
                swapActions.onPreset(usd)
            },
            onCustom = { customOpen = true },
            onMax = {
                customOpen = false
                swapActions.onMax()
            },
        )
    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PRESETS_USD.forEach { usd ->
            GlassChip(
                "$${usd.toPlainString()}",
                selected = !custom && swap.usd == usd,
                onClick = {
                    customOpen = false
                    swapActions.onPreset(usd)
                },
                modifier = Modifier.weight(1f),
            )
        }
        GlassChip(
            if (custom && swap.usd != null && swap.customText.isNotEmpty()) "$${swap.usd.toPlainString()}" else "Custom",
            selected = custom,
            onClick = { customOpen = true },
            modifier = Modifier.weight(1.25f),
        )
    }
    if (custom) {
        Spacer(Modifier.height(8.dp))
        CustomAmount(swap.customText, swapActions)
    }
    Spacer(Modifier.height(10.dp))

    QuoteStrip(swap, pay)
    if (swap.max && spendAsset(swap.side, token, pay).mint == SOL_MINT) {
        Note("MAX keeps ${SOL_FEE_RESERVE_LAMPORTS.toUiAmount(9).toPlainString()} SOL for network fees and account rent.", TextMuted)
    }
    Notes(swap, swapActions)

    // No dead end: a connected wallet that can't cover this says so, with a one-tap way out.
    val spendUnits = if (swap.max) null else swap.ticket?.inAmount ?: swap.usd?.let { usd ->
        planSwap(swap.side, token, intel.priceUsd, pay, swap.quotePrices[pay.mint], usd)?.amount
    }
    val shortfall = swapShortfall(walletAddress != null, bag, swap.side, token, pay, spendUnits, swap.usd, swap.quotePrices, intel.priceUsd)
    shortfall?.let { ShortfallLine(it, swapActions) }

    reasonLine(intel)?.let { reason ->
        Spacer(Modifier.height(10.dp))
        RiskBanner(badge, reason, intel, symbol, intelActions.onOpen)
    }
    Spacer(Modifier.height(12.dp))

    val ready = swap.ticket != null && !swap.filling && !swap.quoting
    // A risky token keeps the action, but never in the inviting mint.
    val ctaAccent = when (badge) {
        BadgeKind.DANGER, BadgeKind.COPYCAT_DANGER -> Crimson
        BadgeKind.COPYCAT, BadgeKind.CAUTION -> Amber
        else -> Mint
    }
    val canSign = ready && walletAddress != null && shortfall == null
    val walletKind = LocalWalletKind.current
    val ctaLabel = when {
        swap.filling -> "Working…"
        shortfall != null -> "${walletKind.action} · Not enough ${shortfall.spend.symbol}"
        requiresHold(badge) -> "Hold to swap anyway"
        else -> ctaText(swap, token, pay, walletKind)
    }
    if (requiresHold(badge) && shortfall == null && !swap.filling) {
        // A real swap of a DANGER or COPYCAT token takes a deliberate hold, not a tap.
        HoldToConfirm(
            text = ctaLabel,
            onConfirmed = swapActions.onSeedVault,
            enabled = canSign,
            accent = ctaAccent,
            leading = { FingerprintGlyph(ctaAccent, Modifier.size(22.dp)) },
        )
    } else {
        PrimaryCta(
            text = ctaLabel,
            onClick = swapActions.onSeedVault,
            enabled = canSign,
            accent = ctaAccent,
            leading = { FingerprintGlyph(ctaAccent, Modifier.size(22.dp)) },
        )
    }
    var details by rememberSaveable { mutableStateOf(initialDetails) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // Paper fill stays available whatever the wallet holds.
        QuietAction("Paper fill", swapActions.onPaperFill, enabled = ready, color = TextSecondary, modifier = Modifier.padding(start = 0.dp))
        if (walletAddress == null) {
            Text("· no wallet connected", style = HudType.Caption, color = TextFaint, maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        QuietAction("Details", { details = !details }, color = TextSecondary) {
            DisclosureGlyph(TextSecondary, up = details, modifier = Modifier.size(width = 10.dp, height = 8.dp))
        }
    }
    AnimatedVisibility(details, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Details(request, intel, hud, walletAddress, walletSkrDomain, intelActions)
    }
    Spacer(Modifier.height(6.dp))
}

/** "Not enough SOL" with its one-tap fix: pay with the other asset, or spend the max. */
@Composable
private fun ShortfallLine(shortfall: Shortfall, actions: SwapActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Note("Not enough ${shortfall.spend.symbol} in your wallet for this. Paper fill still works.", Amber)
        }
        when (val fix = shortfall.fix) {
            is ShortfallFix.PayWith -> QuietAction("Pay with ${fix.asset.asset.symbol}", { actions.onQuoteAsset(fix.asset) }, color = Mint, modifier = Modifier.padding(top = 6.dp))
            is ShortfallFix.UseMax -> QuietAction(
                listOfNotNull("Use max", fix.usd?.let { "$" + it.toPlainString() }, fix.payWith?.asset?.symbol).joinToString(" "),
                {
                    fix.payWith?.let(actions.onQuoteAsset)
                    actions.onMax()
                },
                color = Mint,
                modifier = Modifier.padding(top = 6.dp),
            )
            null -> Unit
        }
    }
}

private enum class SheetPhase { STATES, SKELETON, TRADE }

/**
 * The trade sheet while its token loads (opened straight into the sheet): the form's layout in
 * skeleton, measured from the same components, so the cross-fade to the real form doesn't jump.
 */
@Composable
private fun ColumnScope.TradeSkeleton(title: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Skeleton(Modifier.size(26.dp), CircleShape)
        Spacer(Modifier.width(8.dp))
        Text(title, Modifier.weight(1f), style = HudType.Title, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Placeholder { StatusBadge(BadgeKind.VERIFIED) }
    }
    Spacer(Modifier.height(6.dp))
    Placeholder(Modifier.width(180.dp)) { Text("$0.00", style = HudType.Label.copy(fontSize = HudType.Value.fontSize), maxLines = 1) }
    Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth().glassInset(RoundedCornerShape(16.dp)).padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 12.dp)) {
        TextTabs(Timeframes.DEFAULT, "", {}, label = Timeframes::label)
        Skeleton(Modifier.padding(start = 6.dp, top = 6.dp).fillMaxWidth().height(132.dp), RoundedCornerShape(10.dp))
    }
    Spacer(Modifier.height(12.dp))
    Placeholder(Modifier.fillMaxWidth(), CircleShape) { Segmented(listOf("Buy"), "Buy", { it }, {}) }
    Spacer(Modifier.height(10.dp))
    Placeholder(Modifier.fillMaxWidth(), CircleShape) { GlassChip("$1", selected = false, onClick = {}) }
    Spacer(Modifier.height(10.dp))
    Skeleton(Modifier.fillMaxWidth().height(44.dp), RoundedCornerShape(12.dp))
    Spacer(Modifier.height(12.dp))
    Skeleton(Modifier.fillMaxWidth().height(54.dp), RoundedCornerShape(16.dp))
    Placeholder(Modifier.padding(top = 4.dp)) { QuietAction("Paper fill", {}) }
    Spacer(Modifier.height(6.dp))
    CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 14.dp))
}

@Composable
private fun ColumnScope.Footer(request: SheetRequest) {
    CoinGeckoAttribution(
        Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 14.dp),
        suffix = sourceAppName(request.source)?.let { "Never leave $it" },
    )
}

/** "$0.0₅1872 · −1.69% 24h", then the fair-price spread once a quote exists. */
@Composable
private fun SubLine(hud: TokenHud, fair: FairPrice?) {
    val change = hud.change.h24
    val spread = fair?.spreadBps
    val line = buildAnnotatedString {
        withStyle(SpanStyle(color = TextSecondary)) { append(hudPriceText(hud.priceUsd)) }
        append("  ")
        withStyle(SpanStyle(color = changeColor(change))) { append(signedPercent(change)) }
        withStyle(SpanStyle(color = TextMuted)) { append(" 24h") }
        if (spread != null) {
            withStyle(SpanStyle(color = TextMuted)) { append("  ·  CoinGecko spread ") }
            withStyle(SpanStyle(color = if (fair.warning) Amber else Mint)) { append(String.format(Locale.US, "%+.2f%%", spread / 100).replace('-', '\u2212')) }
        }
    }
    Text(
        line,
        Modifier.spokenPrices(line),
        style = HudType.Label.copy(fontSize = HudType.Value.fontSize),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun CustomAmount(text: String, actions: SwapActions) {
    Row(
        Modifier.fillMaxWidth().glassInset(CircleShape).padding(start = 16.dp, end = 5.dp).height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$", style = HudType.ValueStrong, color = TextMuted)
        Spacer(Modifier.width(4.dp))
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) Text("Amount in USD", style = HudType.Value, color = TextFaint)
            BasicTextField(
                value = text,
                onValueChange = actions.onCustomText,
                singleLine = true,
                textStyle = HudType.Value.copy(color = TextPrimary),
                cursorBrush = SolidColor(Mint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { actions.onSubmitCustom() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        GlassChip("Quote", selected = text.isNotBlank(), onClick = actions.onSubmitCustom, modifier = Modifier.height(34.dp))
    }
}

/**
 * The amount chips with MAX at the end (ref 8). Each chip gets its natural width plus an even
 * share of what's left, so "Custom" and "MAX" never clip where the row fits (any phone from about
 * 340 dp). On a narrower screen the gaps tighten first, then every chip gives up the same width.
 */
@Composable
private fun MaxChipRow(swap: SwapUiState, custom: Boolean, onPreset: (BigDecimal) -> Unit, onCustom: () -> Unit, onMax: () -> Unit) {
    Layout(
        content = {
            PRESETS_USD.forEach { usd ->
                GlassChip("$${usd.toPlainString()}", selected = !custom && !swap.max && swap.usd == usd, onClick = { onPreset(usd) })
            }
            GlassChip(
                if (custom && swap.usd != null && swap.customText.isNotEmpty()) "$${swap.usd.toPlainString()}" else "Custom",
                selected = custom,
                onClick = onCustom,
            )
            GlassChip("MAX", selected = swap.max && !custom, onClick = onMax)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val n = measurables.size
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val minGap = 4.dp.roundToPx()
        val gap = ((width - natural.sum()) / (n - 1)).coerceIn(minGap, 8.dp.roundToPx())
        val spare = width - natural.sum() - gap * (n - 1)
        val share = spare / n // negative only when even the tight row doesn't fit
        val placeables = measurables.mapIndexed { i, m ->
            val w = (natural[i] + share).coerceAtLeast(0)
            m.measure(Constraints(minWidth = w, maxWidth = w))
        }
        val height = placeables.maxOf { it.height }
        layout(width, height) {
            var x = 0
            placeables.forEach {
                it.placeRelative(x, (height - it.height) / 2)
                x += it.width + gap
            }
        }
    }
}

/** One line: "Receive ~0.377 NVDAx · Impact 0.04%", or the state the quote is in. Jupiter is named on the empty state. */
@Composable
private fun QuoteStrip(swap: SwapUiState, pay: QuoteAsset) {
    // At least one line tall; a long quote wraps to a second line rather than cutting off the impact.
    Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).glassInset(RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
        val ticket = swap.ticket
        when {
            swap.quoting -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Getting a quote", style = HudType.Label, color = TextMuted)
                Spacer(Modifier.width(10.dp))
                Skeleton(Modifier.weight(1f).height(8.dp), CircleShape)
            }
            ticket != null -> Text(
                buildAnnotatedString {
                    if (swap.max) {
                        // MAX: the exact amount spent, then what it buys.
                        withStyle(SpanStyle(color = TextMuted)) { append("MAX ") }
                        append(amountText(ticket.inAmount, ticket.input).replace(' ', '\u00A0'))
                        withStyle(SpanStyle(color = TextMuted)) { append(" → ") }
                    } else {
                        withStyle(SpanStyle(color = TextMuted)) { append(if (ticket.side == Side.BUY) "Receive " else "Get ") }
                    }
                    // Non-breaking spaces keep each figure whole when the strip wraps.
                    append(("~" + shortAmountText(ticket.outAmount, ticket.output)).replace(' ', '\u00A0'))
                    withStyle(SpanStyle(color = TextFaint)) { append("  ·  ") }
                    withStyle(SpanStyle(color = TextMuted)) { append("Impact\u00A0") }
                    append(impactText(ticket.order.priceImpact))
                },
                style = HudType.Label.copy(color = TextPrimary),
                maxLines = 2,
            )
            swap.unavailable != null -> Text(swap.unavailable, style = HudType.Label, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            swap.usd == null && !swap.max -> Text("Pick an amount to quote it in ${pay.asset.symbol} on Jupiter", style = HudType.Label, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else -> Text("No quote yet", style = HudType.Label, color = TextMuted)
        }
    }
}

/** Fair-price warning, quote problems and wallet outcomes, under the strip. */
@Composable
private fun Notes(swap: SwapUiState, actions: SwapActions) {
    val fair = swap.ticket?.order?.fairPrice
    if (fair?.warning == true) {
        Note("Quote is well below the CoinGecko price: thin liquidity or a bad route.", Amber)
    }
    swap.problem?.let { problem ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Note(problem.message, Amber) }
            if (swap.ticket == null && !swap.quoting) QuietAction("New quote", actions.onRequote, color = Mint)
        }
    }
    // A cancel in the wallet is neutral: muted, and the quote above stays ready to sign again.
    swap.walletNote?.let { Note(it.text, if (it.cancelled) TextMuted else Amber) }
}

@Composable
private fun Note(text: String, color: Color) {
    Text(text, Modifier.padding(top = 8.dp, start = 4.dp), style = HudType.Caption.copy(fontSize = HudType.Label.fontSize), color = color)
}

/** DANGER / COPYCAT / CAUTION, directly above the CTA. */
@Composable
private fun RiskBanner(badge: BadgeKind?, reason: String, intel: IntelState, symbol: String?, onOpen: (Detected) -> Unit) {
    val color = if (badge == BadgeKind.COPYCAT || badge == BadgeKind.CAUTION) Amber else Crimson
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.40f), shape)
            .padding(start = 12.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = color, fontWeight = HudType.ValueStrong.fontWeight)) { append(badge?.label ?: "CAUTION") }
                append("  ")
                append(reason)
            },
            Modifier.weight(1f),
            style = HudType.Label.copy(color = TextPrimary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (intel.isCopycat && symbol != null) {
            QuietAction("Open real", { onOpen(Detected.Cashtag(symbol)) }, color = Mint)
        }
    }
}

private fun ctaText(swap: SwapUiState, token: Asset, pay: QuoteAsset, wallet: WalletKind): String {
    if (swap.max) {
        // The exact amount is in the quote strip just above; the CTA keeps the pair readable.
        val output = if (swap.side == Side.BUY) token.symbol else pay.asset.symbol
        return "${wallet.action} · Swap MAX ${spendAsset(swap.side, token, pay).symbol} → $output"
    }
    val usd = swap.usd?.let { "$" + it.stripTrailingZeros().toPlainString() + " " }.orEmpty()
    return if (swap.side == Side.BUY) {
        "${wallet.action} · Swap $usd${pay.asset.symbol} → ${token.symbol}"
    } else {
        "${wallet.action} · Swap $usd${token.symbol} → ${pay.asset.symbol}"
    }
}

/** Collapsed by default: the Scouter check, safety, market, other matches, mint and fine print. */
@Composable
private fun Details(request: SheetRequest, intel: IntelState, hud: TokenHud, walletAddress: String?, walletSkrDomain: String?, actions: IntelActions) {
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).glassInset(RoundedCornerShape(16.dp)).padding(14.dp)) {
        hud.scouterCheck?.let { check ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Always "Scouter check": it is Scouter's own read, not an audit.
                DetailLabel("Scouter check", Modifier.weight(1f))
                Text(check.verdict.name, style = HudType.Badge, color = verdictColor(check.verdict))
            }
            check.reasons.forEach { reason ->
                Row(Modifier.padding(top = 6.dp)) {
                    Text("•", style = HudType.Label, color = TextMuted)
                    Spacer(Modifier.width(8.dp))
                    Text(reason, style = HudType.Label, color = TextSecondary)
                }
            }
            Text("Scouter's read of CoinGecko and Jupiter data. Do your own research.", Modifier.padding(top = 6.dp), style = HudType.Caption, color = TextFaint)
            Spacer(Modifier.height(12.dp))
            GlassDivider()
            Spacer(Modifier.height(12.dp))
        }
        DetailLabel("Safety")
        DetailGrid(safetyCells(hud))
        holderBar(hud.topHolders)?.let { bar ->
            Spacer(Modifier.height(14.dp))
            TopHoldersBar(bar)
        }
        Spacer(Modifier.height(12.dp))
        DetailLabel("Market")
        DetailGrid(
            listOfNotNull(
                DetailCell("Vol 24h", formatCompactUsd(hud.volume24hUsd)),
                hud.marketCapUsd?.let { DetailCell("Mcap", formatCompactUsd(it)) },
                DetailCell("FDV", formatCompactUsd(hud.fdvUsd)),
                hud.holders?.count?.let { DetailCell("Holders", String.format(Locale.US, "%,d", it)) },
            ),
        )
        hud.topPool?.let { pool ->
            Text(listOfNotNull(pool.name, pool.dex).joinToString(" · "), Modifier.padding(top = 8.dp), style = HudType.Caption, color = TextMuted)
        }
        val resolve = intel.resolve
        if (resolve != null && (resolve.clonesFiltered > 0 || (resolve.candidates.size > 1 && request.token is Detected.Cashtag))) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (resolve.clonesFiltered > 0) Text("${resolve.clonesFiltered} copycats filtered", Modifier.weight(1f), style = HudType.Label, color = Amber)
                else Spacer(Modifier.weight(1f))
                if (resolve.candidates.size > 1 && request.token is Detected.Cashtag) QuietAction("Other matches", actions.onShowPicker, color = Mint)
            }
        }
        intel.mint?.let { mint ->
            Spacer(Modifier.height(8.dp))
            GlassDivider()
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(mint, Modifier.weight(1f), style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = TextMuted, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                QuietAction("Copy", { clipboard.setText(AnnotatedString(mint)) }, color = Mint)
            }
        }
        Text(
            if (walletAddress == null) {
                "Paper fill records a simulated trade. Connect a wallet on Home to sign real swaps."
            } else {
                "Paper fill records a simulated trade. ${LocalWalletKind.current.subject} swaps real funds from ${walletDisplayName(walletAddress, walletSkrDomain)}."
            },
            Modifier.padding(top = 6.dp),
            style = HudType.Caption,
            color = TextFaint,
        )
    }
}

/**
 * The top ten holders as one bar, largest first, then the rest of the supply muted. Coloured by
 * concentration; "Largest holder 10.6%" (with the payload's label for it, if any) under it.
 */
@Composable
fun TopHoldersBar(bar: HolderBar) {
    val color = when (bar.concentration) {
        Concentration.LOW -> Mint
        Concentration.MEDIUM -> Amber
        Concentration.HIGH -> Crimson
    }
    val described = "Top ${bar.shares.size} holders own ${percent1(bar.top)} of the supply. Largest holder ${percent1(bar.largest)}" +
        (bar.largestLabel?.let { ", $it" } ?: "") + "."
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = described }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DetailLabel("Top holders", Modifier.weight(1f))
            Text("Top ${bar.shares.size} · ${percent1(bar.top)}", style = HudType.Label, color = color)
        }
        Spacer(Modifier.height(8.dp))
        val gap = 2.dp
        Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(gap)) {
            bar.shares.forEachIndexed { i, share ->
                // Largest boldest; each next holder a step fainter, so the ranking reads left to right.
                val alpha = (0.95f - i * 0.065f).coerceAtLeast(0.3f)
                Box(Modifier.weight(share.toFloat()).fillMaxHeight().background(color.copy(alpha = alpha)))
            }
            if (bar.rest > 0.0) Box(Modifier.weight(bar.rest.toFloat()).fillMaxHeight().background(Color.White.copy(alpha = 0.07f)))
        }
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = TextMuted)) { append("Largest holder ") }
                    withStyle(SpanStyle(color = TextPrimary)) { append(percent1(bar.largest)) }
                    bar.largestLabel?.let { withStyle(SpanStyle(color = TextMuted)) { append(" · $it") } }
                },
                Modifier.weight(1f),
                style = HudType.Label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("Rest ${percent1(bar.rest)}", style = HudType.Caption, color = TextFaint)
        }
    }
}

private fun percent1(value: Double): String = String.format(Locale.US, "%.1f%%", value)

@Composable
private fun DetailLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = HudType.Caption, color = TextMuted)
}

private data class DetailCell(val label: String, val value: String, val color: Color = TextPrimary)

@Composable
private fun DetailGrid(cells: List<DetailCell>) {
    cells.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { cell ->
                Column(Modifier.weight(1f)) {
                    Text(cell.label, style = HudType.Caption, color = TextMuted)
                    Text(cell.value, style = HudType.Value, color = cell.color)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

private fun safetyCells(hud: TokenHud): List<DetailCell> = buildList {
    add(authorityCell("Mint authority", hud.mintAuthority, hud.isTrusted))
    add(authorityCell("Freeze authority", hud.freezeAuthority, hud.isTrusted))
    val liq = hud.liquidityUsd
    add(DetailCell("Top pool liquidity", formatCompactUsd(liq), when { liq == null -> TextMuted; liq < 10_000 -> Crimson; liq < 100_000 -> Amber; else -> Mint }))
    val pool = hud.topPool
    val hours = ageHours(pool?.createdAt)
    add(DetailCell("Pool age", formatAge(pool?.createdAt) ?: if (pool == null) "No pool" else "—", when { pool == null -> Crimson; hours == null -> TextMuted; hours < 24 -> Amber; else -> Mint }))
    hud.holders?.top10Pct?.let { add(DetailCell("Top 10 holders", trade.scouter.app.ui.components.formatPercent(it, signed = false), if (it > 50) Amber else Mint)) }
}

/** Active authority is a red flag only on untrusted tokens; stablecoins and xStocks keep theirs. */
private fun authorityCell(label: String, active: Boolean?, trusted: Boolean) = when (active) {
    null -> DetailCell(label, "Unknown", TextMuted)
    false -> DetailCell(label, "Revoked", Mint)
    true -> if (trusted) DetailCell(label, "Active (issuer)") else DetailCell(label, "Active", Crimson)
}

/** Exact amounts of the order the wallet will sign, before anything leaves the app. */
@Composable
private fun ConfirmDialog(ticket: SwapTicket, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = Surface,
        title = { Text("Confirm swap", style = HudType.Title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Line("You pay", amountText(ticket.inAmount, ticket.input))
                Line("You get about", amountText(ticket.outAmount, ticket.output))
                Line("At least", amountText(ticket.minOutAmount, ticket.output))
                Line("Route", ticket.order.router ?: "—")
                Text("Your wallet will ask you to approve. This uses real funds.", Modifier.padding(top = 8.dp), style = HudType.Body, color = TextMuted)
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(LocalWalletKind.current.signWith, style = HudType.BodyStrong, color = Mint) } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel", style = HudType.BodyStrong, color = TextSecondary) } },
    )
}

@Composable
private fun Line(label: String, value: String, color: Color = TextPrimary) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = HudType.Body, color = TextMuted)
        Text(value, style = HudType.Value.copy(fontSize = HudType.Body.fontSize), color = color)
    }
}

private fun amountText(amount: BigInteger?, asset: Asset): String =
    if (amount == null) "—" else "${formatAmount(amount.toUiAmount(asset.decimals))} ${asset.symbol}"
