package trade.scouter.app.sheet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import trade.scouter.app.BuildConfig
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.ChevronGlyph
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.CoinLogo
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.GlassChip
import trade.scouter.app.ui.components.InputTouchArea
import trade.scouter.app.scout.rememberScreenshotPicker
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.MetricStrip
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.Skeleton
import trade.scouter.app.ui.components.Sparkline
import trade.scouter.app.ui.components.StatusBadge
import trade.scouter.app.ui.components.SwipeToTrade
import trade.scouter.app.ui.components.compactLayout
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.hudPriceText
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.components.spokenPrices
import trade.scouter.app.ui.components.tone
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

/** Callbacks from the HUD card. */
class HudActions(
    val onExpand: () -> Unit = {},
    val onPickRow: (Detected) -> Unit = {},
    val onBack: () -> Unit = {},
    val onPickCandidate: (Candidate) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onEditPicks: (() -> Unit)? = null,
)

/** The tone of the HUD's glass for the current state. */
fun hudTone(request: SheetRequest, intel: IntelState): GlassTone =
    if (request.token == null || intel.hud == null) GlassTone.Neutral else statusBadge(intel)?.tone() ?: GlassTone.Neutral

/**
 * The compact HUD card (ref 9), drawn inside its glass by the host. States: clipboard check,
 * empty clipboard, token list, resolving, ambiguous ticker, error, details.
 */
@Composable
fun HudContent(request: SheetRequest, intel: IntelState, list: TokenListState, actions: HudActions, bag: WalletBag? = null) {
    val reducedMotion = rememberReducedMotion()
    Column(
        Modifier
            .fillMaxWidth()
            // A row that arrives late (the bag, a reason line) grows the card instead of jumping it.
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(tween(260, easing = Emphasized)))
            .padding(start = 18.dp, end = 18.dp, top = 16.dp),
    ) {
        if (request.practice) PracticeLabel()
        actions.onEditPicks?.let { QuietAction("Edit picks", it, color = IrisMint) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            HudStates(request, intel, list, actions, bag)
        }
    }
}

/** Which of the HUD's states is showing; a change between them cross-fades. */
private enum class HudPhase { CLIPBOARD, LIST, NOTHING, LOADING, PICKING, ERROR, DETAILS }

private fun hudPhase(request: SheetRequest, intel: IntelState): HudPhase = when {
    request.readClipboard -> HudPhase.CLIPBOARD
    request.listing -> HudPhase.LIST
    request.token == null -> HudPhase.NOTHING
    intel.resolving || (intel.hud == null && intel.loading) -> HudPhase.LOADING
    intel.picking && intel.resolve != null -> HudPhase.PICKING
    intel.error != null && intel.hud == null -> HudPhase.ERROR
    intel.hud != null -> HudPhase.DETAILS
    else -> HudPhase.LOADING
}

/**
 * The HUD's states without padding; the trade sheet reuses them until a token is ready to trade.
 * Skeleton → details is a short cross-fade: the skeleton reserves the details' heights, so the
 * card doesn't jump when the data lands.
 */
@Composable
fun HudStates(request: SheetRequest, intel: IntelState, list: TokenListState, actions: HudActions, bag: WalletBag? = null) {
    val reducedMotion = rememberReducedMotion()
    AnimatedContent(
        targetState = hudPhase(request, intel),
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(tween(200, delayMillis = 60)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false) { _, _ -> tween(240, easing = Emphasized) }
            }
        },
        label = "hud",
    ) { phase ->
        Column(Modifier.fillMaxWidth()) {
            when (phase) {
                HudPhase.CLIPBOARD -> HudSkeleton("Checking your clipboard…")
                HudPhase.LIST -> if (list.comparison != null) {
                    if (list.nested) BackButton(actions.onBack)
                    CompareTokens(list.comparison, request, list, actions)
                } else TokenList(request, list, actions)
                HudPhase.NOTHING -> NothingToScout(request, actions.onSearch)
                HudPhase.LOADING -> HudSkeleton(queryLabel(request.token), showBack = request.tokens.size > 1, onBack = actions.onBack)
                HudPhase.PICKING -> intel.resolve?.let { CandidatePicker(it, request.tokens.size > 1, actions) }
                HudPhase.ERROR -> HudError(queryLabel(request.token), intel.error.orEmpty(), request.tokens.size > 1, actions)
                HudPhase.DETAILS -> HudDetails(request, intel, actions, bag, list.comparison != null)
            }
        }
    }
}

