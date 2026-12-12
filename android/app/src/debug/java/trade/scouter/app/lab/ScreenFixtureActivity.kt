package trade.scouter.app.lab

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import trade.scouter.app.ui.components.obsidianBackdrop
import trade.scouter.app.BuildConfig
import trade.scouter.app.ScouterFrame
import trade.scouter.app.Tab
import trade.scouter.app.WalletUiState
import trade.scouter.app.ui.home.Grants
import trade.scouter.app.ui.home.HomeScreen
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupState
import trade.scouter.app.ui.settings.SettingsScreen
import trade.scouter.app.ui.spotted.SpottedBody
import trade.scouter.app.ui.spotted.SpottedPrices
import trade.scouter.app.ui.spotted.SpottedPreview
import trade.scouter.app.sheet.ReceiptStyle
import trade.scouter.app.ui.theme.ScouterTheme

/**
 * Debug-only design fixtures: the tab screens with made-up state that the phone can't reach by
 * tapping (onboarding already dismissed, a connected wallet, the empty Spotted log, the scanner
 * flavor's settings). Every action is a no-op. Exported so adb can pick the fixture:
 *
 * `adb shell am start -n trade.scouter.app/.lab.ScreenFixtureActivity --es screen home-setup`
 *
 * Screens: `home-setup`, `home-first-run` (no grants), `home-connected`, `home-signed-in`, `spotted-empty`, `spotted-history`, `settings-scanner`.
 * Trade sheet ([SheetFixtures]): `receipt-paper`, `receipt-onchain`, `confirm-swap`, `confirm-risk` (no wallet calls),
 * `hold` (completion only logs), `insufficient`,
 * `holders`, and the share images `receipt-image-paper`, `receipt-image-onchain` (`--es style B` for the ticket),
 * `receipt-image-batch` (every case, A and B, to `cache/receipt-fixtures/`). Fixtures lock to portrait.
 */
class ScreenFixtureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val screen = intent.getStringExtra("screen") ?: "home-setup"
        val address = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (screen in SheetFixtures.SCREENS) {
            setContent {
                ScouterTheme {
                    Box(Modifier.fillMaxSize().obsidianBackdrop()) { SheetFixtures.Screen(screen, onClose = ::finish, style = if (intent.getStringExtra("style") == "B") ReceiptStyle.TICKET else ReceiptStyle.HERO) }
                }
            }
            return
        }
        setContent {
            ScouterTheme {
                val tab = when {
                    screen.startsWith("spotted") -> Tab.Spotted
                    screen.startsWith("settings") -> Tab.Settings
                    else -> Tab.Home
                }
                ScouterFrame(tab, onSelect = {}) { modifier ->
                    when (screen) {
                        "spotted-empty" -> SpottedBody(emptyList(), SpottedPrices(), 0, {}, {}, modifier, onOpenSandbox = {})
                        "spotted-history" -> Box(modifier) { SpottedPreview() }
                        "settings-scanner", "settings-scanner-on" -> SettingsScreen(
                            SetupState(
                                hasScanner = true,
                                grants = Grants(overlay = true, notifications = true, scanner = screen == "settings-scanner-on"),
                                pillRunning = true,
                            ),
                            SetupActions(),
                            onOpenLab = {},
                            modifier = modifier,
                        )
                        else -> {
                            val setup = when (screen) {
                                "home-setup" -> SetupState(BuildConfig.HAS_SCANNER, Grants(overlay = true, notifications = false))
                                "home-first-run" -> SetupState(hasScanner = true)
                                else -> SetupState(BuildConfig.HAS_SCANNER, Grants(true, true, true), pillRunning = true, onboardingDismissed = true)
                            }
                            val wallet = when (screen) {
                                "home-connected" -> WalletUiState(address = address)
                                "home-signed-in" -> WalletUiState(address = address, signedIn = true)
                                else -> WalletUiState()
                            }
                            HomeScreen(setup, SetupActions(), wallet, {}, {}, {}, {}, modifier, onOpenSandbox = {})
                        }
                    }
                }
            }
        }
    }
}
