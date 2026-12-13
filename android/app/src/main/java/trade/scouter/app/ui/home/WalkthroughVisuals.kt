package trade.scouter.app.ui.home

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.Violet
import trade.scouter.app.ui.theme.VioletText
import trade.scouter.app.wallet.LocalWalletKind
import trade.scouter.app.wallet.WalletKind

private val StageShape = RoundedCornerShape(24.dp)
private val MockCardShape = RoundedCornerShape(16.dp)
private val StageTop = Color(0xFF101520)
private val StageBottom = Color(0xFF080B11)
private val MockSurface = Color(0xFF151B26)
private val MockElevated = Color(0xFF1C2331)

/** Framed obsidian stage hosting each animated walkthrough illustration. */
@Composable
internal fun WalkthroughStage(
    accent: Color = IrisMint,
    height: Dp = 236.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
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
        content = content,
    )
}

/** Step 0: Live mini social feed + floating edge pill lighting up + instant HUD preview. */
@Composable
internal fun WelcomeVisual() {
    val reduced = rememberReducedMotion()
    val phase = rememberCycle(durationMs = 4200, reducedDefault = 0.72f, reduced = reduced)
    // 0.00..0.28: feed visible; 0.28..0.85: pill lights up and HUD glides out; 0.85..1.0: reset.
    val hudVisible = if (reduced) {
        1f
    } else {
        when {
            phase < 0.22f -> 0f
            phase < 0.38f -> ((phase - 0.22f) / 0.16f).coerceIn(0f, 1f)
            phase < 0.84f -> 1f
            else -> (1f - (phase - 0.84f) / 0.16f).coerceIn(0f, 1f)
        }
    }
    val pillGlow = if (reduced) 1f else ((phase - 0.10f) / 0.18f).coerceIn(0f, 1f) * (if (phase > 0.88f) 0.4f else 1f)

    WalkthroughStage(accent = IrisMint) {
        // Mock X / Telegram post inside the stage.
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 18.dp, end = 24.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                Modifier
                    .fillMaxWidth(0.86f)
                    .clip(MockCardShape)
                    .background(MockSurface.copy(alpha = 0.92f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), MockCardShape)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Violet.copy(alpha = 0.26f))
                            .border(1.dp, VioletText.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("S", style = HudType.Badge, color = VioletText)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("@seeker_feed", style = HudType.ValueStrong, color = TextPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("· 1m", style = HudType.Caption, color = TextMuted)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    buildAnnotatedString {
                        append("Volume surging on ")
                        withStyle(
                            SpanStyle(
                                color = if (pillGlow > 0.3f) IrisMint else TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        ) {
                            append("\$BONK")
                        }
                        append(" right now")
                    },
                    style = HudType.Body,
                    color = TextSecondary,
                )
            }

            // Sliding mini HUD card that pops out from the pill.
            Box(
                Modifier
                    .fillMaxWidth()
                    .offset(x = ((1f - hudVisible) * 28f).dp)
                    .alpha(hudVisible),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth(0.92f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF1A222E), Color(0xFF111620))))
                        .border(1.dp, IrisMint.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(IrisMint.copy(alpha = 0.16f))
                            .border(1.dp, IrisMint.copy(alpha = 0.38f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("B", style = HudType.ValueStrong, color = IrisMint)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("BONK", style = HudType.Symbol, color = TextPrimary)
                            Spacer(Modifier.width(6.dp))
                            TagBadge("Verified", Mint)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text("Tap to check & swap", style = HudType.Caption, color = TextMuted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("\$0.000018", style = HudType.ValueStrong, color = TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text("+12.4%", style = HudType.Label, color = Mint)
                    }
                }
            }
        }

        // Docked right-edge floating pill with glow pulse.
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!reduced && pillGlow > 0.25f) {
                PulseRing(color = IrisMint, progress = (phase * 2f) % 1f, size = 42.dp)
            }
            Box(
                Modifier
                    .size(width = 12.dp, height = 54.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))
                    .background(if (pillGlow > 0.3f) IrisMint else Color(0xFF334155))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = if (pillGlow > 0.3f) 0.55f else 0.18f),
                        RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp),
                    ),
            )
        }
    }
}

