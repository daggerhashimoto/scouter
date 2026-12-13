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
) {
    /** Toggles show what is running, never a wish that a missing grant blocks. */
    val pillOn: Boolean get() = pillRunning

    /** The scanner switch is on only when Android has the service enabled too. */
    val scanOn: Boolean get() = hasScanner && grants.scanner && scanEnabled

    /** Pausing detection also pauses X reading without erasing the user's preference. */
    val xPostsOn: Boolean get() = scanOn && readXPosts

    val setupDone: Boolean
        get() = grants.overlay && (!hasScanner || grants.scanner) && pillOn

    /** A running pill always needs a visible stop switch, including clipboard-only use. */
    val showOnboarding: Boolean get() = !onboardingDismissed && !pillOn

    /** On app start or resume: bring the pill back if the user left it on and the grant is still there. */
    val shouldRestorePill: Boolean get() = pillEnabled && grants.overlay && !pillRunning

    /** A foreground notification first posted without permission needs posting again on grant. */
    fun shouldRefreshNotification(previous: Grants): Boolean =
        pillEnabled && pillRunning && grants.overlay && !previous.notifications && grants.notifications
}
