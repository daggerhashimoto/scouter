package trade.scouter.app.sheet

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.util.Locale
import kotlinx.coroutines.delay
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.HolderDistribution
import trade.scouter.app.data.MintExtensions
import trade.scouter.app.data.TopHolder
import trade.scouter.app.data.TopPoolTxns
import trade.scouter.app.data.TopTrader
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verdict
import trade.scouter.app.scanner.Detected
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.PRESETS_USD
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.SOL_FEE_RESERVE_LAMPORTS
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapProblem
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.parseUsd
import trade.scouter.app.swap.planSwap
import trade.scouter.app.swap.spendAsset
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.DisclosureGlyph
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.FingerprintGlyph
import trade.scouter.app.ui.components.GlassChip
import trade.scouter.app.ui.components.InputTouchArea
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
import trade.scouter.app.ui.components.compactLayout
import trade.scouter.app.ui.components.formatAge
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.home.walletDisplayName
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextFaint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.BuildConfig
import trade.scouter.app.alerts.LocalWatches
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.VioletText
import trade.scouter.app.wallet.LocalWalletKind
import trade.scouter.app.wallet.WalletKind

/** Callbacks from the intel half of the sheet. */
class IntelActions(
    val onPick: (Candidate) -> Unit = {},
    val onShowPicker: () -> Unit = {},
    val onTimeframe: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onBack: () -> Unit = {},
    val onPickRow: (Detected) -> Unit = {},
    val onToggleAlert: () -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
    val onEditPicks: (() -> Unit)? = null,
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
    val onConnectWallet: () -> Unit = {},
    val onSeedVault: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onCancelConfirm: () -> Unit = {},
    val onDismissReceipt: () -> Unit = {},
    val onMax: () -> Unit = {},
    /** Renders the receipt image and opens the share sheet. */
    val onShare: (SwapReceipt) -> Unit = {},
    /** The receipt's primary button: closes the sheet (back to the app underneath, or Done). */
    val onExit: () -> Unit = {},
    val onScreenshotPicked: () -> Unit = onExit,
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
    watchingAlert: Boolean = false,
) {
    val reducedMotion = rememberReducedMotion()
    // The sheet is bottom-anchored: animating its height moves its top edge smoothly instead of jumping.
    Column(Modifier.fillMaxWidth().then(if (reducedMotion) Modifier else Modifier.animateContentSize(tween(280, easing = Emphasized)))) {
        // Pinned above the scroll area, so the sheet can still be dragged down after scrolling.
        Column(dragHandle.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(width = 36.dp, height = 4.dp).background(Color.White.copy(alpha = 0.18f), CircleShape))
            Spacer(Modifier.height(10.dp))
            if (request.practice) PracticeLabel()
            else if (intelActions.onEditPicks != null && !swap.busy && swap.receipt == null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScouterLogo(Modifier.height(19.dp))
                    Spacer(Modifier.weight(1f))
                    QuietAction("Edit picks", intelActions.onEditPicks, color = IrisMint)
                }
            } else ScouterLogo(Modifier.height(19.dp))
        }
        TradeSheetBody(request, intel, list, swap, walletAddress.takeUnless { request.practice }, walletSkrDomain, watchingAlert, intelActions, swapActions, bag, exit, initialDetails)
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
    watchingAlert: Boolean,
    intelActions: IntelActions,
    swapActions: SwapActions,
    bag: WalletBag?,
    exit: ReceiptExit,
    initialDetails: Boolean,
) {
    val reducedMotion = rememberReducedMotion()
    // Relocation must measure the part of the sheet above the keyboard as its viewport.
    val bars = Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    val scroll = Modifier.verticalScroll(rememberScrollState())
    Column(
        Modifier.fillMaxWidth().then(if (BuildConfig.HAS_SCANNER) scroll.then(bars) else bars.then(scroll))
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
                    SheetPhase.TRADE -> intel.hud?.let { Trade(request, intel, it, swap, walletAddress, walletSkrDomain, watchingAlert, intelActions, swapActions, bag, exit, initialDetails, list.comparison != null) }
                }
            }
        }
    }
    if (!request.practice) swap.confirming?.let {
        ConfirmSwapDialog(it, intel, swapActions.onConfirm, swapActions.onCancelConfirm, walletSkrDomain = walletSkrDomain)
    }
}

@Composable
internal fun PracticeLabel() {
    Text(if (BuildConfig.HAS_SCANNER) "Sandbox · Simulation only" else "Practice mode", Modifier.padding(bottom = 10.dp), style = HudType.ValueStrong, color = VioletText)
}

