package trade.scouter.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import trade.scouter.app.WalletUiState
import trade.scouter.app.ui.components.CheckGlyph
import trade.scouter.app.ui.components.FingerprintGlyph
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.VioletText
import trade.scouter.app.wallet.LocalWalletKind
import trade.scouter.app.wallet.WalletKind

private val StageShape = RoundedCornerShape(24.dp)
private val MockCardShape = RoundedCornerShape(16.dp)
private val StageTop = Color(0xFF101520)
private val StageBottom = Color(0xFF080B11)
private val MockSurface = Color(0xFF151B26)
private val MockElevated = Color(0xFF1C2331)

/** Framed obsidian stage for the drawn visuals (wallet, summary). Real-capture guides use [GuideStage]. */
@Composable
internal fun WalkthroughStage(
    accent: Color = IrisMint,
    height: Dp = 236.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(StageShape)
            .background(Brush.verticalGradient(listOf(StageTop, StageBottom)))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.12f),
                        radius = size.maxDimension * 0.85f,
                    ),
                )
            }
            .border(
                1.dp,
                Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f))),
                StageShape,
            )
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * The guide's cue on one of the page's own buttons: [mark] outlines it, then a fingertip comes down
 * ([touch]) and presses it ([press]), as fingertips do inside the guide's pictures.
 */
@Stable
internal class GuideCue {
    val mark = Animatable(0f)
    val touch = Animatable(0f)
    val press = Animatable(0f)
}

/** Plays the cue once each time [active] turns true, and clears it when it turns false. */
@Composable
internal fun rememberGuideCue(active: Boolean): GuideCue {
    val reduced = rememberReducedMotion()
    val cue = remember { GuideCue() }
    LaunchedEffect(active, reduced) {
        when {
            !active && reduced -> {
                cue.mark.snapTo(0f)
                cue.touch.snapTo(0f)
                cue.press.snapTo(0f)
            }
            !active -> {
                launch { cue.press.animateTo(0f, tween(110)) }
                launch { cue.touch.animateTo(0f, tween(140)) }
                cue.mark.animateTo(0f, tween(140))
            }
            // No motion: the button is outlined with the fingertip resting on it.
            reduced -> {
                cue.mark.snapTo(1f)
                cue.touch.snapTo(1f)
                cue.press.snapTo(1f)
            }
            else -> {
                launch { cue.mark.animateTo(1f, tween(200)) }
                delay(500)
                cue.touch.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
                delay(120)
                cue.press.animateTo(1f, tween(110))
                delay(420)
                launch { cue.press.animateTo(0f, tween(110)) }
                cue.touch.animateTo(0f, tween(140))
            }
        }
    }
    return cue
}

/** Draws [cue] on a button. [corner] is the button's corner; without one the button is a pill. */
internal fun Modifier.guideCue(cue: GuideCue, corner: Dp? = null): Modifier = drawWithContent {
    drawContent()
    val mark = cue.mark.value
    if (mark > 0f) {
        // White on a dark edge, as in the guide: the button's own tint cannot swallow it.
        val gap = 4.dp.toPx()
        val height = size.height + 2 * gap
        val radius = CornerRadius(if (corner == null) height / 2f else corner.toPx() + gap)
        val topLeft = Offset(-gap, -gap)
        val extent = Size(size.width + 2 * gap, height)
        drawRoundRect(Color.Black.copy(alpha = 0.55f * mark), topLeft, extent, radius, style = Stroke(4.5.dp.toPx()))
        drawRoundRect(Color.White.copy(alpha = 0.95f * mark), topLeft, extent, radius, style = Stroke(2.dp.toPx()))
    }
    val touch = cue.touch.value
    if (touch > 0f) {
        val press = cue.press.value
        // Right of the label, arriving from below like a thumb.
        val rest = Offset(size.width * 0.80f, size.height * 0.5f)
        val center = rest + Offset(10.dp.toPx(), 26.dp.toPx()) * (1f - touch)
        val alpha = (touch * 2.5f).coerceAtMost(1f)
        val radius = 14.dp.toPx() * (1f - 0.16f * press)
        val own = CornerRadius(corner?.toPx() ?: (size.height / 2f))
        drawRoundRect(Color.White.copy(alpha = 0.16f * press), size = size, cornerRadius = own)
        drawCircle(Color.Black.copy(alpha = 0.30f * alpha), radius, center, style = Stroke(4.dp.toPx()))
        // Same press as the guide's fingertip: it darkens a light control and lightens a dark one.
        drawCircle(Color.Black.copy(alpha = 0.26f * press * alpha), radius, center)
        drawCircle(Color.White.copy(alpha = (0.06f + 0.18f * press) * alpha), radius, center)
        drawCircle(Color.White.copy(alpha = 0.94f * alpha), radius, center, style = Stroke(1.75.dp.toPx()))
    }
}

/**
 * A step whose switch Android can lock (Unlock.kt): its own guide, the first try that Android blocks,
 * or the unlock in App info.
 */