/** Step 1: Animated Android "Display over other apps" settings toggle mockup. */
@Composable
internal fun OverlayVisual(granted: Boolean) {
    val reduced = rememberReducedMotion()
    val cycle = rememberCycle(durationMs = 2800, reducedDefault = 0.75f, reduced = reduced || granted)
    val toggleProgress = if (granted || reduced) {
        1f
    } else {
        when {
            cycle < 0.28f -> 0f
            cycle < 0.44f -> ((cycle - 0.28f) / 0.16f).coerceIn(0f, 1f)
            cycle < 0.85f -> 1f
            else -> (1f - (cycle - 0.85f) / 0.15f).coerceIn(0f, 1f)
        }
    }

    WalkthroughStage(accent = if (granted) Mint else IrisMint) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Mock Android settings header
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("←", style = AppType.BodyStrong, color = TextSecondary)
                Spacer(Modifier.width(10.dp))
                Text("Display over other apps", style = HudType.ValueStrong, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                if (granted) GrantedPill()
            }

            // Mock app toggle card
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(MockCardShape)
                    .background(MockSurface)
                    .border(
                        1.dp,
                        if (toggleProgress > 0.5f) IrisMint.copy(alpha = 0.38f) else Color.White.copy(alpha = 0.10f),
                        MockCardShape,
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiniScouterBadge()
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Scouter", style = HudType.Symbol, color = TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text("Allow display over other apps", style = HudType.Label, color = TextSecondary)
                    }
                    Box(contentAlignment = Alignment.Center) {
                        if (!granted && !reduced && cycle in 0.18f..0.52f) {
                            PulseRing(IrisMint, ((cycle - 0.18f) / 0.34f).coerceIn(0f, 1f), size = 46.dp)
                        }
                        MiniAndroidSwitch(progress = toggleProgress, accent = if (granted) Mint else IrisMint)
                    }
                }
            }

            // Live edge pill preview reacting to the toggle
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (toggleProgress > 0.5f) "Floating pill docks on screen edge" else "Toggle ON to dock the floating pill",
                    Modifier.weight(1f),
                    style = HudType.Caption,
                    color = if (toggleProgress > 0.5f) IrisMint else TextMuted,
                )
                Box(
                    Modifier
                        .size(width = 18.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(if (toggleProgress > 0.5f) IrisMint else TextMuted.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

/** Step 2 (Scanner flavor): Animated Accessibility path OR "Allow restricted settings" (⋮ menu) rescue mockup. */
@Composable
internal fun ScannerVisual(granted: Boolean, showRestrictedHelp: Boolean) {
    val reduced = rememberReducedMotion()
    AnimatedContent(
        targetState = showRestrictedHelp,
        transitionSpec = {
            if (reduced) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                fadeIn(tween(200)) togetherWith fadeOut(tween(140))
            }
        },
        label = "scannerVisual",
    ) { restricted ->
        if (restricted) {
            RestrictedSettingsVisual()
        } else {
            AccessibilityToggleVisual(granted = granted)
        }
    }
}

@Composable
private fun AccessibilityToggleVisual(granted: Boolean) {
    val reduced = rememberReducedMotion()
    val cycle = rememberCycle(durationMs = 3000, reducedDefault = 0.75f, reduced = reduced || granted)
    val toggleProgress = if (granted || reduced) {
        1f
    } else {
        when {
            cycle < 0.32f -> 0f
            cycle < 0.48f -> ((cycle - 0.32f) / 0.16f).coerceIn(0f, 1f)
            cycle < 0.86f -> 1f
            else -> (1f - (cycle - 0.86f) / 0.14f).coerceIn(0f, 1f)
        }
    }

    WalkthroughStage(accent = if (granted) Mint else IrisMint) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("←", style = AppType.BodyStrong, color = TextSecondary)
                Spacer(Modifier.width(10.dp))
                Text("Accessibility", style = HudType.ValueStrong, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                if (granted) GrantedPill()
            }

            // Breadcrumb hint: Downloaded apps → Scouter token scanner
            Row(verticalAlignment = Alignment.CenterVertically) {
                BreadcrumbPill("Downloaded apps", highlighted = false)
                Text("  ›  ", style = HudType.Label, color = TextMuted)
                BreadcrumbPill("Scouter token scanner", highlighted = true)
            }

            // Toggle row
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MockCardShape)
                    .background(MockSurface)
                    .border(
                        1.dp,
                        if (toggleProgress > 0.5f) IrisMint.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.10f),
                        MockCardShape,
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniScouterBadge()
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Use Scouter token scanner", style = HudType.ValueStrong, color = TextPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("Spots tickers in X & Telegram", style = HudType.Caption, color = TextMuted)
                }
                Box(contentAlignment = Alignment.Center) {
                    if (!granted && !reduced && cycle in 0.22f..0.55f) {
                        PulseRing(IrisMint, ((cycle - 0.22f) / 0.33f).coerceIn(0f, 1f), size = 46.dp)
                    }
                    MiniAndroidSwitch(progress = toggleProgress, accent = if (granted) Mint else IrisMint)
                }
            }

            Text(
                "Skips password & editable fields · Pause anytime",
                style = HudType.Caption,
                color = TextMuted,
            )
        }
    }
}