@Composable
private fun ColumnScope.HudDetails(request: SheetRequest, intel: IntelState, actions: HudActions, bag: WalletBag?, comparing: Boolean) {
    val hud = intel.hud ?: return
    val badge = statusBadge(intel)
    val change = hud.change.h24
    TokenHeader(
        symbol = displaySymbol(hud.symbol ?: intel.selected?.symbol),
        name = hud.name ?: intel.selected?.name,
        image = intel.selected?.icon ?: hud.image,
        badge = badge,
        xStock = showsXStockTag(intel),
        onBack = actions.onBack.takeIf { request.tokens.size > 1 },
    )
    if (BuildConfig.HAS_SCANNER) MintDisclosure(hud.mint) else ResultMint(intel)
    IdentityNote(intel, actions.onRetry, actions.onSearch, actions.onBack.takeIf { comparing })
    if (hud.stale) Text("Delayed market data", style = HudType.Label, color = Amber)
    val compact = compactLayout()
    if (hud.priceUsd == null || hud.topPool == null || hud.stale) {
        Text(poolLabel(hud), style = HudType.BodyStrong, color = TextPrimary)
        val fallbackPrice = hud.priceUsd?.let(::hudPriceText)
        if (fallbackPrice != null) {
            BasicText(
                fallbackPrice,
                Modifier.spokenPrices(fallbackPrice),
                style = HudType.Body.copy(color = TextSecondary),
                maxLines = 1,
            )
        } else {
            Text("Price unavailable", style = HudType.Body, color = TextSecondary)
        }
        QuietAction("Retry market data", actions.onRetry, color = Mint)
    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val price = hudPriceText(hud.priceUsd)
            BasicText(
                price,
                Modifier.fillMaxWidth().spokenPrices(price),
                style = HudType.Price.copy(color = Color.White, letterSpacing = (-1).sp),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(14.sp, HudType.Price.fontSize, 1.sp),
            )
            if (change?.isFinite() == true) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(signedPercent(change), style = HudType.Change, color = changeColor(change))
                    Spacer(Modifier.width(6.dp))
                    Text("24h", style = HudType.Label, color = TextSecondary)
                }
            }
        }
        Sparkline(
            sparkValues(hud),
            changeColor(change),
            Modifier.padding(start = 10.dp, end = 6.dp).size(width = if (compact) 64.dp else 103.dp, height = 46.dp),
        )
    }
    Spacer(Modifier.height(18.dp))
    MetricStrip(hudMetrics(hud))
    bagLine(bag, hud.symbol ?: intel.selected?.symbol)?.let { line ->
        Spacer(Modifier.height(8.dp))
        BagRow(line)
    }
    reasonLine(intel)?.let { reason ->
        Spacer(Modifier.height(10.dp))
        ReasonLine(reason, if (badge == BadgeKind.COPYCAT || badge == BadgeKind.CAUTION) Amber else Coral)
    }
    if (BuildConfig.HAS_SCANNER) Spacer(Modifier.height(18.dp)) else ResultChecks(intel, request.practice)
    val loud = badge == BadgeKind.DANGER || badge == BadgeKind.COPYCAT_DANGER || badge == BadgeKind.COPYCAT || badge == BadgeKind.CAUTION
    if (request.practice) {
        if (BuildConfig.HAS_SCANNER) PrimaryCta("Practice swap", actions.onExpand)
        else PrimaryCta("Practice swap", actions.onExpand, accent = trade.scouter.app.ui.theme.VioletText)
    } else SwipeToTrade(
        label = if (!BuildConfig.HAS_SCANNER) "View chart & quote" else if (loud) "Swipe to review" else "Swipe to trade",
        tone = if (loud) badge.tone() else GlassTone.Verified,
        onComplete = actions.onExpand,
    )
    Spacer(Modifier.height(10.dp))
    CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally))
}

