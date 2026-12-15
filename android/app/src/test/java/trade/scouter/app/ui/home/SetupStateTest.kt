package trade.scouter.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupStateTest {
    private val allGrants = Grants(overlay = true, notifications = true, scanner = true)

    @Test
    fun `allowing notifications after startup republishes Stop only for an active pill`() {
        val old = allGrants.copy(notifications = false)
        val state = SetupState(true, allGrants, pillEnabled = true, pillRunning = true)
        assertTrue(state.shouldRefreshNotification(old))
        assertFalse(state.shouldRefreshNotification(allGrants))
        assertFalse(state.copy(pillEnabled = false).shouldRefreshNotification(old))
        assertFalse(state.copy(pillRunning = false).shouldRefreshNotification(old))
        assertFalse(state.copy(grants = old).shouldRefreshNotification(old))
    }

    @Test
    fun `store starts ready with no grants and ignores saved pill settings on upgrade`() {
        val fresh = SetupState(hasScanner = false, walkthroughSeen = false)
        assertTrue(fresh.setupDone)
        assertFalse(fresh.showOnboarding)
        assertTrue(fresh.shouldAutoShowWalkthrough)
        assertFalse(fresh.copy(walkthroughSeen = true).shouldAutoShowWalkthrough)
        val upgrade = fresh.copy(grants = allGrants, pillEnabled = true)
        assertFalse(upgrade.shouldRestorePill)
        assertFalse(upgrade.copy(pillRunning = true).shouldRefreshNotification(Grants()))
        assertEquals(0, upgrade.missingPermissionCount)
    }

    @Test
    fun `a running pill in clipboard mode keeps its stop control instead of showing setup`() {
        val state = SetupState(hasScanner = true, grants = allGrants.copy(scanner = false), pillEnabled = true, pillRunning = true)
        assertFalse(state.setupDone)
        assertFalse(state.showOnboarding)
        assertTrue(state.copy(pillRunning = false).showOnboarding)
    }

    @Test
    fun `setup is not done until the pill actually runs`() {
        val state = SetupState(hasScanner = true, grants = allGrants, pillEnabled = true, pillRunning = false)
        assertFalse(state.setupDone)
        assertFalse(state.pillOn)
    }

    @Test
    fun `dismissed hides the card even when not done`() {
        assertFalse(SetupState(hasScanner = false, onboardingDismissed = true).showOnboarding)
    }

    @Test
    fun `the pill restores only when wanted, granted and not already running`() {
        assertTrue(SetupState(hasScanner = true, grants = Grants(overlay = true), pillEnabled = true).shouldRestorePill)
        assertFalse(SetupState(hasScanner = true, grants = Grants(overlay = false), pillEnabled = true).shouldRestorePill)
        assertFalse(SetupState(hasScanner = true, grants = Grants(overlay = true), pillEnabled = false).shouldRestorePill)
        assertFalse(
            SetupState(hasScanner = true, grants = Grants(overlay = true), pillEnabled = true, pillRunning = true).shouldRestorePill,
        )
    }

    @Test
    fun `the scan switch is off without the Android grant`() {
        assertFalse(SetupState(hasScanner = true, grants = Grants(scanner = false), scanEnabled = true).scanOn)
        assertTrue(SetupState(hasScanner = true, grants = Grants(scanner = true), scanEnabled = true).scanOn)
        assertFalse(SetupState(hasScanner = false, grants = Grants(scanner = true), scanEnabled = true).scanOn)
    }

    @Test
    fun `X post reading follows detection and respects an independent opt out`() {
        val state = SetupState(hasScanner = true, grants = allGrants)
        assertTrue(state.xPostsOn)
        assertFalse(state.copy(scanEnabled = false).xPostsOn)
        assertFalse(state.copy(grants = allGrants.copy(scanner = false)).xPostsOn)
        assertFalse(state.copy(hasScanner = false).xPostsOn)
        assertFalse(state.copy(readXPosts = false).xPostsOn)
    }

    @Test
    fun `notifications are optional and managed separately in Settings`() {
        val state = SetupState(hasScanner = true, grants = allGrants.copy(notifications = false), pillEnabled = true)
        assertTrue(state.shouldRestorePill)
        assertFalse(state.setupDone)
        assertTrue(state.copy(pillRunning = true).setupDone)
    }

    @Test
    fun `walkthrough auto-shows only on unseen first run before setup is done or dismissed`() {
        val fresh = SetupState(hasScanner = true, walkthroughSeen = false)
        assertTrue(fresh.shouldAutoShowWalkthrough)
        assertFalse(fresh.copy(walkthroughSeen = true).shouldAutoShowWalkthrough)
        assertFalse(fresh.copy(onboardingDismissed = true).shouldAutoShowWalkthrough)
        assertFalse(fresh.copy(grants = allGrants, pillRunning = true).shouldAutoShowWalkthrough)
        assertFalse(fresh.copy(pillRunning = true).shouldAutoShowWalkthrough)
    }

    @Test
    fun `walkthrough steps and missing permission count adapt to scanner vs store flavor`() {
        assertEquals(
            listOf(
                WalkthroughStep.WELCOME,
                WalkthroughStep.OVERLAY,
                WalkthroughStep.SCANNER,
                WalkthroughStep.NOTIFICATIONS,
                WalkthroughStep.WALLET,
                WalkthroughStep.READY,
            ),
            walkthroughSteps(hasScanner = true),
        )
        assertEquals(
            listOf(WalkthroughStep.WELCOME),
            walkthroughSteps(hasScanner = false),
        )
        assertEquals(3, SetupState(hasScanner = true).missingPermissionCount)
        assertEquals(0, SetupState(hasScanner = false).missingPermissionCount)
        assertEquals(0, SetupState(hasScanner = true, grants = allGrants).missingPermissionCount)
    }

    @Test
    fun `first incomplete walkthrough step picks the next missing grant or Welcome when complete`() {
        assertEquals(WalkthroughStep.OVERLAY, firstIncompleteWalkthroughStep(SetupState(hasScanner = true), walletConnected = false))
        assertEquals(
            WalkthroughStep.SCANNER,
            firstIncompleteWalkthroughStep(SetupState(hasScanner = true, grants = Grants(overlay = true)), walletConnected = false),
        )
        assertEquals(
            WalkthroughStep.NOTIFICATIONS,
            firstIncompleteWalkthroughStep(SetupState(hasScanner = true, grants = Grants(overlay = true, scanner = true)), walletConnected = false),
        )
        assertEquals(
            WalkthroughStep.WELCOME,
            firstIncompleteWalkthroughStep(SetupState(hasScanner = false), walletConnected = false),
        )
        assertEquals(
            WalkthroughStep.WALLET,
            firstIncompleteWalkthroughStep(SetupState(hasScanner = true, grants = allGrants), walletConnected = false),
        )
        assertEquals(
            WalkthroughStep.WELCOME,
            firstIncompleteWalkthroughStep(SetupState(hasScanner = true, grants = allGrants), walletConnected = true),
        )
    }
}
