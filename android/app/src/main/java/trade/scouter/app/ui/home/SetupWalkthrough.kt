package trade.scouter.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import kotlinx.coroutines.delay
import trade.scouter.app.WalletUiState
import trade.scouter.app.ui.components.CheckGlyph
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.Emphasized
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.ScouterLogo
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.TagBadge
import trade.scouter.app.ui.components.horizon
import trade.scouter.app.ui.components.obsidianBackdrop
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.wallet.LocalWalletKind
import trade.scouter.app.wallet.WalletKind

/** Ordered beats of the full-screen visual setup walkthrough. */
enum class WalkthroughStep {
    WELCOME,
    OVERLAY,
    SCANNER,
    NOTIFICATIONS,
    WALLET,
    READY,
}

/** Steps shown for the active build flavor (Standard omits Accessibility scanning). */
fun walkthroughSteps(hasScanner: Boolean): List<WalkthroughStep> = buildList {
    add(WalkthroughStep.WELCOME)
    add(WalkthroughStep.OVERLAY)
    if (hasScanner) add(WalkthroughStep.SCANNER)
    add(WalkthroughStep.NOTIFICATIONS)
    add(WalkthroughStep.WALLET)
    add(WalkthroughStep.READY)
}

/** First missing setup step for jumping straight to what still needs attention; Welcome when complete. */
fun firstIncompleteWalkthroughStep(setup: SetupState, walletConnected: Boolean): WalkthroughStep = when {
    !setup.grants.overlay -> WalkthroughStep.OVERLAY
    setup.hasScanner && !setup.grants.scanner -> WalkthroughStep.SCANNER
    !setup.grants.notifications -> WalkthroughStep.NOTIFICATIONS
    !walletConnected -> WalkthroughStep.WALLET
    else -> WalkthroughStep.WELCOME
}

/**
 * Full-screen visual setup walkthrough shown on first install (skippable anytime) and replayable
 * from Settings or Home. Guides the user through each Android permission with live animated mockups
 * and automatically advances when a permission is granted on return from Android Settings.
 */
@Composable
fun SetupWalkthroughScreen(
    setup: SetupState,
    actions: SetupActions,
    wallet: WalletUiState,
    onConnectWallet: () -> Unit,
    onClose: () -> Unit,
    onFinishToSandbox: () -> Unit,
    initialStep: WalkthroughStep = WalkthroughStep.WELCOME,
) {
    val steps = remember(setup.hasScanner) { walkthroughSteps(setup.hasScanner) }
    val startIndex = remember(initialStep, steps) { steps.indexOf(initialStep).coerceAtLeast(0) }
    var stepIndex by rememberSaveable(startIndex) { mutableIntStateOf(startIndex) }
    val safeIndex = stepIndex.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val reducedMotion = rememberReducedMotion()
    val haptics = LocalHapticFeedback.current

    // Track whether the user went to Accessibility and returned without granting (sideload restricted trap).
    var awaitingAccessibility by rememberSaveable { mutableStateOf(false) }
    var showRestrictedHelp by rememberSaveable { mutableStateOf(false) }
    val scannerGrantedLatest by rememberUpdatedState(setup.grants.scanner)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingAccessibility) {
                awaitingAccessibility = false
                if (!scannerGrantedLatest) showRestrictedHelp = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(setup.grants.scanner) {
        if (setup.grants.scanner) showRestrictedHelp = false
    }

    // Auto-advance only when the current step's permission transitions false -> true while on that step.
    val stepGranted = when (step) {
        WalkthroughStep.OVERLAY -> setup.grants.overlay
        WalkthroughStep.SCANNER -> setup.grants.scanner
        WalkthroughStep.NOTIFICATIONS -> setup.grants.notifications
        WalkthroughStep.WALLET -> wallet.address != null
        WalkthroughStep.WELCOME, WalkthroughStep.READY -> false
    }
    var grantedOnEntry by remember(step) { mutableStateOf(stepGranted) }
    LaunchedEffect(step, stepGranted) {
        if (!grantedOnEntry && stepGranted && safeIndex < steps.lastIndex) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(if (reducedMotion) 250L else 680L)
            stepIndex = (safeIndex + 1).coerceAtMost(steps.lastIndex)
        }
    }

    BackHandler {
        if (safeIndex > 0) {
            stepIndex = safeIndex - 1
        } else {
            onClose()
        }
    }

    fun goNext() {
        if (safeIndex < steps.lastIndex) {
            stepIndex = safeIndex + 1
        } else {
            onClose()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .obsidianBackdrop()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        WalkthroughTopBar(
            index = safeIndex,
            total = steps.size,
            showBack = safeIndex > 0,
            showSkip = step != WalkthroughStep.READY,
            onBack = { stepIndex = (safeIndex - 1).coerceAtLeast(0) },
            onSelectStep = { stepIndex = it },
            onSkip = onClose,
        )

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val forward = steps.indexOf(targetState) >= steps.indexOf(initialState)
                    val offset: (Int) -> Int = { width -> if (forward) width / 5 else -width / 5 }
                    (slideInHorizontally(tween(240, easing = Emphasized), offset) + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(180)) { -offset(it) } + fadeOut(tween(140)))
                }
            },
            label = "walkthroughStep",
        ) { current ->
            WalkthroughStepContent(
                step = current,
                stepNumber = steps.indexOf(current),
                totalSetupSteps = steps.size - 2,
                setup = setup,
                wallet = wallet,
                showRestrictedHelp = showRestrictedHelp,
                onToggleRestrictedHelp = { showRestrictedHelp = !showRestrictedHelp },
            )
        }

        WalkthroughBottomBar(
            step = step,
            setup = setup,
            wallet = wallet,
            showRestrictedHelp = showRestrictedHelp,
            onNext = ::goNext,
            onAllowOverlay = actions.onAllowOverlay,
            onOpenAccessibility = {
                awaitingAccessibility = true
                actions.onOpenAccessibility()
            },
            onOpenAppInfo = actions.onOpenAppInfo,
            onAllowNotifications = actions.onAllowNotifications,
            onConnectWallet = onConnectWallet,
            onStartPillAndClose = {
                if (setup.grants.overlay && !setup.pillOn) actions.onPillChange(true)
                onClose()
            },
            onTrySandbox = {
                if (setup.grants.overlay && !setup.pillOn) actions.onPillChange(true)
                onFinishToSandbox()
            },
        )
    }
}