/**
 * "Your bag  2.557 JUP · $0.49  −$0.01 (−1.4%)", in the metric strip's type. Numbers are never
 * ellipsized: a piece that doesn't fit on the line wraps whole to the next one, and the P&L,
 * when it wraps, sits right-aligned under the holding.
 */
@Composable
internal fun BagRow(line: BagLine) {
    Layout(
        content = {
            Text("Your bag", style = HudType.Label, color = TextMuted, maxLines = 1, softWrap = false)
            Text(line.holding, style = HudType.Label, color = TextPrimary, maxLines = 1, softWrap = false)
            if (line.pnl != null || line.stale) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    line.pnl?.let { Text(it, style = HudType.Label, color = line.pnlColor, maxLines = 1, softWrap = false) }
                    if (line.stale) {
                        if (line.pnl != null) Spacer(Modifier.width(6.dp))
                        Text("delayed", style = HudType.Caption, color = TextMuted, maxLines = 1, softWrap = false)
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = 8.dp.roundToPx()
        val lineGap = 3.dp.roundToPx()
        val placeables = measurables.map { it.measure(Constraints(maxWidth = width)) }
        // Flow left to right; a piece that doesn't fit starts a new line. The P&L (last) right-aligns when it wraps.
        val positions = ArrayList<Pair<Int, Int>>(placeables.size)
        var x = 0
        var y = 0
        var lineHeight = 0
        placeables.forEachIndexed { i, p ->
            val start = if (x == 0) 0 else x + gap
            if (x > 0 && start + p.width > width) {
                y += lineHeight + lineGap
                lineHeight = 0
                val wrapX = if (i == placeables.lastIndex && i >= 2) width - p.width else 0
                positions += wrapX to y
                x = wrapX + p.width
            } else {
                positions += start to y
                x = start + p.width
            }
            lineHeight = maxOf(lineHeight, p.height)
        }
        layout(width, y + lineHeight) {
            placeables.forEachIndexed { i, p -> p.placeRelative(positions[i].first, positions[i].second) }
        }
    }
}

/** Symbol · name, the status badge, and the optional back chevron and xStock tag. */
@Composable
fun TokenHeader(
    symbol: String?,
    name: String?,
    image: String?,
    badge: BadgeKind?,
    xStock: Boolean,
    onBack: (() -> Unit)?,
    pairQuote: String? = null,
) {
    val stackTags = compactLayout() && (xStock || onBack != null || (symbol?.length ?: 0) > 6)
    @Composable
    fun Tags() {
        if (xStock) {
            StatusBadge(BadgeKind.XSTOCK)
            Spacer(Modifier.width(6.dp))
        }
        if (badge != null) StatusBadge(badge)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) BackButton(onBack)
        TokenLogo(image, symbol, 34)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            BasicText(
                if (pairQuote != null) "${symbol ?: "?"} / $pairQuote" else symbol ?: "?",
                style = HudType.Title.copy(color = TextPrimary),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(12.sp, HudType.Title.fontSize, 1.sp),
                overflow = TextOverflow.Ellipsis,
            )
            if (!name.isNullOrBlank() && !name.equals(symbol, ignoreCase = true)) {
                Spacer(Modifier.height(2.dp))
                Text(name, style = HudType.Label, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (stackTags) {
                Spacer(Modifier.height(5.dp))
                Row { Tags() }
            }
        }
        if (!stackTags) {
            Spacer(Modifier.width(6.dp))
            Tags()
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    Box(
        Modifier
            .padding(end = 6.dp)
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .clickable(role = Role.Button, onClick = onBack)
            .semantics { contentDescription = "Back to the list" },
        contentAlignment = Alignment.Center,
    ) {
        ChevronGlyph(TextSecondary, Modifier.size(width = 7.dp, height = 12.dp), flip = true, stroke = 1.8.dp)
    }
}

@Composable
fun TokenLogo(image: String?, symbol: String?, sizeDp: Int) {
    CoinLogo(image, symbol, sizeDp.dp)
}

@Composable
fun ReasonLine(text: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().background(color.copy(alpha = 0.09f), RoundedCornerShape(12.dp)).padding(11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 5.dp).size(6.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(text, style = HudType.Value, color = color)
    }
}

/** Reserve space for the token, price, chart and metrics while the data loads. */
@Composable
private fun ColumnScope.HudSkeleton(title: String, showBack: Boolean = false, onBack: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (showBack) BackButton(onBack)
        Skeleton(Modifier.size(34.dp), CircleShape)
        Spacer(Modifier.width(8.dp))
        Text(title, Modifier.weight(1f), style = HudType.Symbol, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Placeholder(RoundedCornerShape(6.dp)) { StatusBadge(BadgeKind.VERIFIED) }
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Placeholder(Modifier.fillMaxWidth(0.85f)) { BasicText("$0.00", style = HudType.Price, maxLines = 1) }
            Spacer(Modifier.height(4.dp))
            Placeholder { Text("+0.00% 24h", style = HudType.Change, maxLines = 1) }
        }
        Skeleton(Modifier.size(width = 86.dp, height = 46.dp))
    }
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) { Skeleton(Modifier.weight(1f).height(36.dp)) }
    }
    Spacer(Modifier.height(18.dp))
    Skeleton(Modifier.fillMaxWidth().height(52.dp), CircleShape)
    Spacer(Modifier.height(10.dp))
    CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally))
}

