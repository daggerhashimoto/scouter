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
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import trade.scouter.app.lab.LabLog
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.sheet.searchQuery
import trade.scouter.app.ui.home.HomeScreen
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupViewModel
import trade.scouter.app.ui.sandbox.SandboxScreen
import trade.scouter.app.ui.settings.SettingsScreen
import trade.scouter.app.ui.spotted.SpottedScreen
import trade.scouter.app.ui.theme.Hairline
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.Obsidian
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.Surface
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextMuted

private enum class Tab(val label: String, @param:DrawableRes val icon: Int) {
    Home("Home", R.drawable.ic_tab_home),
    Sandbox("Sandbox", R.drawable.ic_tab_sandbox),
    Spotted("Spotted", R.drawable.ic_tab_spotted),
    Settings("Settings", R.drawable.ic_tab_settings),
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
            ScouterTheme {
                val viewModel: MainViewModel = viewModel()
                val wallet by viewModel.uiState.collectAsStateWithLifecycle()
                val setupState by setup.state.collectAsStateWithLifecycle()
                var tab by rememberSaveable { mutableStateOf(Tab.Home) }

                Scaffold(
                    containerColor = Obsidian,
                    bottomBar = { BottomBar(tab, onSelect = { tab = it }) },
                ) { innerPadding ->
                    val modifier = Modifier.padding(innerPadding)
                    when (tab) {
                        Tab.Home -> HomeScreen(
                            setup = setupState,
                            setupActions = setupActions,
                            wallet = wallet,
                            onConnect = { viewModel.connect(this) },
                            onSignIn = { viewModel.signIn(this) },
                            onDisconnect = { viewModel.disconnect() },
                            onSearch = { openSheet(searchQuery(it), SheetRequest.SOURCE_SEARCH) },
                            modifier = modifier,
                        )
                        Tab.Sandbox -> SandboxScreen(
                            onScout = { openSheet(it, SheetRequest.SOURCE_SANDBOX, hud = true) },
                            modifier = modifier,
                        )
                        Tab.Spotted -> SpottedScreen(
                            onOpen = { openSheet(it, SheetRequest.SOURCE_SPOTTED) },
                            modifier = modifier,
                        )
                        Tab.Settings -> SettingsScreen(
                            setup = setupState,
                            actions = setupActions,
                            onOpenLab = if (BuildConfig.DEBUG) ::openLab else null,
                            modifier = modifier,
                        )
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
            onAllowOverlay = { open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())) },
            onAllowNotifications = ::requestNotifications,
            onOpenAccessibility = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            onOpenAppInfo = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())) },
            onPillChange = setup::setPill,
            onScanChange = setup::setScanEnabled,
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

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            LabLog.error("Open ${intent.action}", e)
        }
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

@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column {
        HorizontalDivider(color = Hairline)
        NavigationBar(containerColor = Surface) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { Text(tab.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Mint,
                        selectedTextColor = Mint,
                        indicatorColor = SurfaceRaised,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                    ),
                )
            }
        }
    }
}
