package trade.scouter.app.ui.home

import android.app.Application
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import trade.scouter.app.BuildConfig
import trade.scouter.app.ScouterApp

/** Grants, the pill toggle and the setup card. [refresh] runs on every MainActivity resume. */
class SetupViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ScouterApp
    private val settings = app.settings
    private val grants = MutableStateFlow(readGrants())

    /** How the app was installed does not change while it runs. */
    private val lock = if (BuildConfig.HAS_SCANNER) readSettingsLock(application) else SettingsLock()

    private data class PersistedSetup(
        val pillEnabled: Boolean,
        val scanEnabled: Boolean,
        val onboardingDismissed: Boolean,
        val walkthroughSeen: Boolean,
    )

    private val persisted = combine(
        settings.pillEnabled,
        settings.scanEnabled,
        settings.onboardingDismissed,
        settings.walkthroughSeen,
        ::PersistedSetup,
    )

    private val running = app.scanner?.running ?: MutableStateFlow(false)

    val state: StateFlow<SetupState> =
        combine(grants, running, persisted, settings.readXPosts) { grants, running, prefs, readXPosts ->
            SetupState(
                hasScanner = BuildConfig.HAS_SCANNER,
                grants = grants,
                pillEnabled = prefs.pillEnabled,
                pillRunning = running,
                scanEnabled = prefs.scanEnabled,
                onboardingDismissed = prefs.onboardingDismissed,
                readXPosts = readXPosts,
                walkthroughSeen = prefs.walkthroughSeen,
                lock = lock,
            )
        }.onEach {
            // Once everything is set up the card is gone for good, even if the pill is stopped later.
            if (it.hasScanner && it.setupDone && !it.onboardingDismissed) dismissOnboarding()
            if (it.hasScanner && it.setupDone && !it.walkthroughSeen) markWalkthroughSeen()
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            // Hidden until DataStore answers, so neither card nor walkthrough flashes on launch.
            SetupState(
                BuildConfig.HAS_SCANNER,
                grants.value,
                scanEnabled = false,
                onboardingDismissed = true,
                walkthroughSeen = true,
                lock = lock,
                ready = BuildConfig.HAS_SCANNER,
            ),
        )

    /** Re-reads grants and restarts the pill if it was left on. Call while the activity is visible. */
    fun refresh() {
        val previous = grants.value
        grants.value = readGrants()
        if (!BuildConfig.HAS_SCANNER) return
        if (!previous.scanner && grants.value.scanner) app.scope.launch { settings.onScannerGranted() }
        viewModelScope.launch {
            val current = SetupState(
                hasScanner = BuildConfig.HAS_SCANNER,
                grants = grants.value,
                pillEnabled = settings.pillEnabled.first(),
                pillRunning = running.value,
            )
            if (current.shouldRestorePill || current.shouldRefreshNotification(previous)) app.scanner?.startPill()
        }
    }

    fun setPill(on: Boolean) {
        if (!BuildConfig.HAS_SCANNER) return
        app.scope.launch { settings.setPillEnabled(on) }
        if (on) app.scanner?.startPill() else app.scanner?.stopPill()
    }

    fun setScanEnabled(on: Boolean) {
        app.scope.launch { settings.setScanEnabled(on) }
    }

    fun setReadXPosts(on: Boolean) {
        app.scope.launch { settings.setReadXPosts(on) }
    }

    fun dismissOnboarding() {
        app.scope.launch { settings.setOnboardingDismissed() }
    }

    fun markWalkthroughSeen() {
        app.scope.launch { settings.setWalkthroughSeen() }
    }

    /** Synchronous grant read for ON_RESUME checks before Compose recomposes the refreshed StateFlow. */
    fun readLiveGrants(): Grants = readGrants()

    private fun readGrants() = Grants(
        overlay = BuildConfig.HAS_SCANNER && Settings.canDrawOverlays(app),
        notifications = NotificationManagerCompat.from(app).areNotificationsEnabled(),
        scanner = app.scanner?.accessibilityEnabled == true,
    )
}