@Composable
private fun ColumnScope.Trade(
    request: SheetRequest,
    intel: IntelState,
    hud: TokenHud,
    swap: SwapUiState,
    walletAddress: String?,
    walletSkrDomain: String?,
    watchingAlert: Boolean,
    intelActions: IntelActions,
    swapActions: SwapActions,
    bag: WalletBag?,
    exit: ReceiptExit,
    initialDetails: Boolean,
    comparing: Boolean,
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
    Spacer(Modifier.height(10.dp))
    SubLine(hud)
    bagLine(visibleBag(walletAddress, hud.mint, bag), symbol)?.let { line ->
        Spacer(Modifier.height(6.dp))
        BagRow(line)
    }
    IdentityNote(intel, intelActions.onRetry, intelActions.onSearch, intelActions.onBack.takeIf { comparing })
    Spacer(Modifier.height(14.dp))

    // Chart card
    if (hud.topPool == null || hud.candleList.isEmpty()) {
        Text(if (hud.topPool == null) poolLabel(hud) else "No chart data for this interval", style = HudType.BodyStrong, color = TextSecondary)
        if (hud.stale) Text("Delayed market data", style = HudType.Label, color = Amber)
        if (hud.topPool != null) TextTabs(Timeframes.tabs(hud.timeframes), intel.timeframe, intelActions.onTimeframe, label = Timeframes::label)
        QuietAction("Retry market data", intelActions.onRetry, color = Mint)
    } else ChartWell {
        TextTabs(Timeframes.tabs(hud.timeframes), intel.timeframe, intelActions.onTimeframe, label = Timeframes::label)
        if (hud.stale) {
            Text("Delayed market data", Modifier.padding(start = 6.dp), style = HudType.Caption, color = Amber)
            QuietAction("Retry market data", intelActions.onRetry, color = Mint)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).padding(start = 6.dp)) {
            if (intel.loading) Skeleton(Modifier.fillMaxWidth().height(3.dp), CircleShape)
        }
        OhlcvChart(hud.candleList, Modifier.padding(start = 6.dp, top = 5.dp), height = 136.dp)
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
                TradeForm(request, intel, hud, lastForm[0] ?: swap, walletAddress, walletSkrDomain, watchingAlert, intelActions, swapActions, bag, token, pay, badge, initialDetails, comparing)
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
    watchingAlert: Boolean,
    intelActions: IntelActions,
    swapActions: SwapActions,
    bag: WalletBag?,
    token: Asset,
    pay: QuoteAsset,
    badge: BadgeKind?,
    initialDetails: Boolean,
    comparing: Boolean,
) {
    // Side and pay-with
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Segmented(
            Side.entries,
            swap.side,
            label = { if (it == Side.BUY) "Buy" else "Sell" },
            onSelect = swapActions.onSide,
            modifier = Modifier.weight(1f),
            accent = { if (it == Side.BUY) IrisMint else Coral },
        )
        Text(if (swap.side == Side.BUY) "with" else "for", Modifier.padding(horizontal = 10.dp), style = HudType.Label, color = TextMuted)
        Segmented(
            QuoteAsset.entries.filter { it.mint != token.mint },
            pay,
            label = { it.asset.symbol },
            onSelect = swapActions.onQuoteAsset,
            modifier = Modifier.weight(1.08f),
        )
    }
    Spacer(Modifier.height(10.dp))

    if (request.practice && !BuildConfig.HAS_SCANNER) {
        Text("Simulation · no funds move", Modifier.padding(bottom = 8.dp), style = HudType.Label, color = VioletText)
    }
    // Amount chips
    var customOpen by rememberSaveable { mutableStateOf(false) }
    val custom = customOpen || swap.customText.isNotEmpty()
    var focusRequest by remember { mutableStateOf(0) }
    // MAX only with a connected wallet and a known balance to spend (see maxSpend).
    AmountChips(
        swap, custom, showMax = maxSpend(walletAddress, bag, swap.side, token, pay) != null,
        onPreset = { usd ->
            customOpen = false
            swapActions.onPreset(usd)
        },
        onCustom = {
            if (!swap.busy) {
                if (!custom) swapActions.onCustomText("")
                customOpen = true
                if (!BuildConfig.HAS_SCANNER) focusRequest++
            }
        },
        onMax = {
            customOpen = false
            swapActions.onMax()
        },
    )
    if (custom) {
        Spacer(Modifier.height(8.dp))
        if (BuildConfig.HAS_SCANNER) CustomAmount(swap.customText, swapActions)
        else StandardAmount(swap, swapActions, focusRequest)
    }
    Spacer(Modifier.height(10.dp))

    if (!BuildConfig.HAS_SCANNER && custom) {
        if (swap.usd != null) {
            val quote = remember { BringIntoViewRequester() }
            LaunchedEffect(swap.quoting, swap.ticket, swap.unavailable) {
                if (swap.ticket == null) quote.bringIntoView()
            }
            Box(Modifier.bringIntoViewRequester(quote)) { QuoteStrip(swap, pay) }
        }
    } else QuoteStrip(swap, pay)
    if (swap.max && spendAsset(swap.side, token, pay).mint == SOL_MINT) {
        Note("MAX keeps ${SOL_FEE_RESERVE_LAMPORTS.toUiAmount(9).toPlainString()} SOL for network fees and account rent.", TextMuted)
    }
    Notes(swap, swapActions)

    // No dead end: a connected wallet that can't cover this says so, with a one-tap way out.
    val spendUnits = if (swap.max) null else swap.ticket?.inAmount ?: swap.usd?.let { usd ->
        planSwap(swap.side, token, intel.priceUsd, pay, swap.quotePrices[pay.mint], usd)?.amount
    }
    val currentBag = visibleBag(walletAddress, token.mint, bag)
    val shortfall = swapShortfall(walletAddress != null, currentBag, swap.side, token, pay, spendUnits, swap.usd, swap.quotePrices, intel.priceUsd)
    if (shortfall != null) {
        ShortfallLine(shortfall, swapActions, onClearCustom = { customOpen = false })
    } else if (swap.problem == null) {
        solFeeNote(currentBag, spendAsset(swap.side, token, pay), spendUnits)?.let { Note(it, Amber) }
    }

    reasonLine(intel)?.let { reason ->
        Spacer(Modifier.height(10.dp))
        RiskBanner(badge, reason)
    }
    Spacer(Modifier.height(12.dp))

    val ready = swap.actionableTicket != null
    val ctaAccent = swapActionAccent(badge)
    val canSign = ready && walletAddress != null && shortfall == null
    val walletKind = LocalWalletKind.current
    val ctaLabel = when {
        swap.filling -> "Working…"
        shortfall != null -> "${walletKind.action} · Not enough ${shortfall.spend.symbol}"
        requiresHold(badge) -> "Hold to swap anyway"
        else -> ctaText(swap, token, pay, walletKind)
    }
    val paused = !swap.quoting && swap.ticket?.pausedForImpact == true
    if (paused) {
        if (comparing) {
            PrimaryCta(text = "Compare mints", onClick = intelActions.onBack, accent = IrisMint)
            QuietAction("Refresh quote", swapActions.onRequote, color = Mint)
        } else {
            PrimaryCta(text = "Refresh quote", onClick = swapActions.onRequote, accent = IrisMint)
        }
    } else if (request.practice) {
        PrimaryCta(
            text = if (swap.filling) "Simulating…" else if (BuildConfig.HAS_SCANNER) "Simulate swap" else "Practice swap",
            onClick = swapActions.onPaperFill,
            enabled = ready,
            accent = VioletText,
        )
    } else if (walletAddress == null) {
        PrimaryCta(
            text = if (swap.filling) "Connecting…" else if (walletKind == WalletKind.SEED_VAULT) "Connect Seed Vault" else "Connect wallet",
            onClick = swapActions.onConnectWallet,
            enabled = !swap.filling && (BuildConfig.HAS_SCANNER || !swap.quoting),
            accent = IrisMint,
            leading = { FingerprintGlyph(IrisMint, Modifier.size(22.dp).clearAndSetSemantics {}) },
        )
    } else if (requiresHold(badge) && shortfall == null && !swap.filling) {
        // A real swap of a DANGER or COPYCAT token takes a deliberate hold, not a tap.
        HoldToConfirm(
            text = ctaLabel,
            onConfirmed = swapActions.onSeedVault,
            enabled = canSign,
            accent = ctaAccent,
            leading = { FingerprintGlyph(ctaAccent, Modifier.size(22.dp).clearAndSetSemantics {}) },
        )
    } else {
        PrimaryCta(
            text = ctaLabel,
            onClick = swapActions.onSeedVault,
            enabled = canSign,
            accent = ctaAccent,
            leading = { FingerprintGlyph(ctaAccent, Modifier.size(22.dp).clearAndSetSemantics {}) },
        )
    }
    if (!BuildConfig.HAS_SCANNER && swap.ticket != null && !swap.quoting && !initialDetails) {
        // The estimate may be taller than its placeholder. Reveal the whole decision, including
        // refresh/compare on a paused quote, without moving focus onto a wallet action.
        val end = remember { BringIntoViewRequester() }
        Spacer(Modifier.height(8.dp).fillMaxWidth().bringIntoViewRequester(end))
        LaunchedEffect(swap.ticket) { end.bringIntoView() }
    }
    var details by rememberSaveable { mutableStateOf(initialDetails) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // Paper fill stays available whatever the wallet holds.
        if (paused) {
            Spacer(Modifier.weight(1f))
        } else if (request.practice) {
            if (BuildConfig.HAS_SCANNER) Text("No funds move", style = HudType.Label, color = TextSecondary, modifier = Modifier.weight(1f))
            else Spacer(Modifier.weight(1f))
        } else {
            QuietAction(if (BuildConfig.HAS_SCANNER) "Paper fill" else "Practice swap", swapActions.onPaperFill, enabled = ready, color = VioletText, modifier = Modifier.heightIn(min = 48.dp))
        }
        if (!request.practice && !paused) Spacer(Modifier.weight(1f))
        QuietAction("Details", { details = !details }, color = TextSecondary) {
            DisclosureGlyph(TextSecondary, up = details, modifier = Modifier.size(width = 10.dp, height = 8.dp))
        }
    }
    val reduced = rememberReducedMotion()
    AnimatedVisibility(details, enter = if (reduced) EnterTransition.None else expandVertically() + fadeIn(),
        exit = if (reduced) ExitTransition.None else shrinkVertically() + fadeOut()) {
        val start = remember { BringIntoViewRequester() }
        if (!BuildConfig.HAS_SCANNER && !initialDetails && transition.currentState == androidx.compose.animation.EnterExitState.Visible) {
            val height = with(LocalDensity.current) { 110.dp.toPx() }
            LaunchedEffect(Unit) { start.bringIntoView(Rect(0f, 0f, 1f, height)) }
        }
        Box(Modifier.bringIntoViewRequester(start)) {
            Details(request, intel, hud, walletAddress, walletSkrDomain, watchingAlert, intelActions, bag)
        }
    }
    Spacer(Modifier.height(6.dp))
}