/** A skeleton bar exactly as tall as [content] would be: the content is laid out but not drawn. */
@Composable
fun Placeholder(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(6.dp), content: @Composable () -> Unit) {
    Box(modifier) {
        Box(Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { }) { content() }
        Skeleton(Modifier.matchParentSize(), shape)
    }
}

@Composable
private fun Placeholder(shape: Shape, content: @Composable () -> Unit) = Placeholder(Modifier, shape, content)

@Composable
private fun HudError(title: String, message: String, showBack: Boolean, actions: HudActions) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showBack) BackButton(actions.onBack)
        Text(title, style = HudType.Symbol, color = TextPrimary)
    }
    Spacer(Modifier.height(10.dp))
    Text(message, style = HudType.Body, color = TextSecondary)
    Spacer(Modifier.height(14.dp))
    GlassChip("Retry", selected = false, onClick = actions.onRetry, role = if (BuildConfig.HAS_SCANNER) Role.RadioButton else Role.Button)
}

/** Empty clipboard, search or share with nothing in it: explain why, and offer a search. */
@Composable
private fun NothingToScout(request: SheetRequest, onSearch: (String) -> Unit) {
    val source = request.source
    val isClipboard = source == SheetRequest.SOURCE_CLIPBOARD
    if (!BuildConfig.HAS_SCANNER) {
        val issue = request.issue ?: InputIssue.TEXT
        Text(issue.title, style = HudType.Symbol, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            if (isClipboard && issue == InputIssue.TEXT) "Copy a ticker or full mint and try again. Sensitive clips are skipped."
            else issue.detail,
            style = HudType.Body, color = TextSecondary,
        )
        Spacer(Modifier.height(14.dp))
        SearchField(onSearch)
        QuietAction("Choose screenshot", rememberScreenshotPicker(), color = Mint)
        return
    }
    val isSearch = source == SheetRequest.SOURCE_SEARCH
    Text(
        when {
            isClipboard -> "Nothing to scout"
            isSearch -> "Not a valid ticker or address"
            else -> "No token found"
        },
        style = HudType.Symbol,
        color = TextPrimary,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        when {
            isClipboard && !BuildConfig.HAS_SCANNER ->
                "Copy a ticker or mint, then tap Quick Scout again. Clips marked sensitive are skipped."
            isClipboard -> "Copy a contract address or \$TICKER, then tap the handle."
            source == SheetRequest.SOURCE_SELECTION -> "Select a ticker or a full Solana address. You can also search here."
            isSearch -> "Enter a Solana mint address (32–44 base58 characters) or a ticker like \$BONK or \$TSLAx."
            else -> "A post link doesn’t include its text. Share selected text to Scouter or paste a \$TICKER or token address here."
        },
        style = HudType.Body,
        color = TextMuted,
    )
    Spacer(Modifier.height(14.dp))
    SearchField(onSearch)
}

