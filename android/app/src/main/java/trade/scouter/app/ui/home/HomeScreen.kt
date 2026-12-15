package trade.scouter.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import trade.scouter.app.BuildConfig
import trade.scouter.app.R
import trade.scouter.app.WalletUiState
import trade.scouter.app.ui.components.ArrowGlyph
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.ControlGlyph
import trade.scouter.app.ui.components.ControlIcon
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.GlassSwitch
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.ScouterLogo
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.compactLayout
import trade.scouter.app.ui.components.formatCompactUsd
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.horizon
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.sheet.InputIssue
import trade.scouter.app.sheet.inputIssue
import trade.scouter.app.sheet.selectedTokens
import trade.scouter.app.sheet.formatBagAmount
import trade.scouter.app.sheet.formatBagUsd
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.Violet
import trade.scouter.app.ui.theme.VioletText
import trade.scouter.app.wallet.LocalWalletKind
import trade.scouter.app.wallet.WalletKind

@Composable
fun HomeScreen(
    setup: SetupState,
    setupActions: SetupActions,
    wallet: WalletUiState,
    onConnect: () -> Unit,
    onSignIn: () -> Unit,
    onDisconnect: () -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSandbox: (() -> Unit)? = null,
) {
    var showWallet by rememberSaveable { mutableStateOf(false) }
    GlassScreen(modifier) {
        Column(Modifier.fillMaxWidth().horizon(home = true)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ScouterLogo(Modifier.height(32.dp))
                Spacer(Modifier.weight(1f))
                if (BuildConfig.HAS_SCANNER && onOpenSandbox != null) {
                    SmallGlassButton("Try the pill", onOpenSandbox)
                } else if (!BuildConfig.HAS_SCANNER) {
                    val label = when {
                        showWallet -> "Hide wallet"
                        wallet.address != null -> wallet.address.shortAddress()
                        else -> "Wallet"
                    }
                    SmallGlassButton(label, { showWallet = !showWallet },
                        spokenLabel = if (wallet.address != null) "Connected wallet, $label" else null)
                }
            }
            Spacer(Modifier.height(26.dp))
            SearchCard(onSearch)
            Spacer(Modifier.height(22.dp))
        }
        if (!BuildConfig.HAS_SCANNER && showWallet) {
            WalletCard(wallet, onConnect, onSignIn, onDisconnect)
            Spacer(Modifier.height(18.dp))
        }
        EditionHome(setup, setupActions) {
            if (BuildConfig.HAS_SCANNER) WalletCard(wallet, onConnect, onSignIn, onDisconnect)
        }
    }
}

/** The pill's live state with its switch. Toggles show what is running, never a blocked wish. */
@Composable
internal fun PillCard(setup: SetupState, actions: SetupActions) {
    val on = setup.pillOn
    GlassPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!compactLayout()) {
                if (on && setup.scanOn) {
                    Image(
                        painterResource(R.drawable.spotted_scope),
                        contentDescription = null,
                        modifier = Modifier.size(width = 82.dp, height = 64.dp),
                    )
                } else {
                    ControlIcon(ControlGlyph.Pill)
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        !on -> "Floating pill"
                        setup.scanOn -> "Scanner active"
                        else -> "Clipboard mode"
                    },
                    style = AppType.CardTitle,
                    color = if (on) IrisMint else TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(pillBody(setup), style = AppType.Body, color = TextSecondary)
            }
            Spacer(Modifier.width(12.dp))
            GlassSwitch(
                checked = on,
                onCheckedChange = { actions.requestPill(setup, it) },
                modifier = Modifier.semantics { contentDescription = "Floating pill" },
            )
        }
        if (!setup.grants.overlay) {
            Spacer(Modifier.height(12.dp))
            SmallGlassButton("Open setup guide", actions.onOpenWalkthrough)
        } else if (on && setup.hasScanner && !setup.scanOn) {
            Spacer(Modifier.height(12.dp))
            Text(SCANNER_PRIVACY_NOTE, style = HudType.Label, color = TextSecondary)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (setup.grants.scanner) {
                    SmallGlassButton("Enable scanning", { actions.onScanChange(true) })
                } else {
                    SmallGlassButton("Open Accessibility", { actions.onOpenAccessibility() })
                    SmallGlassButton("Visual guide", actions.onOpenWalkthrough)
                }
            }
        }
    }
}

private fun pillBody(setup: SetupState): String = when {
    !setup.grants.overlay -> "Allow Scouter to display over other apps to use the pill."
    setup.pillOn && setup.scanOn -> "Detecting tokens in X and Telegram."
    setup.pillOn -> "Copy a token address or \$TICKER, then tap the pill."
    else -> "Turn it on to check tokens without leaving your feed or chat."
}

