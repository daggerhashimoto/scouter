package trade.scouter.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import kotlinx.coroutines.launch
import trade.scouter.app.alerts.PriceAlertJobService
import trade.scouter.app.lab.LabLog
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.searchQuery
import trade.scouter.app.ui.components.GlassNavBar
import trade.scouter.app.ui.components.NavGlyph
import trade.scouter.app.ui.components.NavItem
import trade.scouter.app.ui.components.obsidianBackdrop
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.home.HomeScreen
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupViewModel
import trade.scouter.app.ui.home.SetupWalkthroughScreen
import trade.scouter.app.ui.home.WalkthroughStep
import trade.scouter.app.ui.home.firstIncompleteWalkthroughStep
import trade.scouter.app.ui.sandbox.SandboxScreen
import trade.scouter.app.ui.settings.SettingsScreen
import trade.scouter.app.ui.spotted.SpottedScreen
import trade.scouter.app.alerts.ScouterSession

internal enum class Tab(val label: String, val glyph: NavGlyph) {
    Home("Home", NavGlyph.Home),
    Spotted("Spotted", NavGlyph.Spotted),
    Sandbox("Sandbox", NavGlyph.Sandbox),
    Settings("Settings", NavGlyph.Settings),
}

class MainActivity : ComponentActivity() {
    private val setup: SetupViewModel by viewModels()

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Denied for good (or never asked twice): only the app's notification settings can change it now.
        if (!granted && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            openNotificationSettings()
        }
        setup.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val app = scouterApp