@Composable
fun SearchField(onSearch: (String) -> Unit, initial: String = "") {
    var input by if (BuildConfig.HAS_SCANNER) rememberSaveable { mutableStateOf("") } else remember(initial) { mutableStateOf(initial) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var invalid by remember { mutableStateOf(false) }
    val submit = {
        val trimmed = input.trim()
        if (trimmed.isNotEmpty()) {
            val valid = if (BuildConfig.HAS_SCANNER) trade.scouter.app.scanner.TokenExtractor.extract(searchQuery(trimmed)).isNotEmpty()
            else selectedTokens(input).isNotEmpty()
            if (valid) {
                invalid = false
                if (!BuildConfig.HAS_SCANNER) focus.clearFocus()
                onSearch(trimmed)
            } else {
                invalid = true
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().glassInset(CircleShape).padding(start = 16.dp, end = 5.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (input.isEmpty()) Text("\$TICKER or contract address", style = HudType.Body, color = TextMuted)
                BasicTextField(
                    value = input,
                    onValueChange = {
                        input = if (BuildConfig.HAS_SCANNER) it.take(64) else it
                        invalid = false
                    },
                    singleLine = true,
                    textStyle = HudType.Body.copy(color = TextPrimary),
                    cursorBrush = SolidColor(Mint),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    decorationBox = { InputTouchArea(it) },
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = "Token ticker or contract address"
                        if (!BuildConfig.HAS_SCANNER && invalid) error(inputIssue(input).detail)
                    },
                )
            }
            GlassChip(
                "Scout", selected = input.isNotBlank(), onClick = submit, modifier = Modifier.heightIn(min = 38.dp),
                role = if (BuildConfig.HAS_SCANNER) Role.RadioButton else Role.Button,
            )
        }
        if (invalid) {
            Text(
                if (BuildConfig.HAS_SCANNER) "Enter a 2–12 character ticker or a valid Solana mint address." else inputIssue(input).detail,
                Modifier.padding(top = 6.dp, start = 4.dp),
                style = HudType.Caption,
                color = Amber,
            )
        }
    }
}

/** First step for several tokens: one row each, resolved progressively, then priced in one batch. */
@Composable
private fun ColumnScope.TokenList(request: SheetRequest, list: TokenListState, actions: HudActions) {
    // The rows, not the raw detections: `$JUP` and JUP's own address are one token.
    Text(listHeader(list.rows.size, request.source), style = HudType.Title, color = TextPrimary)
    Spacer(Modifier.height(2.dp))
    Text("Select a token to check its price and risk.", style = HudType.Label, color = TextSecondary)
    Spacer(Modifier.height(8.dp))
    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
        list.rows.forEachIndexed { i, row ->
            if (i > 0) GlassDivider()
            TokenRowItem(row, list.pricesLoaded, actions.onPickRow)
        }
    }
    Spacer(Modifier.height(8.dp))
    if (list.delayed) Text("Prices delayed or unavailable", style = HudType.Label, color = Amber)
    if (list.delayed || list.rows.any { it.failed }) QuietAction("Retry", actions.onRetry, color = Mint)
    CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally))
}

@Composable
internal fun IdentityNote(intel: IntelState, onRetry: () -> Unit, onSearch: (String) -> Unit, compare: (() -> Unit)?) {
    if (intel.verificationFailed) {
        Text("Couldn’t verify with Jupiter", style = HudType.Label, color = Amber)
        QuietAction("Retry verification", onRetry, color = Mint)
    }
    if (compare != null && intel.isCopycat) {
        QuietAction("Compare mints", compare, color = Mint)
    } else if (intel.selected?.scouterCheck != Verification.VERIFIED && intel.hud?.isTrusted != true) {
        val symbol = displaySymbol(intel.selected?.symbol ?: intel.hud?.symbol)
        if (symbol != null && symbol.matches(Regex("[a-zA-Z][a-zA-Z0-9]{1,11}"))) {
            QuietAction("Search \$$symbol", { onSearch(symbol) }, color = Mint)
        }
    }
}