@Composable
fun WalletCard(
    state: WalletUiState,
    onConnect: () -> Unit,
    onSignIn: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val walletKind = LocalWalletKind.current
    GlassPanel {
        if (state.address == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ControlIcon(ControlGlyph.Wallet)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Wallet", style = AppType.CardTitle, color = TextPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text("Only needed for live swaps.", style = AppType.Body, color = TextSecondary)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (walletKind == WalletKind.SEED_VAULT) {
                SeekerConnectButton(onClick = onConnect, modifier = Modifier.fillMaxWidth(), enabled = !state.isLoading)
            } else {
                // Seeker Connect's own button says "Connect with Seeker"; elsewhere any Solana wallet answers.
                PrimaryCta("Connect wallet", onConnect, enabled = !state.isLoading, accent = IrisMint)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Wallet", style = AppType.CardTitle, color = TextPrimary)
                Spacer(Modifier.weight(1f))
                if (state.hasSgt) {
                    TagBadge("Seeker SGT", VioletText, Modifier.semantics { contentDescription = "Seeker Genesis Token verified" })
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    if (state.signedIn) "Signed in" else "Connected",
                    style = HudType.ValueStrong,
                    color = IrisMint,
                )
            }
            Spacer(Modifier.height(16.dp))
            val skr = state.skrDomain?.takeIf { it.isNotBlank() }
            val compact = compactLayout()
            Row(verticalAlignment = Alignment.CenterVertically) {
                AddressMark(state.address, skr, state.hasSgt)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        walletDisplayName(state.address, skr),
                        style = AppType.Symbol,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        when {
                            skr != null -> state.address.shortAddress()
                            state.signedIn -> "Signed in with Solana"
                            else -> walletKind.connectedCaption
                        },
                        style = HudType.Label,
                        color = TextMuted,
                        maxLines = 1,
                    )
                }
                if (!compact) {
                    Spacer(Modifier.width(8.dp))
                    SmallGlassButton("Disconnect", onDisconnect, enabled = !state.isLoading)
                }
            }
            if (compact) {
                Spacer(Modifier.height(12.dp))
                SmallGlassButton("Disconnect", onDisconnect, enabled = !state.isLoading)
            }
            state.portfolio?.let { port ->
                if (port.totalValueUsd != null || port.solBalance != null || port.usdcBalance != null) {
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.fillMaxWidth().glassInset(RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Solana portfolio", style = HudType.Caption, color = TextMuted)
                            Spacer(Modifier.weight(1f))
                            port.totalHoldings?.let { n ->
                                Text("$n ${if (n == 1) "token" else "tokens"}", style = HudType.Caption, color = TextMuted)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            port.totalValueUsd?.let { total ->
                                Text(
                                    if (total >= 10_000.0) formatCompactUsd(total) else formatBagUsd(total),
                                    style = AppType.Symbol,
                                    color = TextPrimary,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            val parts = buildList {
                                port.solBalance?.let { add("${formatBagAmount(it)} SOL") }
                                port.usdcBalance?.let { add("${formatBagAmount(it)} USDC") }
                            }
                            if (parts.isNotEmpty()) {
                                Text(parts.joinToString(" · "), style = HudType.Label, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        CoinGeckoAttribution(suffix = if (port.stale) "Delayed" else null)
                    }
                }
            }
            if (!state.signedIn) {
                Spacer(Modifier.height(16.dp))
                PrimaryCta("Sign in with Solana", onSignIn, enabled = !state.isLoading, accent = IrisMint)
            }
        }
        state.message?.let {
            Text(it, Modifier.padding(top = 12.dp), style = AppType.Body, color = TextSecondary)
        }
    }
}

/** Shows the wallet's `.skr` name when resolved, otherwise the shortened address. */
internal fun walletDisplayName(address: String, skrDomain: String?): String =
    skrDomain?.trim()?.takeIf { it.isNotEmpty() } ?: address.shortAddress()

/** Two-character monogram: from the `.skr` label when known, otherwise the first two chars of the address. */
internal fun walletMonogram(address: String, skrDomain: String?): String {
    val label = skrDomain?.trim()?.removeSuffix(".skr")?.trim()?.takeIf { it.isNotEmpty() }
    return label?.take(2)?.uppercase() ?: address.take(2)
}

/** Monogram for the connected wallet; subtly violet-tinted when a Seeker Genesis Token is verified. */
@Composable
private fun AddressMark(address: String, skrDomain: String? = null, hasSgt: Boolean = false) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (hasSgt) Brush.linearGradient(listOf(Violet.copy(alpha = 0.4f), SurfaceRaised))
                else Brush.linearGradient(listOf(Color(0xFF244A4F), Color(0xFF2D2845))),
            )
            .border(1.dp, if (hasSgt) VioletText.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            walletMonogram(address, skrDomain),
            style = HudType.ValueStrong,
            color = if (hasSgt) VioletText else IrisMint,
        )
    }
}

