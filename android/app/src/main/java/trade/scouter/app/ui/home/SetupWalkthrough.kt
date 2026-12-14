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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import kotlinx.coroutines.delay
import trade.scouter.app.WalletUiState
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
    readLiveGrants: () -> Grants = { setup.grants },
) {
    val steps = remember(setup.hasScanner) { walkthroughSteps(setup.hasScanner) }
    val startIndex = remember(initialStep, steps) { steps.indexOf(initialStep).coerceAtLeast(0) }
    var stepIndex by rememberSaveable(startIndex) { mutableIntStateOf(startIndex) }
    val safeIndex = stepIndex.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val reducedMotion = rememberReducedMotion()
    val haptics = LocalHapticFeedback.current

    // Android's lock on apps installed from a file (Unlock.kt). Display over other apps (Android 16+)
    // and Accessibility (Android 13+) can be locked; blocked/asked state is scoped per step so
    // skipping one step never pushes another step straight into App info.
    var awaitingSetting by rememberSaveable { mutableStateOf<WalkthroughStep?>(null) }
    // The user went to App info from the unlock guide: when they come back the switch is next.
    var awaitingAppInfo by rememberSaveable { mutableStateOf(false) }
    var blockedStep by rememberSaveable { mutableStateOf<WalkthroughStep?>(null) }
    var unlockDone by rememberSaveable { mutableStateOf(false) }
    var askedStep by rememberSaveable { mutableStateOf<WalkthroughStep?>(null) }
    val unlock = UnlockProgress(blockedStep = blockedStep, unlocked = unlockDone, askedStep = askedStep)
    // Step of the unlock guide pointing at this page's own button, tagged with its owning step so an
    // outgoing AnimatedContent pane's onDispose cannot clobber the active step's cue.
    var guideCue by remember { mutableStateOf<Pair<WalkthroughStep, Int>?>(null) }
    val guidePageStep = if (guideCue?.first == step) guideCue?.second ?: -1 else -1
    val setupLatest by rememberUpdatedState(setup)
    val readLiveGrantsLatest by rememberUpdatedState(readLiveGrants)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            awaitingSetting?.let { tried ->
                awaitingSetting = null
                val liveGrants = readLiveGrantsLatest()
                val granted = when (tried) {
                    WalkthroughStep.OVERLAY -> liveGrants.overlay
                    WalkthroughStep.SCANNER -> liveGrants.scanner
                    else -> true
                }
                if (!granted && setupLatest.lock.canRestrict(tried)) blockedStep = tried
            }
            if (awaitingAppInfo) {
                // Unlocked or not, the switch is the next thing to try; if Android still blocks it,
                // coming back without the grant opens the unlock guide again.
                awaitingAppInfo = false
                blockedStep = null
                askedStep = null
                unlockDone = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // A grant can land a moment after the resume that brought the user back: settle the unlock
    // only for steps whose lock is actually cleared.
    LaunchedEffect(setup.lockCleared, setup.grants.overlay, setup.grants.scanner) {
        if (setup.lockCleared) {
            blockedStep = null
            askedStep = null
        } else {
            if (setup.grants.overlay) {
                if (blockedStep == WalkthroughStep.OVERLAY) blockedStep = null
                if (askedStep == WalkthroughStep.OVERLAY) askedStep = null
            }
            if (setup.grants.scanner) {
                if (blockedStep == WalkthroughStep.SCANNER) blockedStep = null
                if (askedStep == WalkthroughStep.SCANNER) askedStep = null
            }
        }
    }

    // Auto-advance only when the current step's permission transitions false -> true while on that step.
    val stepGranted = when (step) {
        WalkthroughStep.OVERLAY -> setup.grants.overlay
        WalkthroughStep.SCANNER -> setup.grants.scanner
        WalkthroughStep.NOTIFICATIONS -> setup.grants.notifications
        WalkthroughStep.WALLET -> wallet.address != null
        WalkthroughStep.WELCOME, WalkthroughStep.READY -> false
    }
    var grantedOnEntry by rememberSaveable(step) { mutableStateOf(stepGranted) }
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
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
                    }
                }
            }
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
                unlock = unlock,
                onAskUnlock = { askedStep = current },
                onGuidePageStep = { pageStep ->
                    if (pageStep >= 0) {
                        guideCue = current to pageStep
                    } else if (guideCue?.first == current) {
                        guideCue = null
                    }
                },
            )
        }

        WalkthroughBottomBar(
            step = step,
            setup = setup,
            wallet = wallet,
            unlockStage = unlockStage(step, setup, unlock),
            guidePageStep = guidePageStep,
            onNext = ::goNext,
            onAllowOverlay = {
                if (actions.onAllowOverlay()) awaitingSetting = WalkthroughStep.OVERLAY
            },
            onOpenAccessibility = {
                if (actions.onOpenAccessibility()) awaitingSetting = WalkthroughStep.SCANNER
            },
            onOpenAppInfo = {
                if (actions.onOpenAppInfo()) awaitingAppInfo = true
            },
            onNormalSteps = {
                if (blockedStep == step) blockedStep = null
                if (askedStep == step) askedStep = null
                unlockDone = true
            },
            onAllowNotifications = actions.onAllowNotifications,
            onConnectWallet = onConnectWallet,
            onStartPillAndClose = {
                if (setup.grants.overlay && !setup.pillOn) actions.onPillChange(true)
                onClose()
            },
            onExploreSandbox = onFinishToSandbox,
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

        Box(Modifier.widthIn(min = 56.dp).heightIn(min = 48.dp), contentAlignment = Alignment.CenterEnd) {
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
    unlock: UnlockProgress,
    onAskUnlock: () -> Unit,
    onGuidePageStep: (Int) -> Unit,
) {
    val stage = unlockStage(step, setup, unlock)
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
                    if (setup.hasScanner) {
                        "Scouter stays docked beside X and Telegram so you can inspect charts, CoinGecko safety checks, and swap without switching apps."
                    } else {
                        "Copy a ticker or share text from any app — Scouter checks charts and CoinGecko safety signals and lets you swap without switching apps."
                    },
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(18.dp))
                GuideStage(WelcomeGuideScene)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (setup.hasScanner) {
                        "Setup takes under a minute. Skip any step you like."
                    } else {
                        "Setup takes under a minute. Share → Scouter also works from any app with no permissions."
                    },
                    style = HudType.Label,
                    color = TextMuted,
                )
            }

            WalkthroughStep.OVERLAY -> {
                StepBadge("Step $stepNumber of $totalSetupSteps", granted = setup.grants.overlay)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (stage == UnlockStage.APP_INFO) "Unlock the floating pill" else "Allow the floating pill",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when (stage) {
                        UnlockStage.NONE ->
                            "Android needs \"Display over other apps\" so the Scouter pill can float at the edge of your screen."
                        UnlockStage.TRY -> "The pill needs \"Display over other apps\". $FIRST_TRY_NOTE"
                        UnlockStage.APP_INFO -> unlockLede(setup)
                    },
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(18.dp))
                LockableGuideStage(
                    normal = OverlayGuide,
                    firstTry = OverlayTryGuide,
                    stage = stage,
                    granted = setup.grants.overlay,
                    onPageStep = onGuidePageStep,
                )
                if (stage == UnlockStage.NONE && !setup.grants.overlay && setup.lock.canRestrict(WalkthroughStep.OVERLAY)) {
                    Spacer(Modifier.height(12.dp))
                    RestrictedRescueChip(onClick = onAskUnlock)
                }
            }

            WalkthroughStep.SCANNER -> {
                StepBadge("Step $stepNumber of $totalSetupSteps", granted = setup.grants.scanner)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (stage == UnlockStage.APP_INFO) "Unlock the scanner" else "Turn on the scanner",
                    Modifier.semantics { heading() },
                    style = AppType.ScreenTitle,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when (stage) {
                        UnlockStage.NONE ->
                            "With the scanner on, the pill lights up when a ticker or mint appears in X or Telegram."
                        UnlockStage.TRY -> "The scanner is an Accessibility service. $FIRST_TRY_NOTE"
                        UnlockStage.APP_INFO -> unlockLede(setup)
                    },
                    style = AppType.Lede,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(18.dp))
                val scannerNormal = ScannerGuideScene
                val scannerFirstTry = ScannerTryGuideScene
                if (scannerNormal != null && scannerFirstTry != null) {
                    LockableGuideStage(
                        normal = scannerNormal,
                        firstTry = scannerFirstTry,
                        stage = stage,
                        granted = setup.grants.scanner,
                        onPageStep = onGuidePageStep,
                    )
                }
                // In the unlock nothing sits between the guide's arrow and the button it points at.
                if (stage != UnlockStage.APP_INFO && !setup.grants.scanner) {
                    Spacer(Modifier.height(12.dp))
                    if (stage == UnlockStage.NONE && setup.lock.canRestrict(WalkthroughStep.SCANNER)) {
                        RestrictedRescueChip(onClick = onAskUnlock)
                        Spacer(Modifier.height(8.dp))
                    }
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
                Spacer(Modifier.height(18.dp))
                GuideStage(NotificationsGuide, granted = setup.grants.notifications)
                if (!setup.grants.notifications) {
                    Spacer(Modifier.height(14.dp))
                    StepHintRow("No marketing or spam", "Only the pill's Stop control and price alerts you turn on yourself.")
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
                    when {
                        setup.pillOn && setup.hasScanner ->
                            "Your floating pill is live. Start scouting, or try the full flow safely in Sandbox first."
                        setup.pillOn ->
                            "Your floating pill is live. Copy a ticker or use Share → Scouter from any app, or try Sandbox first."
                        setup.grants.overlay && setup.hasScanner ->
                            "Turn on the floating pill now, or try the full pill and paper-swap flow safely in Sandbox first."
                        setup.grants.overlay ->
                            "Turn on the floating pill now, or try the clipboard pill and paper-swap flow safely in Sandbox first."
                        else ->
                            "You can search any token on Home, share text to Scouter from any app, or practice in Sandbox anytime."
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
    unlockStage: UnlockStage,
    guidePageStep: Int,
    onNext: () -> Unit,
    onAllowOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onNormalSteps: () -> Unit,
    onAllowNotifications: () -> Unit,
    onConnectWallet: () -> Unit,
    onStartPillAndClose: () -> Unit,
    onExploreSandbox: () -> Unit,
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
                QuietAction("Explore Sandbox first", onExploreSandbox, color = TextSecondary)
            }

            WalkthroughStep.OVERLAY -> {
                if (setup.grants.overlay) {
                    PrimaryCta("Continue", onClick = onNext, accent = Mint)
                } else if (unlockStage == UnlockStage.APP_INFO) {
                    AppInfoButton(guidePageStep, onOpenAppInfo)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        QuietAction("Back to the normal steps", onNormalSteps, color = TextSecondary)
                        QuietAction("Skip for now", onNext, color = TextSecondary)
                    }
                } else {
                    PrimaryCta("Open Display over other apps", onClick = onAllowOverlay, accent = IrisMint)
                    Spacer(Modifier.height(4.dp))
                    QuietAction("Skip for now", onNext, color = TextSecondary)
                }
            }

            WalkthroughStep.SCANNER -> {
                if (setup.grants.scanner) {
                    PrimaryCta("Continue", onClick = onNext, accent = Mint)
                } else if (unlockStage == UnlockStage.APP_INFO) {
                    AppInfoButton(guidePageStep, onOpenAppInfo)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        QuietAction("Back to the normal steps", onNormalSteps, color = TextSecondary)
                        QuietAction("Use clipboard mode", onNext, color = TextSecondary)
                    }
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

/** The unlock's own button: the guide above points down at it, and a fingertip presses it as it does in the pictures. */
@Composable
private fun AppInfoButton(guidePageStep: Int, onClick: () -> Unit) {
    val cue = rememberGuideCue(active = guidePageStep == RestrictedAppInfoStep)
    PrimaryCta(
        "Open App info",
        onClick = onClick,
        modifier = Modifier.guideCue(cue, corner = 16.dp),
        accent = Amber,
    )
}

/** What a locked switch's first try is for, on an install Android locks. */
private const val FIRST_TRY_NOTE =
    "Apps installed from a file get it in two goes: Android blocks the first try, then lets you unlock it once in App info."

/** The unlock in App info: certain on a file install, a likely reason otherwise. */
private fun unlockLede(setup: SetupState): String = if (setup.lock.fileInstall) {
    "Android blocked the switch. Allow restricted settings for Scouter once in App info, then turn the switch on."
} else {
    "If Android said \"App was denied access\", allow restricted settings for Scouter once in App info, then turn the switch on."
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
            Text("Switch blocked by Android?", style = HudType.ValueStrong, color = Amber)
            Spacer(Modifier.height(2.dp))
            Text("See the one-time unlock in App info", style = HudType.Caption, color = TextSecondary)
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