@Composable
private fun TokenRowItem(row: TokenRow, pricesLoaded: Boolean, onPick: (Detected) -> Unit) {
    val c = row.candidate
    val symbol = displaySymbol(c?.symbol) ?: (row.token as? Detected.Cashtag)?.symbol
    val isMint = row.token is Detected.Mint
    val stackBadge = compactLayout() || (symbol?.length ?: 0) > 6
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedRow)
            .clickable(enabled = !row.resolving, role = Role.Button) { onPick(row.token) }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.resolving) Skeleton(Modifier.size(36.dp), CircleShape) else TokenLogo(c?.icon, symbol, 36)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            // A contract address shows under its resolved symbol, so "$TSLAx" next to "$TSLAx"
            // reads as the same ticker with two very different badges.
            val ca = (row.token as? Detected.Mint)?.address?.let { "CA " + it.shortAddress() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        symbol != null -> "$$symbol"
                        ca != null -> ca
                        else -> "?"
                    },
                    Modifier.weight(1f, fill = false),
                    style = AppType.BodyStrong,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!stackBadge) rowBadge(c)?.let {
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(it)
                }
            }
            Spacer(Modifier.height(3.dp))
            when {
                row.resolving -> Skeleton(Modifier.size(width = 110.dp, height = 10.dp))
                row.failed -> Text(listOfNotNull(ca?.takeIf { symbol != null }, "Couldn’t verify").joinToString(" · "), style = HudType.Caption, color = Amber)
                c == null -> Text(if (isMint) "Unknown to Jupiter" else "Choose a match", style = HudType.Caption, color = TextMuted)
                else -> Text(
                    listOfNotNull(if (isMint && symbol != null) ca else null, c.name).joinToString(" · "),
                    style = HudType.Caption.copy(fontFeatureSettings = "tnum"),
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (stackBadge) rowBadge(c)?.let {
                Spacer(Modifier.height(5.dp))
                StatusBadge(it)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (!pricesLoaded && row.mint != null) {
                Skeleton(Modifier.size(width = 64.dp, height = 12.dp))
                Spacer(Modifier.height(5.dp))
                Skeleton(Modifier.size(width = 40.dp, height = 10.dp))
            } else if (row.priceUsd?.isFinite() == true) {
                val price = hudPriceText(row.priceUsd)
                Text(price, Modifier.spokenPrices(price), style = HudType.ValueStrong, color = TextPrimary, maxLines = 1)
                if (row.change24h?.isFinite() == true) {
                    Spacer(Modifier.height(3.dp))
                    Text(signedPercent(row.change24h), style = HudType.Caption.copy(fontFeatureSettings = "tnum"), color = changeColor(row.change24h))
                }
            } else if (row.mint != null && !row.failed) {
                Text("No price", style = HudType.Caption, color = TextMuted)
            }
        }
    }
}

private val RoundedRow = RoundedCornerShape(10.dp)