/** Visual Android 13–16 sideload rescue: App info → ⋮ top-right menu → Allow restricted settings. */
@Composable
private fun RestrictedSettingsVisual() {
    val reduced = rememberReducedMotion()
    val cycle = rememberCycle(durationMs = 3400, reducedDefault = 0.72f, reduced = reduced)
    val menuOpen = if (reduced) {
        1f
    } else {
        when {
            cycle < 0.22f -> 0f
            cycle < 0.36f -> ((cycle - 0.22f) / 0.14f).coerceIn(0f, 1f)
            cycle < 0.86f -> 1f
            else -> (1f - (cycle - 0.86f) / 0.14f).coerceIn(0f, 1f)
        }
    }

    WalkthroughStage(accent = Amber) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                // App info top bar with pulsing ⋮ overflow button
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("←", style = AppType.BodyStrong, color = TextSecondary)
                    Spacer(Modifier.width(10.dp))
                    Text("App info", style = HudType.ValueStrong, color = TextPrimary)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                        if (!reduced && cycle < 0.42f) {
                            PulseRing(Amber, (cycle / 0.42f).coerceIn(0f, 1f), size = 34.dp)
                        }
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Amber.copy(alpha = 0.20f))
                                .border(1.dp, Amber.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⋮", style = HudType.Title.copy(fontSize = 16.sp), color = Amber)
                        }
                    }
                }

                // Dimmed mock App info row behind popup menu
                Row(
                    Modifier
                        .fillMaxWidth()
                        .alpha(0.55f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniScouterBadge()
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Scouter", style = HudType.Symbol, color = TextPrimary)
                        Text("Installed APK", style = HudType.Caption, color = TextMuted)
                    }
                }

                // Clear bottom instruction path
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Amber.copy(alpha = 0.10f))
                        .border(1.dp, Amber.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "App info  →  tap ⋮ top-right  →  Allow restricted settings",
                        style = HudType.Caption,
                        color = Amber,
                    )
                }
            }

            // Floating Android overflow menu anchored below the ⋮ button
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 36.dp)
                    .alpha(menuOpen)
                    .offset(y = ((1f - menuOpen) * -8f).dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MockElevated)
                    .border(1.dp, Amber.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Amber),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Allow restricted settings", style = HudType.ValueStrong, color = TextPrimary)
                }
            }
        }
    }
}