/** "Not enough SOL" with its one-tap fix: pay with the other asset, or spend the max. */
@Composable
private fun ShortfallLine(shortfall: Shortfall, actions: SwapActions, onClearCustom: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Note(shortfallText(shortfall), Amber)
        }
        when (val fix = shortfall.fix) {
            is ShortfallFix.PayWith -> QuietAction("Pay with ${fix.asset.asset.symbol}", { actions.onQuoteAsset(fix.asset) }, color = Mint, modifier = Modifier.padding(top = 6.dp))
            is ShortfallFix.UseMax -> QuietAction(
                listOfNotNull("Use max", fix.usd?.let { "$" + it.toPlainString() }, fix.payWith?.asset?.symbol).joinToString(" "),
                {
                    onClearCustom()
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
        Skeleton(Modifier.size(34.dp), CircleShape)
        Spacer(Modifier.width(8.dp))
        Text(title, Modifier.weight(1f), style = HudType.Title, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Placeholder { StatusBadge(BadgeKind.VERIFIED) }
    }
    Spacer(Modifier.height(10.dp))
    Skeleton(Modifier.size(width = 144.dp, height = 48.dp))
    Spacer(Modifier.height(14.dp))
    ChartWell {
        TextTabs(Timeframes.DEFAULT, "", {}, label = Timeframes::label)
        Skeleton(Modifier.padding(start = 6.dp, top = 6.dp).fillMaxWidth().height(136.dp), RoundedCornerShape(10.dp))
    }
    Spacer(Modifier.height(12.dp))
    Placeholder(Modifier.fillMaxWidth(), CircleShape) { Segmented(listOf("Buy"), "Buy", { it }, {}) }
    Spacer(Modifier.height(10.dp))
    Placeholder(Modifier.fillMaxWidth(), CircleShape) { GlassChip("$1", selected = false, onClick = {}) }
    Spacer(Modifier.height(10.dp))
    Skeleton(Modifier.fillMaxWidth().height(64.dp), RoundedCornerShape(14.dp))
    Spacer(Modifier.height(12.dp))
    Skeleton(Modifier.fillMaxWidth().height(54.dp), RoundedCornerShape(16.dp))
    Placeholder(Modifier.padding(top = 4.dp)) { QuietAction("Paper fill", {}) }
    Spacer(Modifier.height(6.dp))
    CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 14.dp))
}

