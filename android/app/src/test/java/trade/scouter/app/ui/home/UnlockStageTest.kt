package trade.scouter.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

/** Android's lock on file installs: which guide each lockable step shows, for both builds. */
class UnlockStageTest {
    private val android16File = SettingsLock(fileInstall = true, coversOverlay = true)
    private val android14File = SettingsLock(fileInstall = true, coversOverlay = false)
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
    fun `before Android 16 only Accessibility is locked`() {
        val store = SetupState(hasScanner = false, lock = android14File)
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, store))
        val scanner = SetupState(hasScanner = true, lock = android14File, grants = Grants(overlay = true))
        // An unlocked overlay says nothing about the lock here.
        assertEquals(UnlockStage.TRY, stage(WalkthroughStep.SCANNER, scanner))
    }

    @Test
    fun `adb and app store installs show the normal steps until a switch is blocked`() {
        for (hasScanner in listOf(false, true)) {
            val setup = SetupState(hasScanner = hasScanner)
            assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, setup))
            assertEquals(UnlockStage.APP_INFO, stage(WalkthroughStep.OVERLAY, setup, UnlockProgress(blocked = true)))
            assertEquals(UnlockStage.APP_INFO, stage(WalkthroughStep.OVERLAY, setup, UnlockProgress(asked = true)))
        }
    }

    @Test
    fun `a blocked first try leads to App info, and coming back from App info to the switch`() {
        val store = SetupState(hasScanner = false, lock = android16File)
        assertEquals(UnlockStage.APP_INFO, stage(WalkthroughStep.OVERLAY, store, UnlockProgress(blocked = true)))
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, store, UnlockProgress(unlocked = true)))
        // Still blocked after App info: the unlock again.
        assertEquals(
            UnlockStage.APP_INFO,
            stage(WalkthroughStep.OVERLAY, store, UnlockProgress(blocked = true, unlocked = true)),
        )
    }

    @Test
    fun `a granted switch never shows an unlock, and other steps never do`() {
        val granted = SetupState(hasScanner = true, lock = android16File, grants = Grants(overlay = true, scanner = true))
        val blocked = UnlockProgress(blocked = true, asked = true)
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.OVERLAY, granted, blocked))
        assertEquals(UnlockStage.NONE, stage(WalkthroughStep.SCANNER, granted, blocked))
        val locked = SetupState(hasScanner = true, lock = android16File)
        for (step in listOf(WalkthroughStep.WELCOME, WalkthroughStep.NOTIFICATIONS, WalkthroughStep.WALLET, WalkthroughStep.READY)) {
            assertEquals(UnlockStage.NONE, stage(step, locked, blocked))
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