/** An ambiguous ticker: the real candidates first, copycats behind a toggle. */
@Composable
fun ColumnScope.CandidatePicker(resolve: ResolveResponse, showBack: Boolean, actions: HudActions) {
    if (!BuildConfig.HAS_SCANNER) {
        StandardCandidates(resolve, showBack, actions)
        return
    }
    var showClones by remember { mutableStateOf(false) }
    val (clones, others) = resolve.candidates.partition { it.scouterCheck == Verification.COPYCAT }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showBack) BackButton(actions.onBack)
        Text("Which \$${resolve.query.value.removePrefix("$")}?", style = HudType.Symbol, color = TextPrimary)
    }
    Spacer(Modifier.height(2.dp))
    Text(
        if (resolve.clonesFiltered > 0) "${resolve.clonesFiltered} possible copycats hidden" else "Check the mint before choosing.",
        style = HudType.Caption,
        color = if (resolve.clonesFiltered > 0) Amber else TextMuted,
    )
    Spacer(Modifier.height(6.dp))
    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
        if (resolve.candidates.isEmpty()) Text("No matches.", style = HudType.Body, color = TextMuted)
        (others + if (showClones) clones else emptyList()).forEachIndexed { i, candidate ->
            if (i > 0) GlassDivider()
            CandidateRow(candidate, actions.onPickCandidate)
        }
        if (clones.isNotEmpty()) {
            Text(
                if (showClones) "Hide copycats" else "Show ${clones.size} copycats",
                Modifier.clip(RoundedRow).clickable { showClones = !showClones }.padding(vertical = 10.dp),
                style = HudType.Label,
                color = TextSecondary,
            )
        }
    }
    if (resolve.partial) {
        Text("Jupiter is unavailable. Showing Scouter’s built-in list.", style = HudType.Caption, color = TextMuted)
        QuietAction("Retry verification", actions.onRetry, color = Mint)
    } else if (resolve.candidates.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text("Liquidity by Jupiter", Modifier.align(Alignment.CenterHorizontally), style = HudType.Caption, color = TextMuted)
    }
}

@Composable
private fun ColumnScope.StandardCandidates(resolve: ResolveResponse, showBack: Boolean, actions: HudActions) {
    val symbol = resolve.query.value.removePrefix("$")
    var showClones by remember(resolve.query) { mutableStateOf(false) }
    val (clones, visible) = resolve.candidates.partition { it.scouterCheck == Verification.COPYCAT }
    val (exact, similar) = visible.partition { normalizedSymbol(it.symbol) == normalizedSymbol(symbol) }
    val missing = exact.isEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showBack) BackButton(actions.onBack)
        Text(
            when {
                resolve.partial && missing -> "Verification unavailable"
                resolve.candidates.isEmpty() -> "No matches for \$$symbol"
                missing -> "No exact match for \$$symbol"
                else -> "Which \$$symbol?"
            },
            style = HudType.Symbol, color = TextPrimary,
        )
    }
    if (resolve.partial) {
        Text("Only Scouter’s reference list is available.", style = HudType.Body, color = TextSecondary)
        QuietAction("Retry verification", actions.onRetry, color = Mint)
    }
    if (missing) {
        Spacer(Modifier.height(12.dp))
        SearchField(actions.onSearch, symbol)
        if (resolve.candidates.isEmpty()) QuietAction("Choose screenshot", rememberScreenshotPicker(), color = Mint)
    } else {
        Text("Check the mint before choosing.", style = HudType.Caption, color = TextSecondary)
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
        exact.forEach { CandidateRow(it, actions.onPickCandidate) }
        if (similar.isNotEmpty()) {
            Text("Similar names", Modifier.padding(top = 12.dp), style = HudType.Label, color = Amber)
            Text("These symbols differ from \$$symbol.", style = HudType.Caption, color = TextSecondary)
            similar.forEach { CandidateRow(it, actions.onPickCandidate) }
        }
        if (clones.isNotEmpty()) {
            QuietAction(
                if (showClones) "Hide possible copycats" else "Show ${clones.size} possible copycats",
                { showClones = !showClones }, color = Amber,
            )
            if (showClones) clones.forEach { CandidateRow(it, actions.onPickCandidate) }
        }
    }
    if (resolve.candidates.isNotEmpty()) Text("Liquidity by Jupiter", style = HudType.Caption, color = TextMuted)
}

@Composable
private fun CandidateRow(candidate: Candidate, onPick: (Candidate) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedRow).clickable { onPick(candidate) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TokenLogo(candidate.icon, candidate.symbol, 28)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${displaySymbol(candidate.symbol) ?: "?"} · ${candidate.name}", style = HudType.BodyStrong, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${candidate.mint.shortAddress()} · liq ${formatCompactUsd(candidate.liquidityUsd)}",
                style = HudType.Caption.copy(fontFeatureSettings = "tnum"),
                color = TextMuted,
            )
        }
        rowBadge(candidate)?.let { StatusBadge(it) }
    }
}