        setContent {
            ScouterSession {
                val viewModel: MainViewModel = viewModel()
                val wallet by viewModel.uiState.collectAsStateWithLifecycle()
                val setupState by setup.state.collectAsStateWithLifecycle()
                if (!setupState.ready) return@ScouterSession
                var tab by rememberSaveable { mutableStateOf(Tab.Home) }
                var walkthroughOpen by rememberSaveable { mutableStateOf(false) }
                var walkthroughInitialStep by rememberSaveable { mutableStateOf(WalkthroughStep.WELCOME) }
                var autoShown by rememberSaveable { mutableStateOf(false) }
                val reducedMotion = rememberReducedMotion()

                LaunchedEffect(setupState.shouldAutoShowWalkthrough) {
                    if (setupState.shouldAutoShowWalkthrough && !autoShown && !walkthroughOpen) {
                        autoShown = true
                        walkthroughInitialStep = WalkthroughStep.WELCOME
                        walkthroughOpen = true
                    }
                }

                val activeSetupActions = remember(setupActions, setupState, wallet.address) {
                    setupActions.copyWithWalkthrough {
                        walkthroughInitialStep = if (setupState.missingPermissionCount > 0) {
                            firstIncompleteWalkthroughStep(setupState, wallet.address != null)
                        } else {
                            WalkthroughStep.WELCOME
                        }
                        walkthroughOpen = true
                    }
                }

                val welcome = walkthroughOpen || (!BuildConfig.HAS_SCANNER && setupState.shouldAutoShowWalkthrough && !autoShown)
                val tabState = rememberSaveableStateHolder()
                Box(Modifier.fillMaxSize()) {
                    BackHandler(enabled = !welcome && tab != Tab.Home) { tab = Tab.Home }
                    AnimatedContent(
                        targetState = welcome,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                            }
                        },
                        label = "walkthroughHost",
                    ) { showingWalkthrough ->
                        if (showingWalkthrough) {
                            SetupWalkthroughScreen(
                                setup = setupState,
                                actions = activeSetupActions,
                                wallet = wallet,
                                onConnectWallet = { viewModel.connect(this@MainActivity) },
                                onClose = {
                                    setup.markWalkthroughSeen()
                                    walkthroughOpen = false
                                },
                                onFinishToSandbox = {
                                    setup.markWalkthroughSeen()
                                    walkthroughOpen = false
                                    if (BuildConfig.HAS_SCANNER) {
                                        tab = Tab.Sandbox
                                    } else {
                                        tab = Tab.Home
                                        startActivity(SheetActivity.textIntent(this@MainActivity,
                                            trade.scouter.app.ui.sandbox.SAMPLE_MESSAGE, SheetRequest.SOURCE_SANDBOX))
                                    }
                                },
                                initialStep = walkthroughInitialStep,
                                readLiveGrants = setup::readLiveGrants,
                            )
                        } else {
                            ScouterFrame(tab, onSelect = { tab = it }, tabState = tabState) { modifier ->
                                when (tab) {
                                    Tab.Home -> HomeScreen(
                                        setup = setupState,
                                        setupActions = activeSetupActions,
                                        wallet = wallet,
                                        onConnect = { viewModel.connect(this@MainActivity) },
                                        onSignIn = { viewModel.signIn(this@MainActivity) },
                                        onDisconnect = { viewModel.disconnect() },
                                        onSearch = { input ->
                                            if (BuildConfig.HAS_SCANNER) openSheet(searchQuery(input), SheetRequest.SOURCE_SEARCH)
                                            else startActivity(SheetActivity.textIntent(this@MainActivity, input, SheetRequest.SOURCE_SEARCH))
                                        },
                                        onOpenSandbox = { tab = Tab.Sandbox },
                                        modifier = modifier,
                                    )
                                    Tab.Spotted -> SpottedScreen(
                                        onOpen = { entry ->
                                            openSheet(
                                                entry.mint,
                                                if (entry.isSandbox) SheetRequest.SOURCE_SANDBOX_HISTORY else SheetRequest.SOURCE_SPOTTED,
                                                hud = !BuildConfig.HAS_SCANNER,
                                            )
                                        },
                                        modifier = modifier,
                                        onOpenSandbox = { tab = Tab.Sandbox },
                                    )
                                    Tab.Sandbox -> SandboxScreen(
                                        onScout = { openSheet(it, SheetRequest.SOURCE_SANDBOX, hud = true) },
                                        onSample = { queries -> startActivity(SheetActivity.tokensIntent(this@MainActivity, queries, SheetRequest.SOURCE_SANDBOX)) },
                                        modifier = modifier,
                                    )
                                    Tab.Settings -> SettingsScreen(
                                        setup = setupState,
                                        actions = activeSetupActions,
                                        onOpenLab = if (BuildConfig.DEBUG) ::openLab else null,
                                        modifier = modifier,
                                        onClearSpotted = { app.scope.launch { app.spotted.clear() } },
                                        onCheckAlertsNow = { lifecycleScope.launch { PriceAlertJobService.checkAlerts(this@MainActivity) } },
                                    )
                                }
                            }
                        }
                    }
                }
                SeekerConnectDialogs(app.walletDialogs, darkTheme = true)
            }
        }
    }

    /** Grants can change in Android settings while Scouter is away: re-read them every time it is shown. */
    override fun onResume() {
        super.onResume()
        setup.refresh()
    }

    private val setupActions by lazy {
        SetupActions(
            onAllowOverlay = { BuildConfig.HAS_SCANNER && open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())) },
            onAllowNotifications = ::requestNotifications,
            onOpenAccessibility = { if (BuildConfig.HAS_SCANNER) open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) else false },
            onOpenAppInfo = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())) },
            onPillChange = setup::setPill,
            onScanChange = setup::setScanEnabled,
            onReadXPostsChange = setup::setReadXPosts,
            onDismiss = setup::dismissOnboarding,
        )
    }

    private fun requestNotifications() {
        val needsRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsRequest) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings()
    }

    private fun openNotificationSettings() {
        open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    private fun open(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        LabLog.error("Open ${intent.action}", e)
        false
    }

    /** Search and Spotted open the trade sheet directly; the Sandbox opens the HUD, like the pill. */
    private fun openSheet(query: String, source: String, hud: Boolean = false) {
        startActivity(SheetActivity.intent(this, query, source, hud = hud))
    }

    // The Lab lives in the debug source set only, so it is referenced by name.
    private fun openLab() {
        startActivity(Intent().setClassName(this, LAB_ACTIVITY))
    }

    private companion object {
        const val LAB_ACTIVITY = "trade.scouter.app.lab.LabActivity"
    }
}

/** The tab chrome: obsidian backdrop and the glass tab bar. Debug fixtures reuse it for screenshots. */
@Composable
internal fun ScouterFrame(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    tabState: SaveableStateHolder = rememberSaveableStateHolder(),
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = Modifier.obsidianBackdrop(),
        containerColor = ComposeColor.Transparent,
        bottomBar = {
            GlassNavBar(
                items = Tab.entries.map { NavItem(it.label, it.glyph) },
                selected = selected.ordinal,
                onSelect = { onSelect(Tab.entries[it]) },
            )
        },
    ) { innerPadding ->
        tabState.SaveableStateProvider(selected.name) {
            content(Modifier.padding(innerPadding))
        }
    }
}