@Composable
private fun ChartWell(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth()
            .background(Color(0xFF0B0E15), shape)
            .border(1.dp, Color(0x22D4E4FF), shape)
            .padding(start = 8.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
        content = content,
    )
}

@Composable
private fun ColumnScope.Footer(request: SheetRequest) {
    CoinGeckoAttribution(
        Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 14.dp),
        suffix = sourceAppName(request.source)?.let { "Never leave $it" },
    )
}

/** Price and change describe the token. The comparison belongs with the actual quote. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubLine(hud: TokenHud) {
    val change = hud.change.h24
    val price = if (hud.priceUsd == null) AnnotatedString("Price unavailable") else hudPriceText(hud.priceUsd)
    val compact = compactLayout()
    val extras = listOfNotNull(
        hud.change.h1?.takeIf { it.isFinite() }?.let { "1h" to it },
        hud.change.h6?.takeIf { it.isFinite() }?.let { "6h" to it },
        hud.change.w1?.takeIf { it.isFinite() }?.let { "1w" to it },
        hud.change.mo1?.takeIf { it.isFinite() }?.let { "1mo" to it },
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(
                price,
                Modifier.fillMaxWidth().spokenPrices(price),
                style = HudType.Price.copy(color = TextPrimary, letterSpacing = (-0.6).sp),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(13.sp, 24.sp, 1.sp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = changeColor(change))) { append(signedPercent(change)) }
                    append("  24h")
                },
                style = HudType.Value,
                color = TextSecondary,
            )
        }
        if (!compact) MintDisclosure(hud.mint, Modifier.weight(0.92f))
    }
    if (extras.isNotEmpty()) {
        Spacer(Modifier.height(5.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            extras.forEach { (label, pct) ->
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = TextMuted)) { append("$label ") }
                        withStyle(SpanStyle(color = changeColor(pct))) { append(signedPercent(pct)) }
                    },
                    style = HudType.Caption.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    if (compact) MintDisclosure(hud.mint)
}

@Composable
private fun StandardAmount(swap: SwapUiState, actions: SwapActions, focusRequest: Int) {
    val field = remember { FocusRequester() }
    val group = remember { BringIntoViewRequester() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val ime = WindowInsets.ime.getBottom(LocalDensity.current)
    var editing by remember { mutableStateOf(false) }
    val issue = swap.unavailable.takeIf { swap.usd == null }
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            field.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(editing, ime, issue) {
        if (editing) group.bringIntoView()
    }
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(group).padding(vertical = 4.dp)) {
        CustomAmount(
            swap.customText, actions,
            Modifier.focusRequester(field).onFocusChanged { editing = it.isFocused }
                .semantics {
                    contentDescription = "Amount in USD"
                    if (issue != null) error(issue)
                },
        ) {
            if (parseUsd(swap.customText) != null && !swap.busy) {
                keyboard?.hide()
                focus.clearFocus()
            } else {
                field.requestFocus()
            }
            actions.onSubmitCustom()
        }
        if (issue != null) {
            Text(issue, Modifier.padding(start = 10.dp, top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = HudType.Label, color = Amber)
        }
    }
}

@Composable
private fun CustomAmount(
    text: String,
    actions: SwapActions,
    modifier: Modifier = Modifier,
    submit: () -> Unit = actions.onSubmitCustom,
) {
    Row(
        Modifier.fillMaxWidth().glassInset(RoundedCornerShape(18.dp)).padding(start = 16.dp, end = 4.dp).height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$", style = HudType.ValueStrong, color = TextMuted)
        Spacer(Modifier.width(4.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) Text("Amount in USD", style = HudType.Value, color = TextFaint)
            BasicTextField(
                value = text,
                onValueChange = actions.onCustomText,
                singleLine = true,
                textStyle = HudType.Value.copy(color = TextPrimary),
                cursorBrush = SolidColor(Mint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                decorationBox = { InputTouchArea(it) },
                modifier = modifier.fillMaxWidth(),
            )
        }
        GlassChip(
            "Quote", selected = text.isNotBlank(), onClick = submit,
            modifier = Modifier.width(if (!BuildConfig.HAS_SCANNER && compactLayout()) 94.dp else 78.dp),
            role = if (BuildConfig.HAS_SCANNER) Role.RadioButton else Role.Button,
        )
    }
}

/** Give Custom its own space. At large font scales the presets and actions get separate rows. */
@Composable
private fun AmountChips(
    swap: SwapUiState,
    custom: Boolean,
    showMax: Boolean,
    onPreset: (BigDecimal) -> Unit,
    onCustom: () -> Unit,
    onMax: () -> Unit,
) {
    val compact = compactLayout()
    @Composable
    fun RowScope.MoreAmounts() {
        GlassChip("Custom", selected = custom, onClick = onCustom, modifier = Modifier.weight(if (compact) 1f else 1.54f))
        if (showMax) GlassChip("MAX", selected = swap.max && !custom, onClick = onMax, modifier = Modifier.weight(1.08f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PRESETS_USD.forEach { usd ->
            GlassChip(
                "$${usd.toPlainString()}",
                selected = !custom && !swap.max && swap.usd == usd,
                onClick = { onPreset(usd) },
                modifier = Modifier.weight(1f),
            )
        }
        if (!compact) MoreAmounts()
    }
    if (compact) {
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { MoreAmounts() }
    }
}

/** Keep the estimated output, exact MAX input and price impact visible as text scales. */
@Composable
private fun QuoteStrip(swap: SwapUiState, pay: QuoteAsset) {
    if (swap.quoting || swap.ticket != null) {
        QuoteSummary(if (swap.quoting) null else swap.ticket, max = swap.max)
        return
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).glassInset(RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        when {
            swap.unavailable != null -> Text(swap.unavailable, style = HudType.Label, color = TextSecondary)
            swap.usd == null && !swap.max -> Text("Choose an amount for a Jupiter quote in ${pay.asset.symbol}", style = HudType.Value, color = TextSecondary)
            else -> Text("No quote yet", style = HudType.Label, color = TextMuted)
        }
    }
}

/** Quote problems and wallet outcomes, under the summary. */
@Composable
private fun Notes(swap: SwapUiState, actions: SwapActions) {
    if (swap.unavailable != null && swap.usd != null && !swap.quoting) {
        QuietAction("Retry quote", actions.onRequote, color = Mint)
    }
    swap.problem?.let { problem ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Note(problem.message, Amber) }
            if (swap.ticket == null && !swap.quoting && problem != SwapProblem.UNKNOWN_RESULT) {
                QuietAction("New quote", actions.onRequote, color = Mint)
            }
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
private fun RiskBanner(badge: BadgeKind?, reason: String) {
    val color = if (badge == BadgeKind.COPYCAT || badge == BadgeKind.CAUTION) Amber else Coral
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
            style = HudType.Value.copy(color = TextPrimary),
        )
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

/** Collapsed by default: the Scouter check, safety, on-chain flow, holders, smart money, market, links and fine print. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(
    request: SheetRequest,
    intel: IntelState,
    hud: TokenHud,
    walletAddress: String?,
    walletSkrDomain: String?,
    watchingAlert: Boolean,
    actions: IntelActions,
    bag: WalletBag?,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var copiedMint by remember(intel.mint) { mutableStateOf(false) }
    LaunchedEffect(copiedMint) {
        if (copiedMint) {
            delay(2_000)
            copiedMint = false
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).glassInset(RoundedCornerShape(16.dp)).padding(14.dp)) {
        hud.scouterCheck?.let { check ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Always "Scouter check": it is Scouter's own read, not an audit.
                DetailLabel("Scouter check", Modifier.weight(1f))
                val label = when {
                    check.verdict == Verdict.DANGER -> "Danger"
                    intel.isCopycat -> "Possible copycat"
                    check.verdict == Verdict.CAUTION -> "Caution"
                    hud.stale || hud.poolUnavailable || intel.verificationFailed -> "Incomplete"
                    else -> "No flags"
                }
                Text(
                    label,
                    style = HudType.Badge,
                    color = if (label == "Incomplete" || label == "Possible copycat") Amber else verdictColor(check.verdict),
                )
            }
            check.reasons.forEach { reason ->
                Row(Modifier.padding(top = 6.dp)) {
                    Text("•", style = HudType.Label, color = TextMuted)
                    Spacer(Modifier.width(8.dp))
                    Text(reason, style = HudType.Label, color = TextSecondary)
                }
            }
            Text("Scouter's read of CoinGecko, Jupiter, and Solana mint data. Do your own research.", Modifier.padding(top = 6.dp), style = HudType.Caption, color = TextFaint)
            Spacer(Modifier.height(12.dp))
            GlassDivider()
            Spacer(Modifier.height(12.dp))
        }
        val avgEntry = bag?.token?.avgBuyPriceUsd?.takeIf { !bag.stale && it.isFinite() && it > 0 }
        val realized = bag?.token?.realizedPnlUsd?.takeIf { !bag.stale && it.isFinite() && it != 0.0 }
        if (avgEntry != null || realized != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                avgEntry?.let { entry ->
                    Column(Modifier.weight(1f)) {
                        DetailLabel("Your average entry")
                        val entryText = hudPriceText(entry)
                        Text(entryText, Modifier.spokenPrices(entryText), style = HudType.ValueStrong, color = TextPrimary)
                    }
                }
                realized?.let { pnl ->
                    Column(Modifier.weight(1f)) {
                        DetailLabel("Realized P&L")
                        Text(signedBagUsd(pnl), style = HudType.ValueStrong, color = changeColor(pnl))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        DetailLabel("Safety")
        DetailGrid(safetyCells(hud))
        hud.txns24h?.takeIf { it.buys + it.sells > 0 }?.let { txns ->
            Spacer(Modifier.height(14.dp))
            TxnsFlowBar(txns)
        }
        holderBar(hud.topHolders)?.let { bar ->
            Spacer(Modifier.height(14.dp))
            TopHoldersBar(bar, trusted = hud.isTrusted)
        }
        hud.holders?.distribution?.let { dist ->
            HolderDistributionRow(dist)
        }
        hud.topHolders?.take(5)?.takeIf { it.isNotEmpty() }?.let { holders ->
            Spacer(Modifier.height(6.dp))
            TopHoldersList(hud.mint, holders, actions.onOpenUrl)
        }
        hud.topTraders?.take(5)?.takeIf { it.isNotEmpty() }?.let { traders ->
            Spacer(Modifier.height(6.dp))
            TopTradersList(hud.mint, traders, actions.onOpenUrl)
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
        val watches = LocalWatches.current
        val canAlert = !request.practice && (watches?.saved(hud.mint) != null ||
            ((BuildConfig.HAS_SCANNER || !hud.stale) && hud.priceUsd?.isFinite() == true && hud.priceUsd > 0.0))
        val cgUrl = hud.coingeckoCoinId?.takeIf { it.isNotBlank() }?.let { "https://www.coingecko.com/en/coins/$it" }
        val gtUrl = hud.topPool?.address?.takeIf { it.isNotBlank() }?.let { "https://www.geckoterminal.com/solana/pools/$it" }
        if (canAlert || cgUrl != null || gtUrl != null) {
            Spacer(Modifier.height(6.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                if (canAlert) {
                    QuietAction(
                        watches?.label(hud.mint) ?: if (watchingAlert) "Watching ±10%" else "Watch ±10%",
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            if (watches != null) watches.open(hud.mint, displaySymbol(hud.symbol), hud.priceUsd)
                            else actions.onToggleAlert()
                        },
                        color = if (watchingAlert) IrisMint else Mint,
                    )
                }
                if (cgUrl != null) {
                    QuietAction("CoinGecko ↗", { actions.onOpenUrl(cgUrl) }, color = TextSecondary)
                }
                if (gtUrl != null) {
                    QuietAction("GeckoTerminal ↗", { actions.onOpenUrl(gtUrl) }, color = TextSecondary)
                }
            }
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
                QuietAction(
                    if (copiedMint) "Copied" else "Copy",
                    {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("Solana mint", mint))
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        copiedMint = true
                    },
                    color = Mint,
                )
            }
        }
        Text(
            if (request.practice) {
                if (BuildConfig.HAS_SCANNER) "Sandbox uses a live quote. The simulation stays on this phone."
                else "Practice uses a live quote. No funds move."
            } else if (!BuildConfig.HAS_SCANNER) {
                "Practice swaps are simulations. Only signing a live swap in your wallet can move funds."
            } else if (walletAddress == null) {
                "Paper fill records a simulated trade. Connect a wallet to sign real swaps."
            } else {
                "Paper fill records a simulated trade. ${LocalWalletKind.current.subject} swaps real funds from ${walletDisplayName(walletAddress, walletSkrDomain)}."
            },
            Modifier.padding(top = 6.dp),
            style = HudType.Caption,
            color = TextFaint,
        )
    }
}

/** 24h on-chain buy vs sell order flow from CoinGecko's top-pool transactions. */
@Composable
private fun TxnsFlowBar(txns: TopPoolTxns) {
    val total = (txns.buys + txns.sells).coerceAtLeast(1)
    val buyPct = txns.buys * 100.0 / total
    val described = buildString {
        append("24 hour flow: ${txns.buys} buys and ${txns.sells} sells.")
        txns.uniqueTraders?.let { append(" $it unique traders.") }
    }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = described }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DetailLabel("24h flow", Modifier.weight(1f))
            Text("${String.format(Locale.US, "%.0f%%", buyPct)} buys", style = HudType.Label, color = if (buyPct >= 50.0) Mint else Coral)
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (txns.buys > 0) Box(Modifier.weight(txns.buys.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(Mint.copy(alpha = 0.85f)))
            if (txns.sells > 0) Box(Modifier.weight(txns.sells.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(Coral.copy(alpha = 0.85f)))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${String.format(Locale.US, "%,d", txns.buys)} buys · ${String.format(Locale.US, "%,d", txns.sells)} sells",
                Modifier.weight(1f),
                style = HudType.Caption.copy(fontFeatureSettings = "tnum"),
                color = TextSecondary,
            )
            txns.uniqueTraders?.let { traders ->
                Text("${String.format(Locale.US, "%,d", traders)} traders", style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = TextMuted)
            }
        }
    }
}

/** Compact CoinGecko holder-tier breakdown (`top_10`, `11_20`, `21_40`, `rest`). */
@Composable
private fun HolderDistributionRow(dist: HolderDistribution) {
    val buckets = listOfNotNull(
        dist.top10?.takeIf { it.isFinite() }?.let { "Top 10" to it },
        dist.from11To20?.takeIf { it.isFinite() }?.let { "11–20" to it },
        dist.from21To40?.takeIf { it.isFinite() }?.let { "21–40" to it },
        dist.rest?.takeIf { it.isFinite() }?.let { "Rest" to it },
    )
    if (buckets.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        buckets.forEach { (label, pct) ->
            Column(Modifier.weight(1f)) {
                Text(label, style = HudType.Caption, color = TextFaint)
                Text(percent1(pct), style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = TextSecondary)
            }
        }
    }
}

/** Collapsible Details sub-list (collapsed by default so Details stays compact). */
@Composable
private fun CollapsibleDetailSection(
    key: String,
    title: String,
    summary: String,
    summaryColor: Color = TextMuted,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(key, title) { mutableStateOf(false) }
    val reduced = rememberReducedMotion()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (expanded) "Collapse $title" else "Expand $title",
                ) { expanded = !expanded }
                .padding(vertical = 8.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailLabel(title, Modifier.weight(1f))
            Text(summary, style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = summaryColor)
            Spacer(Modifier.width(8.dp))
            DisclosureGlyph(TextSecondary, up = expanded, modifier = Modifier.size(width = 10.dp, height = 8.dp))
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduced) EnterTransition.None else expandVertically() + fadeIn(),
            exit = if (reduced) ExitTransition.None else shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                content()
            }
        }
    }
}

