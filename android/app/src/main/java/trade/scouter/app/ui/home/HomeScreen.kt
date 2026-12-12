package trade.scouter.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import trade.scouter.app.WalletUiState
import trade.scouter.app.ui.components.ArrowGlyph
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.GlassSwitch
import trade.scouter.app.ui.components.PillMark
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.ScouterLogo
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextFaint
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
) {
    GlassScreen(modifier) {
        Header()
        val gap = Modifier.height(14.dp)
        if (setup.showOnboarding) {
            SetupCard(setup, setupActions)
            Spacer(gap)
        }
        PillCard(setup, setupActions)
        Spacer(gap)
        SearchCard(onSearch)
        Spacer(gap)
        WalletCard(wallet, onConnect, onSignIn, onDisconnect)
    }
}

@Composable
private fun Header() {
    Column(Modifier.fillMaxWidth().padding(start = 2.dp, top = 12.dp, bottom = 24.dp)) {
        ScouterLogo(Modifier.height(44.dp))
        Spacer(Modifier.height(8.dp))
        Text("Check tokens in your X feed or Telegram chats before you trade.", style = AppType.Lede, color = TextMuted)
    }
}

/** The pill's live state with its switch. Toggles show what is running, never a blocked wish. */
@Composable
private fun PillCard(setup: SetupState, actions: SetupActions) {
    val on = setup.pillOn
    GlassPanel(tone = if (on) GlassTone.Verified else GlassTone.Neutral) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillMark(on)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pill", style = AppType.CardTitle, color = TextPrimary)
                    Spacer(Modifier.width(8.dp))
                    TagBadge(if (on) "On" else "Off", if (on) Mint else TextMuted)
                }
                Spacer(Modifier.height(4.dp))
                Text(pillBody(setup), style = AppType.Body, color = TextMuted)
            }
            Spacer(Modifier.width(12.dp))
            GlassSwitch(checked = on, onCheckedChange = { actions.requestPill(setup, it) })
        }
    }
}

private fun pillBody(setup: SetupState): String = when {
    !setup.grants.overlay -> "Needs permission to display over other apps."
    setup.pillOn && setup.scanOn -> "The pill lights up when a post or message mentions a token."
    setup.pillOn -> "Copy a token address or \$TICKER, then tap the pill."
    else -> "An edge tab over other apps. Tap it to scout a token."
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Wallet", style = AppType.CardTitle, color = TextPrimary)
            Spacer(Modifier.width(8.dp))
            when {
                state.address == null -> TagBadge("Not connected", TextMuted)
                state.signedIn -> TagBadge("Signed in", Mint)
                else -> TagBadge("Connected", TextSecondary)
            }
            if (state.address != null && state.hasSgt) {
                Spacer(Modifier.width(6.dp))
                TagBadge(
                    "Seeker SGT",
                    VioletText,
                    Modifier.semantics { contentDescription = "Seeker Genesis Token verified" },
                )
            }
        }
        if (state.address == null) {
            Spacer(Modifier.height(4.dp))
            Text(walletKind.connectPrompt, style = AppType.Body, color = TextMuted)
            Spacer(Modifier.height(16.dp))
            if (walletKind == WalletKind.SEED_VAULT) {
                SeekerConnectButton(onClick = onConnect, modifier = Modifier.fillMaxWidth(), enabled = !state.isLoading)
            } else {
                // Seeker Connect's own button says "Connect with Seeker"; elsewhere any Solana wallet answers.
                PrimaryCta("Connect wallet", onConnect, enabled = !state.isLoading)
            }
        } else {
            Spacer(Modifier.height(16.dp))
            val skr = state.skrDomain?.takeIf { it.isNotBlank() }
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
                Spacer(Modifier.width(8.dp))
                SmallGlassButton("Disconnect", onDisconnect, enabled = !state.isLoading)
            }
            if (!state.signedIn) {
                Spacer(Modifier.height(16.dp))
                PrimaryCta("Sign in with Solana", onSignIn, enabled = !state.isLoading)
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
            .background(if (hasSgt) Violet.copy(alpha = 0.14f) else SurfaceRaised)
            .border(1.dp, if (hasSgt) VioletText.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            walletMonogram(address, skrDomain),
            style = HudType.ValueStrong,
            color = if (hasSgt) VioletText else TextSecondary,
        )
    }
}

@Composable
private fun SearchCard(onSearch: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val ready = input.isNotBlank()
    val submit = { if (ready) onSearch(input.trim()) }
    GlassPanel {
        Text("Scout a token", style = AppType.CardTitle, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text("Paste a contract address or type a \$TICKER.", style = AppType.Body, color = TextMuted)
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(54.dp).glassInset(CircleShape).padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (input.isEmpty()) Text("\$TICKER or mint address", style = AppType.Body.copy(fontSize = HudType.Cta.fontSize), color = TextFaint)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = AppType.Body.copy(fontSize = HudType.Cta.fontSize, color = TextPrimary),
                    cursorBrush = SolidColor(Mint),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (ready) Mint else Color.White.copy(alpha = 0.06f))
                    .clickable(enabled = ready, role = Role.Button, onClick = submit)
                    .semantics { contentDescription = "Scout" },
                contentAlignment = Alignment.Center,
            ) {
                ArrowGlyph(if (ready) OnMint else TextFaint, Modifier.size(width = 15.dp, height = 12.dp))
            }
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
