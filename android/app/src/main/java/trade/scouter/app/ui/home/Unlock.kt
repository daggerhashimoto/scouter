package trade.scouter.app.ui.home

import android.content.Context
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Android's lock on apps installed from a file (Android 13 and later). Some settings stay greyed out
 * until the user allows "restricted settings" for the app once in App info: Accessibility, and from
 * Android 16 also Display over other apps. App info only offers that after Android has shown its
 * "App was denied access" dialog once, so the way through is always the same: try the switch, Close,
 * App info, the three dots, Allow restricted settings, PIN or fingerprint, back, and the switch again.
 * Allowing it once unlocks every locked setting of the app.
 *
 * An app cannot read the lock itself (the app op behind it is read-restricted), but it can read how it
 * was installed, which is what Android decides by: a local or downloaded file is locked, an app store
 * or adb install is not.
 */
data class SettingsLock(
    /** This Android version has restricted settings at all (Android 13 / API 33 and later). */
    val supportsRestricted: Boolean = false,
    /** Installed from a file, so Android locks the settings below until they are allowed once. */
    val fileInstall: Boolean = false,
    /** This Android version locks Display over other apps as well as Accessibility (Android 16 and later). */
    val coversOverlay: Boolean = false,
) {
    /** True when this Android version can restrict [step] (independent of install source). */
    fun canRestrict(step: WalkthroughStep): Boolean = when (step) {
        WalkthroughStep.OVERLAY -> supportsRestricted && coversOverlay
        WalkthroughStep.SCANNER -> supportsRestricted
        else -> false
    }
}

/** Reads how this app was installed. */
fun readSettingsLock(context: Context): SettingsLock {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return SettingsLock()
    val coversOverlay = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA
    val source = try {
        context.packageManager.getInstallSourceInfo(context.packageName).packageSource
    } catch (_: Exception) {
        return SettingsLock(supportsRestricted = true, coversOverlay = coversOverlay)
    }
    return SettingsLock(
        supportsRestricted = true,
        fileInstall = source == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE ||
            source == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE,
        coversOverlay = coversOverlay,
    )
}

/** Which guide a step with a lockable switch shows. */
enum class UnlockStage {
    /** The step's own guide: open the setting and turn the switch on. */
    NONE,

    /** First try on a locked install: Android blocks the switch once, which is what makes App info offer the unlock. */
    TRY,

    /** The switch was blocked: allow restricted settings in App info, then try the switch again. */
    APP_INFO,
}

/**
 * What the walkthrough has seen of the lock in this session.
 *
 * @param blockedStep step whose Android setting came back without the grant (most likely "App was denied access").
 * @param unlocked came back from App info after the unlock guide, or chose the normal steps.
 * @param askedStep step for which the user opened the unlock guide by hand ("Switch blocked by Android?").
 */
data class UnlockProgress(
    val blockedStep: WalkthroughStep? = null,
    val unlocked: Boolean = false,
    val askedStep: WalkthroughStep? = null,
)

/** The guide [step] shows. Only Display over other apps (Android 16+) and Accessibility (Android 13+) can be locked. */
fun unlockStage(step: WalkthroughStep, setup: SetupState, progress: UnlockProgress): UnlockStage {
    if (!setup.hasScanner) return UnlockStage.NONE
    val lockable = when (step) {
        WalkthroughStep.OVERLAY -> !setup.grants.overlay && setup.lock.canRestrict(step)
        WalkthroughStep.SCANNER -> !setup.grants.scanner && setup.lock.canRestrict(step)
        else -> false
    }
    if (!lockable) return UnlockStage.NONE
    if (progress.blockedStep == step || progress.askedStep == step) return UnlockStage.APP_INFO
    if (progress.unlocked || setup.lockCleared) return UnlockStage.NONE
    return if (setup.lock.fileInstall) UnlockStage.TRY else UnlockStage.NONE
}