/** Top 5 on-chain holders from CoinGecko Analyst, collapsible and clickable to Solscan. */
@Composable
private fun TopHoldersList(mint: String, holders: List<TopHolder>, onOpenUrl: (String) -> Unit) {
    CollapsibleDetailSection(
        key = mint,
        title = "Largest holders",
        summary = "${holders.size} wallets",
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            holders.forEachIndexed { index, holder ->
                val rank = holder.rank ?: (index + 1)
                val name = holder.label?.trim()?.takeIf { it.isNotEmpty() } ?: holder.address.shortAddress()
                val pct = holder.percentage?.takeIf { it.isFinite() }?.let(::percent1)
                val usd = holder.valueUsd?.takeIf { it.isFinite() && it > 0 }?.let(::formatCompactUsd)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClickLabel = "Open holder on Solscan") {
                            onOpenUrl("https://solscan.io/account/${holder.address}")
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("#$rank", Modifier.width(24.dp), style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = TextFaint)
                    Text(name, Modifier.weight(1f), style = HudType.Caption, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        listOfNotNull(pct, usd).joinToString(" · "),
                        style = HudType.Caption.copy(fontFeatureSettings = "tnum"),
                        color = TextPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Top traders (Smart Money) from CoinGecko Analyst `/top_traders`, collapsible and clickable to Solscan. */
@Composable
private fun TopTradersList(mint: String, traders: List<TopTrader>, onOpenUrl: (String) -> Unit) {
    val topPnl = traders.firstNotNullOfOrNull { it.realizedPnlUsd?.takeIf { p -> p.isFinite() } }
    val summary = topPnl?.let { "${signedBagUsd(it)} top" } ?: "${traders.size} wallets"
    CollapsibleDetailSection(
        key = mint,
        title = "Top traders · Smart money",
        summary = summary,
        summaryColor = if (topPnl != null) changeColor(topPnl) else TextMuted,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            traders.forEach { trader ->
                val name = trader.label?.trim()?.takeIf { it.isNotEmpty() } ?: trader.address.shortAddress()
                val pnl = trader.realizedPnlUsd?.takeIf { it.isFinite() }
                val trades = if (trader.buyCount != null || trader.sellCount != null) {
                    "${compactCount(trader.buyCount ?: 0)}B / ${compactCount(trader.sellCount ?: 0)}S"
                } else null
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClickLabel = "Open trader on Solscan") {
                            onOpenUrl("https://solscan.io/account/${trader.address}")
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, Modifier.weight(1f), style = HudType.Caption, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    trades?.let {
                        Spacer(Modifier.width(8.dp))
                        Text(it, style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = TextMuted)
                    }
                    pnl?.let {
                        Spacer(Modifier.width(10.dp))
                        Text(signedBagUsd(it), style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = changeColor(it))
                    }
                }
            }
        }
    }
}

/**
 * The top ten holders as one bar, largest first, then the rest of the supply muted. Coloured by
 * concentration; "Largest holder 10.6%" (with the payload's label for it, if any) under it.
 */
@Composable
fun TopHoldersBar(bar: HolderBar, trusted: Boolean = false) {
    val color = if (trusted) {
        IrisMint
    } else {
        when (bar.concentration) {
            Concentration.LOW -> Mint
            Concentration.MEDIUM -> Amber
            Concentration.HIGH -> Crimson
        }
    }
    val described = buildString {
        if (bar.shares.size > 1) append("Top ${bar.shares.size} holders own ${percent1(bar.top)} of the supply. ")
        append("Largest holder ${percent1(bar.largest)}")
        bar.largestLabel?.let { append(", $it") }
        append(".")
    }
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
                Box(Modifier.weight(share.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(color.copy(alpha = alpha)))
            }
            if (bar.rest > 0.0) Box(Modifier.weight(bar.rest.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(Color.White.copy(alpha = 0.07f)))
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

private fun compactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 10_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    count >= 1_000 -> String.format(Locale.US, "%,d", count)
    else -> count.toString()
}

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
    add(DetailCell("Pool age", formatAge(pool?.createdAt) ?: if (pool == null && !hud.poolUnavailable) "No pool" else "Unknown",
        when { hud.poolUnavailable -> TextMuted; pool == null -> Crimson; hours == null -> TextMuted; hours < 24 -> Amber; else -> Mint }))
    hud.holders?.top10Pct?.takeIf { it in 0.0..100.0 && hud.holders.count != 0L }?.let {
        val n = hud.holders.count?.takeIf { count -> count > 0 }?.coerceAtMost(10) ?: 10
        add(DetailCell(if (n == 1L) "Largest holder" else "Top $n holders", trade.scouter.app.ui.components.formatPercent(it, signed = false), if (it > 50 && !hud.isTrusted) Amber else Mint))
    }
    hud.gtScore?.takeIf { it.isFinite() }?.let { score ->
        add(
            DetailCell(
                "GT Score",
                String.format(Locale.US, "%.0f / 100", score.coerceIn(0.0, 100.0)),
                when { score >= 70.0 -> Mint; score >= 40.0 -> Amber; else -> Crimson },
            ),
        )
    }
    addAll(extensionCells(hud.extensions, hud.isToken2022 == true, hud.isTrusted))
}

private fun extensionCells(ext: MintExtensions?, isToken2022: Boolean, trusted: Boolean): List<DetailCell> {
    if (!isToken2022 && ext == null) return emptyList()
    if (ext == null) return listOf(DetailCell("Token standard", "Token-2022", TextSecondary))
    val cells = mutableListOf<DetailCell>()
    ext.transferFeeBps?.takeIf { it > 0 }?.let { bps ->
        val pct = String.format(Locale.US, "%.2f%%", bps / 100.0)
        val color = when {
            trusted -> TextPrimary
            bps >= 500 -> Crimson
            else -> Amber
        }
        cells += DetailCell("Transfer fee", pct, color)
    }
    if (ext.permanentDelegate) {
        cells += DetailCell("Permanent delegate", if (trusted) "Issuer" else "Active", if (trusted) TextPrimary else Crimson)
    }
    if (ext.transferHook) {
        cells += DetailCell("Transfer hook", if (trusted) "Issuer" else "Active", if (trusted) TextPrimary else Amber)
    }
    if (ext.defaultFrozen) {
        cells += DetailCell("Default frozen", if (trusted) "Issuer" else "Yes", if (trusted) TextPrimary else Crimson)
    }
    if (cells.isEmpty() && isToken2022) {
        cells += DetailCell("Token standard", "Token-2022 (clean)", Mint)
    }
    return cells
}

/** Active authority is a red flag only on untrusted tokens; stablecoins and xStocks keep theirs. */
private fun authorityCell(label: String, active: Boolean?, trusted: Boolean) = when (active) {
    null -> DetailCell(label, "Unknown", TextMuted)
    false -> DetailCell(label, "Revoked", Mint)
    true -> if (trusted) DetailCell(label, "Active (issuer)") else DetailCell(label, "Active", Crimson)
}
