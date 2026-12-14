package trade.scouter.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Android's lock on file installs: which guide each lockable step shows, for both builds. */
class UnlockStageTest {
    private val android16File = SettingsLock(supportsRestricted = true, fileInstall = true, coversOverlay = true)
    private val android16Store = SettingsLock(supportsRestricted = true, fileInstall = false, coversOverlay = true)
    private val android14File = SettingsLock(supportsRestricted = true, fileInstall = true, coversOverlay = false)
    private val android12 = SettingsLock(supportsRestricted = false, fileInstall = false, coversOverlay = false)
    private val none = UnlockProgress()

    private fun stage(step: WalkthroughStep, setup: SetupState, progress: UnlockProgress = none) =
        unlockStage(step, setup, progress)

    @Test
    fun `store build from a file on Android 16 starts the pill step with the first try`() {
        val store = SetupState(hasScanner = false, lock = android16File)
        assertEquals(UnlockStage.TRY, stage(WalkthroughStep.OVERLAY, store))
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.SCANNER, store))
    }

    @Test
    fun `scanner build from a file on Android 16 unlocks at the pill step, and the scanner step is then normal`() {
        val scanner = SetupState(hasScanner = true, lock = android16File)
        assertEquals(UnlockStage.TRY, stage(WalkthroughStep.OVERLAY, scanner))
        // The pill granted after the unlock proves the lock is gone for the scanner too.
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.SCANNER, scanner.copy(grants = Grants(overlay = true))))
        // Same session, unlocked in App info but the pill skipped.
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.SCANNER, scanner, UnlockProgress(unlocked = true)))
    }

    @Test
    fun `before Android 16 only Accessibility is locked and Overlay never enters App info`() {
        val store = SetupState(hasScanner = false, lock = android14File)
        assertFalse(android14File.canRestrict(WalkthroughStep.OVERLAY))
        assertTrue(android14File.canRestrict(WalkthroughStep.SCANNER))
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, store))
        assertEquals(
            UnlockStage.NONE,
            stage(WalkthroughStep.OVERLAY, store, UnlockProgress(blockedStep = WalkthroughStep.OVERLAY)),
        )
        assertEquals(
            UnlockStage.NONE,
            stage(WalkthroughStep.OVERLAY, store, UnlockProgress(askedStep = WalkthroughStep.OVERLAY)),
        )
        val scanner = SetupState(hasScanner = true, lock = android14File, grants = Grants(overlay = true))
        // An unlocked overlay says nothing about the lock here.
        assertFalse(scanner.lockCleared)
        assertEquals(UnlockStage.TRY, stage(WalkthroughStep.SCANNER, scanner))
    }

    @Test
    fun `before Android 13 restricted settings do not exist for any step`() {
        val setup = SetupState(hasScanner = true, lock = android12)
        assertFalse(android12.canRestrict(WalkthroughStep.OVERLAY))
        assertFalse(android12.canRestrict(WalkthroughStep.SCANNER))
        assertEquals(
            UnlockStage.NONE,
            stage(WalkthroughStep.OVERLAY, setup, UnlockProgress(blockedStep = WalkthroughStep.OVERLAY, askedStep = WalkthroughStep.OVERLAY)),
        )
        assertEquals(
            UnlockStage.NONE,
            stage(WalkthroughStep.SCANNER, setup, UnlockProgress(blockedStep = WalkthroughStep.SCANNER, askedStep = WalkthroughStep.SCANNER)),
        )
    }

    @Test
    fun `blocked or asked state is scoped to the step that triggered it`() {
        val scanner = SetupState(hasScanner = true, lock = android16File)
        val overlayBlocked = UnlockProgress(blockedStep = WalkthroughStep.OVERLAY)
        assertEquals(UnlockStage.APP_INFO, stage(WalkthroughStep.OVERLAY, scanner, overlayBlocked))
        // Skipping Overlay without unlocking leaves Scanner at TRY, not APP_INFO.
        assertEquals(UnlockStage.TRY, stage(WalkthroughStep.SCANNER, scanner, overlayBlocked))

        val overlayAsked = UnlockProgress(askedStep = WalkthroughStep.OVERLAY)
        assertEquals(UnlockStage.APP_INFO, stage(WalkthroughStep.OVERLAY, scanner, overlayAsked))
        assertEquals(UnlockStage.TRY, stage(WalkthroughStep.SCANNER, scanner, overlayAsked))
    }

    @Test
    fun `adb and app store installs on Android 16 show normal steps until that switch is blocked`() {
        for (hasScanner in listOf(false, true)) {
            val setup = SetupState(hasScanner = hasScanner, lock = android16Store)
            assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, setup))
            assertEquals(
                UnlockStage.APP_INFO,
                stage(WalkthroughStep.OVERLAY, setup, UnlockProgress(blockedStep = WalkthroughStep.OVERLAY)),
            )
            assertEquals(
                UnlockStage.APP_INFO,
                stage(WalkthroughStep.OVERLAY, setup, UnlockProgress(askedStep = WalkthroughStep.OVERLAY)),
            )
        }
    }

    @Test
    fun `a blocked first try leads to App info, and coming back from App info to the switch`() {
        val store = SetupState(hasScanner = false, lock = android16File)
        assertEquals(
            UnlockStage.APP_INFO,
            stage(WalkthroughStep.OVERLAY, store, UnlockProgress(blockedStep = WalkthroughStep.OVERLAY)),
        )
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, store, UnlockProgress(unlocked = true)))
        // Still blocked after App info: the unlock again.
        assertEquals(
            UnlockStage.APP_INFO,
            stage(WalkthroughStep.OVERLAY, store, UnlockProgress(blockedStep = WalkthroughStep.OVERLAY, unlocked = true)),
        )
    }

    @Test
    fun `a granted switch never shows an unlock, and other steps never do`() {
        val granted = SetupState(hasScanner = true, lock = android16File, grants = Grants(overlay = true, scanner = true))
        val blockedOverlay = UnlockProgress(blockedStep = WalkthroughStep.OVERLAY, askedStep = WalkthroughStep.OVERLAY)
        val blockedScanner = UnlockProgress(blockedStep = WalkthroughStep.SCANNER, askedStep = WalkthroughStep.SCANNER)
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, granted, blockedOverlay))
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.SCANNER, granted, blockedScanner))
        val locked = SetupState(hasScanner = true, lock = android16File)
        for (step in listOf(WalkthroughStep.WELCOME, WalkthroughStep.NOTIFICATIONS, WalkthroughStep.WALLET, WalkthroughStep.READY)) {
            assertEquals(UnlockStage.NONE, stage(step, locked, UnlockProgress(blockedStep = step, askedStep = step)))
        }
    }

    @Test
    fun `each build keeps its own steps`() {
        assertEquals(
            listOf(
                WalkthroughStep.WELCOME,
                WalkthroughStep.OVERLAY,
                WalkthroughStep.NOTIFICATIONS,
                WalkthroughStep.WALLET,
                WalkthroughStep.READY,
            ),
            walkthroughSteps(hasScanner = false),
        )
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
    }
}