/** Step 3: Stacked pill-stop control + CoinGecko price-move notification preview. */
@Composable
internal fun NotificationsVisual(granted: Boolean) {
    val reduced = rememberReducedMotion()
    val cycle = rememberCycle(durationMs = 3600, reducedDefault = 0.7f, reduced = reduced || granted)
    val alertSlide = if (reduced || granted) {
        1f
    } else {
        when {
            cycle < 0.20f -> 0f
            cycle < 0.36f -> ((cycle - 0.20f) / 0.16f).coerceIn(0f, 1f)
            cycle < 0.86f -> 1f
            else -> (1f - (cycle - 0.86f) / 0.14f).coerceIn(0f, 1f)
        }
    }

    WalkthroughStage(accent = if (granted) Mint else Color(0xFFFFDCA3)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Notifications", style = HudType.ValueStrong, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                if (granted) GrantedPill() else Text("One-tap Android prompt", style = HudType.Caption, color = TextMuted)
            }

            // Notification 1: Active pill stop button
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MockCardShape)
                    .background(MockSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), MockCardShape)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniScouterBadge()
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Scouter pill is active", style = HudType.ValueStrong, color = TextPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("Pause or stop from your shade", style = HudType.Caption, color = TextMuted)
                }
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text("Stop", style = HudType.Caption, color = TextPrimary)
                }
            }

            // Notification 2: CoinGecko ±10% price alert
            Row(
                Modifier
                    .fillMaxWidth()
                    .offset(y = ((1f - alertSlide) * 14f).dp)
                    .alpha(alertSlide)
                    .clip(MockCardShape)
                    .background(MockSurface)
                    .border(1.dp, Mint.copy(alpha = 0.34f), MockCardShape)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniScouterBadge(tint = Mint)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("SOL moved +11.4%", style = HudType.ValueStrong, color = TextPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("CoinGecko 24h watchlist alert", style = HudType.Caption, color = TextMuted)
                }
                TagBadge("+11.4%", Mint)
            }
        }
    }
}

/** Step 4: Animated Seed Vault / Solana wallet biometric connect preview. */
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
                    .fillMaxSize()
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
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Spacer(Modifier.height(2.dp))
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BreadcrumbPill(
                        if (walletKind == WalletKind.SEED_VAULT) "Seed Vault" else "Solana wallet",
                        highlighted = true,
                    )
                    BreadcrumbPill("Jupiter Ultra", highlighted = false)
                    BreadcrumbPill("Self-custody", highlighted = false)
                }

                Text(
                    "Keys stay in your hardware wallet · Only needed to swap",
                    style = HudType.Caption,
                    color = TextMuted,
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
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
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
private fun MiniScouterBadge(tint: Color = IrisMint) {
    Box(
        Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.34f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val s = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(tint, radius = size.minDimension * 0.30f, style = s)
            drawCircle(tint, radius = size.minDimension * 0.09f)
        }
    }
}

@Composable
private fun MiniAndroidSwitch(progress: Float, accent: Color) {
    val trackW = 46.dp
    val trackH = 26.dp
    val thumbSize = 20.dp
    val trackColor = Color(
        red = androidx.compose.ui.util.lerp(0.18f, accent.red, progress),
        green = androidx.compose.ui.util.lerp(0.22f, accent.green, progress),
        blue = androidx.compose.ui.util.lerp(0.29f, accent.blue, progress),
        alpha = 1f,
    )
    Box(
        Modifier
            .size(width = trackW, height = trackH)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = (20f * progress).dp)
                .size(thumbSize)
                .clip(CircleShape)
                .background(if (progress > 0.5f) OnMint else Color(0xFFD5DCE6)),
        )
    }
}

@Composable
private fun PulseRing(color: Color, progress: Float, size: Dp) {
    Canvas(Modifier.size(size)) {
        val r = (this.size.minDimension / 2f) * (0.45f + 0.55f * progress)
        drawCircle(
            color = color.copy(alpha = (1f - progress) * 0.65f),
            radius = r,
            style = Stroke(2.dp.toPx()),
        )
    }
}

@Composable
private fun GrantedPill() {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Mint.copy(alpha = 0.14f))
            .border(1.dp, Mint.copy(alpha = 0.36f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckGlyph(Mint, Modifier.size(11.dp), stroke = 1.8.dp)
        Spacer(Modifier.width(4.dp))
        Text("Granted", style = HudType.Badge, color = Mint)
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