@Composable
internal fun LockableGuideStage(
    normal: GuideScene,
    firstTry: GuideScene,
    stage: UnlockStage,
    granted: Boolean,
    onPageStep: (Int) -> Unit = {},
) {
    val reduced = rememberReducedMotion()
    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            if (reduced) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                fadeIn(tween(200)) togetherWith fadeOut(tween(140))
            }
        },
        label = "lockableGuide",
    ) { shown ->
        when (shown) {
            UnlockStage.NONE -> GuideStage(normal, granted = granted)
            UnlockStage.TRY -> GuideStage(firstTry, accent = Amber)
            UnlockStage.APP_INFO -> GuideStage(RestrictedGuide, accent = Amber, onPageStep = onPageStep)
        }
    }
}

/** Wallet step: Seed Vault / Solana wallet biometric connect preview. */
@Composable
internal fun WalletVisual(wallet: WalletUiState) {
    val reduced = rememberReducedMotion()
    val walletKind = LocalWalletKind.current
    val pulse = rememberCycle(durationMs = 2600, reducedDefault = 0.5f, reduced = reduced)
    val connected = wallet.address != null

    WalkthroughStage(accent = if (connected) Mint else VioletText) {
        if (connected) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MockCardShape)
                        .background(MockSurface)
                        .border(1.dp, Mint.copy(alpha = 0.38f), MockCardShape)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Mint.copy(alpha = 0.14f))
                            .border(1.dp, Mint.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        CheckGlyph(Mint, Modifier.size(20.dp), stroke = 2.2.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            walletDisplayName(wallet.address, wallet.skrDomain),
                            style = AppType.CardTitle,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Ready for 1-tap swaps", style = HudType.Caption, color = Mint)
                            if (wallet.hasSgt) TagBadge("Seeker SGT", VioletText)
                        }
                    }
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(106.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val base = size.minDimension / 2f
                        val breathe = if (reduced) 0.5f else kotlin.math.sin(pulse * Math.PI).toFloat()
                        drawCircle(
                            IrisMint.copy(alpha = 0.10f + 0.08f * breathe),
                            radius = base * (0.86f + 0.10f * breathe),
                            style = Stroke(1.2.dp.toPx()),
                        )
                        drawCircle(
                            VioletText.copy(alpha = 0.20f + 0.12f * breathe),
                            radius = base * (0.64f + 0.05f * breathe),
                            style = Stroke(1.4.dp.toPx()),
                        )
                    }
                    Box(
                        Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(MockElevated)
                            .border(1.dp, IrisMint.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        FingerprintGlyph(IrisMint, Modifier.size(30.dp))
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BreadcrumbPill(
                        if (walletKind == WalletKind.SEED_VAULT) "Seed Vault" else "Solana wallet",
                        highlighted = true,
                    )
                    BreadcrumbPill("Jupiter Ultra", highlighted = false)
                    BreadcrumbPill("Self-custody", highlighted = false)
                }

                Text(
                    if (walletKind == WalletKind.SEED_VAULT) {
                        "Keys stay in Seed Vault · Only needed to swap"
                    } else {
                        "Keys stay in your wallet · Only needed to swap"
                    },
                    style = HudType.Caption,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Final step: Compact live summary of what's enabled and ready to roll. */
@Composable
internal fun ReadyVisual(setup: SetupState, walletConnected: Boolean) {
    WalkthroughStage(accent = IrisMint, height = 248.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(IrisMint.copy(alpha = 0.16f))
                        .border(1.dp, IrisMint.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    CheckGlyph(IrisMint, Modifier.size(16.dp), stroke = 2.dp)
                }
                Spacer(Modifier.width(10.dp))
                Text("Your Scouter setup", style = AppType.CardTitle, color = TextPrimary)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryLine(
                    label = "Floating pill overlay",
                    status = if (setup.grants.overlay) "Ready" else "Skipped",
                    active = setup.grants.overlay,
                )
                if (setup.hasScanner) {
                    SummaryLine(
                        label = "Auto token scanner",
                        status = if (setup.grants.scanner) "Ready" else "Clipboard mode",
                        active = setup.grants.scanner,
                    )
                } else {
                    SummaryLine(
                        label = "Share & clipboard mode",
                        status = "Ready",
                        active = true,
                    )
                }
                SummaryLine(
                    label = "Controls & ±10% alerts",
                    status = if (setup.grants.notifications) "Enabled" else "Off",
                    active = setup.grants.notifications,
                )
                SummaryLine(
                    label = "Wallet",
                    status = if (walletConnected) "Connected" else "Browse mode",
                    active = walletConnected,
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, status: String, active: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (active) 0.055f else 0.025f))
            .border(1.dp, if (active) IrisMint.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (active) Mint.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            if (active) {
                CheckGlyph(Mint, Modifier.size(10.dp), stroke = 1.8.dp)
            } else {
                Box(Modifier.size(5.dp).clip(CircleShape).background(TextMuted))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(label, Modifier.weight(1f), style = HudType.Value, color = TextPrimary)
        Text(status, style = HudType.Label, color = if (active) Mint else TextMuted)
    }
}

@Composable
private fun BreadcrumbPill(text: String, highlighted: Boolean) {
    Text(
        text,
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) IrisMint.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                if (highlighted) IrisMint.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.10f),
                RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = HudType.Caption,
        color = if (highlighted) IrisMint else TextSecondary,
    )
}

@Composable
private fun rememberCycle(durationMs: Int, reducedDefault: Float, reduced: Boolean): Float {
    if (reduced) return reducedDefault
    val transition = rememberInfiniteTransition(label = "walkthroughCycle")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cycleProgress",
    )
    return value
}
