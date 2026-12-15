package trade.scouter.app.ui.home

/** Android grants the pill depends on, read fresh on every resume. */
data class Grants(
    /** "Display over other apps": required for the pill. */
    val overlay: Boolean = false,
    /** Lets the pill's "Scouter pill is on" notification show. The pill runs without it. */
    val notifications: Boolean = false,
    /** Scanner flavor: the accessibility service is switched on in Android settings. */
    val scanner: Boolean = false,
)

/** Pill and onboarding state shared by the Home setup card and Settings. Pure, so it is unit-tested. */
data class SetupState(
    val hasScanner: Boolean,
    val grants: Grants = Grants(),
    /** The persisted "Start pill" wish. */
    val pillEnabled: Boolean = false,
    /** The pill service is actually showing the pill. */
    val pillRunning: Boolean = false,
    /** The persisted scanner switch (scanner flavor); it only matters while [Grants.scanner] is on. */
    val scanEnabled: Boolean = true,
    val onboardingDismissed: Boolean = false,
    val readXPosts: Boolean = true,
    /** True once the full-screen setup walkthrough has been seen or skipped. */
    val walkthroughSeen: Boolean = true,
    /** Whether Android locks some of the grants above until "Allow restricted settings" (see [SettingsLock]). */
    val lock: SettingsLock = SettingsLock(),
    /** False during Standard’s initial preferences read. */
    val ready: Boolean = true,
) {
    /** Toggles show what is running, never a wish that a missing grant blocks. */
    val pillOn: Boolean get() = pillRunning

    /** The scanner switch is on only when Android has the service enabled too. */
    val scanOn: Boolean get() = hasScanner && grants.scanner && scanEnabled

    /** Pausing detection also pauses X reading without erasing the user's preference. */
    val xPostsOn: Boolean get() = scanOn && readXPosts

    val setupDone: Boolean
        get() = !hasScanner || (grants.overlay && grants.scanner && pillOn)

    /** A running pill always needs a visible stop switch, including clipboard-only use. */
    val showOnboarding: Boolean get() = hasScanner && !onboardingDismissed && !pillOn

    /** First-run only: show the full-screen visual walkthrough before setup is completed or dismissed. */
    val shouldAutoShowWalkthrough: Boolean
        get() = !walkthroughSeen && !onboardingDismissed && (!hasScanner || (!setupDone && !pillOn))

    /** A locked setting that is granted shows the lock on a file install has been cleared already. */
    val lockCleared: Boolean get() = grants.scanner || (lock.coversOverlay && grants.overlay)

    /** Count of ungranted permissions covered by the guided walkthrough. */
    val missingPermissionCount: Int
        get() = if (!hasScanner) 0 else (if (!grants.overlay) 1 else 0) +
            (if (!grants.scanner) 1 else 0) +
            (if (!grants.notifications) 1 else 0)

    /** On app start or resume: bring the pill back if the user left it on and the grant is still there. */
    val shouldRestorePill: Boolean get() = hasScanner && pillEnabled && grants.overlay && !pillRunning

    /** A foreground notification first posted without permission needs posting again on grant. */
    fun shouldRefreshNotification(previous: Grants): Boolean =
        hasScanner && pillEnabled && pillRunning && grants.overlay && !previous.notifications && grants.notifications
}

/** Ordered beats of the full-screen visual setup walkthrough. */
enum class WalkthroughStep {
    WELCOME,
    OVERLAY,
    SCANNER,
    NOTIFICATIONS,
    WALLET,
    READY,
}

/** Standard has a single introduction. Permission steps belong to Full Scanner. */
fun walkthroughSteps(hasScanner: Boolean): List<WalkthroughStep> = buildList {
    add(WalkthroughStep.WELCOME)
    if (!hasScanner) return@buildList
    add(WalkthroughStep.OVERLAY)
    add(WalkthroughStep.SCANNER)
    add(WalkthroughStep.NOTIFICATIONS)
    add(WalkthroughStep.WALLET)
    add(WalkthroughStep.READY)
}

/** First missing setup step for jumping straight to what still needs attention; Welcome when complete. */
fun firstIncompleteWalkthroughStep(setup: SetupState, walletConnected: Boolean): WalkthroughStep = when {
    !setup.hasScanner -> WalkthroughStep.WELCOME
    !setup.grants.overlay -> WalkthroughStep.OVERLAY
    !setup.grants.scanner -> WalkthroughStep.SCANNER
    !setup.grants.notifications -> WalkthroughStep.NOTIFICATIONS
    !walletConnected -> WalkthroughStep.WALLET
    else -> WalkthroughStep.WELCOME
}
