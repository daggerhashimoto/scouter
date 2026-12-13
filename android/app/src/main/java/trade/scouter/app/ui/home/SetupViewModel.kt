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
import trade.scouter.app.overlay.PillService
import trade.scouter.app.scanner.ScouterAccessibilityService

/** Grants, the pill toggle and the setup card. [refresh] runs on every MainActivity resume. */
class SetupViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ScouterApp
    private val settings = app.settings
    private val grants = MutableStateFlow(readGrants())

    private val persisted = combine(settings.pillEnabled, settings.scanEnabled, settings.onboardingDismissed, ::Triple)

    val state: StateFlow<SetupState> =
        combine(grants, app.overlay.running, persisted, settings.readXPosts) { grants, running, prefs, readXPosts ->
            val (pillEnabled, scanEnabled, dismissed) = prefs
            SetupState(BuildConfig.HAS_SCANNER, grants, pillEnabled, running, scanEnabled, dismissed, readXPosts)
        }.onEach {
            // Once everything is set up the card is gone for good, even if the pill is stopped later.
            if (it.setupDone && !it.onboardingDismissed) dismissOnboarding()
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            // Hidden until DataStore answers, so a dismissed card never flashes on launch.
            SetupState(BuildConfig.HAS_SCANNER, grants.value, scanEnabled = false, onboardingDismissed = true),
        )

    /** Re-reads grants and restarts the pill if it was left on. Call while the activity is visible. */
    fun refresh() {
        val previous = grants.value
        grants.value = readGrants()
        if (!previous.scanner && grants.value.scanner) app.scope.launch { settings.onScannerGranted() }
        viewModelScope.launch {
            val current = SetupState(
                hasScanner = BuildConfig.HAS_SCANNER,
                grants = grants.value,
                pillEnabled = settings.pillEnabled.first(),
                pillRunning = app.overlay.running.value,
            )
            if (current.shouldRestorePill || current.shouldRefreshNotification(previous)) PillService.start(app)
        }
    }

    fun setPill(on: Boolean) {
        app.scope.launch { settings.setPillEnabled(on) }
        if (on) PillService.start(app) else PillService.stop(app)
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

    private fun readGrants() = Grants(
        overlay = Settings.canDrawOverlays(app),
        notifications = NotificationManagerCompat.from(app).areNotificationsEnabled(),
        scanner = BuildConfig.HAS_SCANNER && ScouterAccessibilityService.isEnabled(app),
    )
}