@Composable
private fun SearchCard(onSearch: (String) -> Unit) {
    var input by if (BuildConfig.HAS_SCANNER) rememberSaveable { mutableStateOf("") } else remember { mutableStateOf("") }
    var issue by remember { mutableStateOf<InputIssue?>(null) }
    val ready = input.isNotBlank()
    var focused by remember { mutableStateOf(false) }
    val duration = if (rememberReducedMotion()) 0 else 180
    val edge by animateColorAsState(
        if (focused) IrisMint else Color(0xFF576475),
        animationSpec = tween(duration),
        label = "Search focus",
    )
    val action by animateColorAsState(
        if (ready) IrisMint else Color(0xFF29323E),
        animationSpec = tween(duration),
        label = "Search ready",
    )
    val focus = LocalFocusManager.current
    val submit = {
        if (ready) {
            focus.clearFocus()
            if (!BuildConfig.HAS_SCANNER && selectedTokens(input).isEmpty()) {
                issue = inputIssue(input)
            } else {
                onSearch(input.trim())
            }
        }
    }
    Column {
        Text("Check a token", Modifier.semantics { heading() }, style = AppType.ScreenTitle, color = Color.White)
        Spacer(Modifier.height(19.dp))
        val shape = RoundedCornerShape(21.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(shape)
                .background(Color(0xF910141D))
                .border(1.dp, Brush.linearGradient(listOf(edge, edge.copy(alpha = 0.48f), edge)), shape)
                .padding(start = 19.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val searchTint = if (focused) IrisMint else TextSecondary
            Canvas(Modifier.size(20.dp)) {
                val radius = size.width * 0.335f
                val stroke = 1.8.dp.toPx()
                drawCircle(searchTint, radius, Offset(size.width * 0.405f, size.height * 0.405f), style = Stroke(stroke))
                drawLine(searchTint, Offset(size.width * 0.65f, size.height * 0.65f),
                    Offset(size.width * 0.92f, size.height * 0.92f), stroke, StrokeCap.Round)
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (input.isEmpty()) {
                    Text(
                        if (compactLayout()) "Ticker or address" else "Ticker or token address",
                        style = AppType.Lede,
                        color = TextSecondary,
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = { input = it; issue = null },
                    modifier = Modifier.fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .semantics {
                            contentDescription = "Token ticker or address"
                            issue?.let { error(it.detail) }
                        }
                        .padding(vertical = 14.dp),
                    singleLine = true,
                    textStyle = AppType.Body.copy(fontSize = HudType.Cta.fontSize, color = TextPrimary),
                    cursorBrush = SolidColor(IrisMint),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
            }
            if (input.isNotEmpty()) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .clickable(role = Role.Button) { input = ""; issue = null }
                        .semantics { contentDescription = "Clear search" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", style = AppType.Body.copy(fontSize = 24.sp, lineHeight = 26.sp), color = TextSecondary)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(action)
                    .clickable(enabled = ready, role = Role.Button, onClick = submit)
                    .semantics { contentDescription = "Check token" },
                contentAlignment = Alignment.Center,
            ) {
                ArrowGlyph(if (ready) OnMint else TextSecondary, Modifier.size(width = 15.dp, height = 12.dp))
            }
        }
        issue?.let {
            Spacer(Modifier.height(14.dp))
            Text(it.title, style = AppType.BodyStrong, color = TextPrimary)
            Text(it.detail, style = AppType.Body, color = TextSecondary)
        }
    }
}

@Preview
@Composable
private fun HomeDisconnectedPreview() {
    ScouterTheme { HomeScreen(SetupState(hasScanner = false), SetupActions(), WalletUiState(), {}, {}, {}, {}) }
}

@Preview
@Composable
private fun HomeConnectedPreview() {
    ScouterTheme {
        HomeScreen(
            SetupState(hasScanner = false, onboardingDismissed = true),
            SetupActions(),
            WalletUiState(address = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"),
            {}, {}, {}, {},
        )
    }
}

@Preview
@Composable
private fun HomeSeekerIdentityPreview() {
    ScouterTheme {
        HomeScreen(
            SetupState(hasScanner = false, onboardingDismissed = true),
            SetupActions(),
            WalletUiState(
                address = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU",
                signedIn = true,
                hasSgt = true,
                skrDomain = "alice.skr",
            ),
            {}, {}, {}, {},
        )
    }
}