@Composable
private fun WalkthroughTopBar(
    index: Int,
    total: Int,
    showBack: Boolean,
    showSkip: Boolean,
    onBack: () -> Unit,
    onSelectStep: (Int) -> Unit,
    onSkip: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 56.dp, height = 48.dp), contentAlignment = Alignment.CenterStart) {
            if (showBack) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Previous step", onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("←", style = AppType.BodyStrong, color = TextPrimary)
                }
            }
        }

        Row(
            Modifier.weight(1f).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(total) { i ->
                val tint by animateColorAsState(
                    targetValue = when {
                        i < index -> IrisMint.copy(alpha = 0.72f)
                        i == index -> IrisMint
                        else -> TextMuted.copy(alpha = 0.24f)
                    },
                    animationSpec = tween(if (rememberReducedMotion()) 0 else 180),
                    label = "stepBar",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 32.dp)
                        .semantics { contentDescription = "Step ${i + 1} of $total" }
                        .clickable(role = Role.Tab) { onSelectStep(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(tint),
                    )
                }
            }
        }

        Box(Modifier.size(width = 56.dp, height = 48.dp), contentAlignment = Alignment.CenterEnd) {
            if (showSkip) {
                QuietAction("Skip", onSkip, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun WalkthroughStepContent(
    step: WalkthroughStep,
    stepNumber: Int,
    totalSetupSteps: Int,
    setup: SetupState,
    wallet: WalletUiState,
    showRestrictedHelp: Boolean,
    onToggleRestrictedHelp: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .horizon(home = step == WalkthroughStep.WELCOME)
            .padding(horizontal = 22.dp)
            .padding(top = 6.dp, bottom = 16.dp),
    ) {
        when (step) {
            WalkthroughStep.WELCOME -> {
                ScouterLogo(Modifier.height(28.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    "Spot tokens anywhere.",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Scouter stays docked beside X and Telegram so you can inspect charts, CoinGecko safety checks, and swap without switching apps.",
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(22.dp))
                WelcomeVisual()
                Spacer(Modifier.height(18.dp))
                StepHintRow("Takes under 30 seconds", "You can skip any step and still search or use Sandbox.")
            }

            WalkthroughStep.OVERLAY -> {
                StepBadge("Step $stepNumber of $totalSetupSteps", granted = setup.grants.overlay)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Allow the floating pill",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Android needs \"Display over other apps\" so the Scouter pill can float cleanly at the edge of your screen.",
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
                OverlayVisual(granted = setup.grants.overlay)
                Spacer(Modifier.height(16.dp))
                if (setup.grants.overlay) {
                    GrantedBanner("Display over other apps is enabled.")
                } else {
                    NumberedSteps(
                        listOf(
                            "Tap Open Display settings below",
                            "Switch Allow display over other apps ON, then press Back",
                        ),
                    )
                }
            }

            WalkthroughStep.SCANNER -> {
                StepBadge("Step $stepNumber of $totalSetupSteps", granted = setup.grants.scanner)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (showRestrictedHelp) "Unlock restricted setting" else "Auto-spot tokens on screen",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (showRestrictedHelp) {
                        "Android locks Accessibility for direct APK installs until you unlock it once inside App info."
                    } else {
                        "Turn on Scouter token scanner in Accessibility so the pill lights up whenever a ticker or mint appears in X or Telegram."
                    },
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(18.dp))
                ScannerVisual(granted = setup.grants.scanner, showRestrictedHelp = showRestrictedHelp)
                Spacer(Modifier.height(14.dp))
                if (showRestrictedHelp) {
                    NumberedSteps(
                        listOf(
                            "Tap Open App info below",
                            "Tap ⋮ (top-right) → Allow restricted settings",
                            "Come back and tap Open Accessibility",
                        ),
                        accent = Amber,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        QuietAction("Back to normal steps", onToggleRestrictedHelp, color = TextSecondary)
                    }
                } else if (setup.grants.scanner) {
                    GrantedBanner("Scouter token scanner is active.")
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        QuietAction("Preview restricted-setting guide", onToggleRestrictedHelp, color = TextMuted)
                    }
                } else {
                    NumberedSteps(
                        listOf(
                            "Open Downloaded apps → Scouter token scanner",
                            "Switch Use Scouter token scanner ON, then press Back",
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    RestrictedRescueChip(onClick = onToggleRestrictedHelp)
                    Spacer(Modifier.height(8.dp))
                    Text(SCANNER_PRIVACY_NOTE, style = HudType.Caption, color = TextMuted)
                }
            }

            WalkthroughStep.NOTIFICATIONS -> {
                StepBadge("Step $stepNumber of $totalSetupSteps · Optional", granted = setup.grants.notifications)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Controls & price alerts",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Get a quick Stop button in your shade while the pill runs, plus background ±10% CoinGecko alerts for tokens you watch.",
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
                NotificationsVisual(granted = setup.grants.notifications)
                Spacer(Modifier.height(16.dp))
                if (setup.grants.notifications) {
                    GrantedBanner("Notifications are enabled.")
                } else {
                    StepHintRow("No marketing or spam", "Only active pill controls and price alerts you explicitly turn on.")
                }
            }

            WalkthroughStep.WALLET -> {
                StepBadge("Step $stepNumber of $totalSetupSteps · Optional", granted = wallet.address != null)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Connect your wallet",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Link your Solana wallet for 1-tap Jupiter swaps and live portfolio balances. You can browse charts and paper-trade without connecting.",
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
                WalletVisual(wallet = wallet)
                Spacer(Modifier.height(16.dp))
                if (wallet.address == null) {
                    StepHintRow("Always asks before signing", "Every real swap shows an explicit mainnet review before your wallet opens.")
                }
            }

            WalkthroughStep.READY -> {
                TagBadge("All set", IrisMint)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Ready to scout.",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (setup.grants.overlay) {
                        "Turn on the floating pill now, or try the full pill and paper-swap flow safely in Sandbox first."
                    } else {
                        "You can search any token on Home, share tickers from other apps, or practice in Sandbox anytime."
                    },
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
                ReadyVisual(setup = setup, walletConnected = wallet.address != null)
                Spacer(Modifier.height(14.dp))
                CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun WalkthroughBottomBar(
    step: WalkthroughStep,
    setup: SetupState,
    wallet: WalletUiState,
    showRestrictedHelp: Boolean,
    onNext: () -> Unit,
    onAllowOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onAllowNotifications: () -> Unit,
    onConnectWallet: () -> Unit,
    onStartPillAndClose: () -> Unit,
    onTrySandbox: () -> Unit,
) {
    val walletKind = LocalWalletKind.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xE6080A0F))
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (step) {
            WalkthroughStep.WELCOME -> {
                PrimaryCta("Set up Scouter", onClick = onNext, accent = IrisMint)
                Spacer(Modifier.height(4.dp))
                QuietAction("Explore Sandbox first", onTrySandbox, color = TextSecondary)
            }

            WalkthroughStep.OVERLAY -> {
                if (setup.grants.overlay) {
                    PrimaryCta("Continue", onClick = onNext, accent = Mint)
                } else {
                    PrimaryCta("Open Display settings", onClick = onAllowOverlay, accent = IrisMint)
                    Spacer(Modifier.height(4.dp))
                    QuietAction("Skip for now", onNext, color = TextSecondary)
                }
            }

            WalkthroughStep.SCANNER -> {
                if (setup.grants.scanner) {
                    PrimaryCta("Continue", onClick = onNext, accent = Mint)
                } else if (showRestrictedHelp) {
                    PrimaryCta("1. Open App info", onClick = onOpenAppInfo, accent = Amber)
                    Spacer(Modifier.height(8.dp))
                    SmallGlassButton("2. Then open Accessibility", onOpenAccessibility, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(2.dp))
                    QuietAction("Use clipboard mode instead", onNext, color = TextSecondary)
                } else {
                    PrimaryCta("Open Accessibility", onClick = onOpenAccessibility, accent = IrisMint)
                    Spacer(Modifier.height(4.dp))
                    QuietAction("Use clipboard mode instead", onNext, color = TextSecondary)
                }
            }

            WalkthroughStep.NOTIFICATIONS -> {
                if (setup.grants.notifications) {
                    PrimaryCta("Continue", onClick = onNext, accent = Mint)
                } else {
                    PrimaryCta("Allow notifications", onClick = onAllowNotifications, accent = IrisMint)
                    Spacer(Modifier.height(4.dp))
                    QuietAction("Not now", onNext, color = TextSecondary)
                }
            }

            WalkthroughStep.WALLET -> {
                if (wallet.address != null) {
                    PrimaryCta("Continue", onClick = onNext, accent = Mint)
                } else {
                    if (walletKind == WalletKind.SEED_VAULT) {
                        SeekerConnectButton(
                            onClick = onConnectWallet,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !wallet.isLoading,
                        )
                    } else {
                        PrimaryCta("Connect wallet", onClick = onConnectWallet, enabled = !wallet.isLoading, accent = IrisMint)
                    }
                    Spacer(Modifier.height(4.dp))
                    QuietAction("Skip — browse without wallet", onNext, color = TextSecondary)
                }
            }

            WalkthroughStep.READY -> {
                val primaryLabel = if (setup.grants.overlay && !setup.pillOn) "Turn on pill & start" else "Start using Scouter"
                PrimaryCta(primaryLabel, onClick = onStartPillAndClose, accent = IrisMint)
                Spacer(Modifier.height(6.dp))
                QuietAction("Try the pill in Sandbox first", onTrySandbox, color = IrisMint)
            }
        }
    }
}

@Composable
private fun StepBadge(label: String, granted: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TagBadge(label, if (granted) Mint else IrisMint)
        if (granted) {
            Text("Enabled ✓", style = HudType.Label, color = Mint)
        }
    }
}

@Composable
private fun NumberedSteps(items: List<String>, accent: Color = IrisMint) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { idx, text ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.035f))
                    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${idx + 1}", style = HudType.Caption, color = accent, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.width(10.dp))
                Text(text, style = HudType.Value, color = TextPrimary)
            }
        }
    }
}

