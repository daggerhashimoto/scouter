package trade.scouter.app.sheet

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.EmphasizedDecelerate
import trade.scouter.app.ui.components.FingerprintGlyph
import trade.scouter.app.ui.components.GlassSurface
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.components.tone
import trade.scouter.app.ui.home.walletDisplayName
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.BuildConfig
import trade.scouter.app.wallet.LocalWalletKind

/** Review the wallet's prepared order. Only the matching token's risk information comes from the sheet. */
@Composable
internal fun ConfirmSwapDialog(
    ticket: SwapTicket,
    intel: IntelState,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    walletSkrDomain: String? = null,
) {
    val token = intel.takeIf { it.mint == ticket.token.mint }
    val badge = token?.let(::statusBadge)
    val tone = badge?.tone() ?: GlassTone.Neutral
    val accent = swapActionAccent(badge)
    val shape = RoundedCornerShape(26.dp)
    val reducedMotion = rememberReducedMotion()
    val enter = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) enter.animateTo(1f, tween(200, easing = EmphasizedDecelerate))
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                window.setDimAmount(0.38f)
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply { blurBehindRadius = 32 }
                }
            }
            onDispose { }
        }
        val progress = enter.value
        val currentOnCancel by rememberUpdatedState(onCancel)
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF05080E).copy(alpha = 0.54f * progress))
                .pointerInput(Unit) { detectTapGestures { currentOnCancel() } },
            contentAlignment = Alignment.Center,
        ) {
            GlassSurface(
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val scale = lerp(0.96f, 1f, progress)
                        scaleX = scale
                        scaleY = scale
                        alpha = progress
                    }
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = shape,
                tone = tone,
                outer = true,
            ) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 8.dp),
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
                    MintDisclosure(ticket.token.mint)
                    if (token?.verificationFailed == true) {
                        Text("Couldn’t verify this mint with Jupiter", Modifier.padding(bottom = 10.dp), style = HudType.Label, color = Amber)
                    } else if (badge != null && tone == GlassTone.Neutral) {
                        Text("Scouter check · ${badge.label}", Modifier.padding(bottom = 10.dp), style = HudType.Label, color = TextSecondary)
                    }
                    if (!BuildConfig.HAS_SCANNER && (tone == GlassTone.Danger || tone == GlassTone.Caution)) {
                        ReasonLine(listOfNotNull("Scouter check", badge?.label, token?.let(::reasonLine)).joinToString(" · "), accent)
                        Spacer(Modifier.height(12.dp))
                    }
                    QuoteSummary(ticket, showProvider = false)
                    Spacer(Modifier.height(16.dp))
                    QuoteDetail("Jupiter route", ticket.order.router?.takeIf { it.isNotBlank() } ?: "Unavailable")
                    ticket.preparedFor?.let {
                        Spacer(Modifier.height(8.dp))
                        QuoteDetail("Wallet", walletDisplayName(it, walletSkrDomain))
                    }
                    if (BuildConfig.HAS_SCANNER && (tone == GlassTone.Danger || tone == GlassTone.Caution)) {
                        Spacer(Modifier.height(12.dp))
                        ReasonLine(listOfNotNull("Scouter check", badge?.label, token?.let(::reasonLine)).joinToString(" · "), accent)
                    }
                    Spacer(Modifier.height(16.dp))
                    if (!ticket.pausedForImpact) {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = TextPrimary, fontWeight = HudType.BodyStrong.fontWeight)) {
                                    append("This swap uses real funds.\n")
                                }
                                append("Your wallet will ask for approval.")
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
                    }
                    QuietAction("Cancel", onCancel, Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp), color = TextSecondary)
                    CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp))
                }
            }
        }
    }
}

/** Keep the exact, selectable address available without abbreviating the actual value. */
@Composable
internal fun MintDisclosure(mint: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable(mint) { mutableStateOf(false) }
    Column(modifier) {
        Text(
            if (open) "Hide full mint" else "Mint ${mint.shortAddress()}",
            Modifier.clickable(role = Role.Button, onClickLabel = if (open) "Hide full mint" else "Show full mint") { open = !open }
                .heightIn(min = 48.dp).padding(vertical = 12.dp),
            style = HudType.ValueStrong, color = TextPrimary,
        )
        if (open) SelectionContainer { Text(mint, Modifier.padding(bottom = 10.dp), style = HudType.Body, color = TextSecondary) }
    }
}