@Composable
private fun GrantedBanner(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Mint.copy(alpha = 0.10f))
            .border(1.dp, Mint.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckGlyph(Mint, Modifier.size(16.dp), stroke = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = HudType.ValueStrong, color = Mint)
    }
}

@Composable
private fun StepHintRow(title: String, body: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(title, style = HudType.ValueStrong, color = TextPrimary)
        Spacer(Modifier.height(3.dp))
        Text(body, style = HudType.Label, color = TextSecondary)
    }
}

@Composable
private fun RestrictedRescueChip(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Amber.copy(alpha = 0.08f))
            .border(1.dp, Amber.copy(alpha = 0.26f), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Seeing \"Restricted setting\"?", style = HudType.ValueStrong, color = Amber)
            Spacer(Modifier.height(2.dp))
            Text("Tap to see the 2-tap App info unlock guide", style = HudType.Caption, color = TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        SmallGlassButton("Show me", onClick)
    }
}

@Preview
@Composable
private fun WalkthroughWelcomePreview() {
    ScouterTheme {
        SetupWalkthroughScreen(
            setup = SetupState(hasScanner = true, walkthroughSeen = false),
            actions = SetupActions(),
            wallet = WalletUiState(),
            onConnectWallet = {},
            onClose = {},
            onFinishToSandbox = {},
        )
    }
}

@Preview
@Composable
private fun WalkthroughScannerPreview() {
    ScouterTheme {
        SetupWalkthroughScreen(
            setup = SetupState(hasScanner = true, grants = Grants(overlay = true), walkthroughSeen = false),
            actions = SetupActions(),
            wallet = WalletUiState(),
            onConnectWallet = {},
            onClose = {},
            onFinishToSandbox = {},
            initialStep = WalkthroughStep.SCANNER,
        )
    }
}
