package trade.scouter.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import kotlinx.coroutines.launch
import trade.scouter.app.scanner.TokenExtractor
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.ui.home.HomeScreen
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
                val scanEnabled by app.settings.scanEnabled.collectAsStateWithLifecycle(initialValue = true)
                val scope = rememberCoroutineScope()
                var tab by rememberSaveable { mutableStateOf(Tab.Home) }

                Scaffold(
                    containerColor = Obsidian,
                    bottomBar = { BottomBar(tab, onSelect = { tab = it }) },
                ) { innerPadding ->
                    val modifier = Modifier.padding(innerPadding)
                    when (tab) {
                        Tab.Home -> HomeScreen(
                            wallet = wallet,
                            onConnect = { viewModel.connect(this) },
                            onSignIn = { viewModel.signIn(this) },
                            onDisconnect = { viewModel.disconnect() },
                            onSearch = { openSheet(searchQuery(it), SheetRequest.SOURCE_SEARCH) },
                            modifier = modifier,
                        )
                        Tab.Sandbox -> SandboxScreen(
                            onScout = { openSheet(it, SheetRequest.SOURCE_SANDBOX) },
                            modifier = modifier,
                        )
                        Tab.Spotted -> SpottedScreen(modifier)
                        Tab.Settings -> SettingsScreen(
                            scanEnabled = scanEnabled,
                            onScanEnabledChange = { scope.launch { app.settings.setScanEnabled(it) } },
                            onOpenLab = if (BuildConfig.DEBUG) ::openLab else null,
                            modifier = modifier,
                        )
                    }
                }
                SeekerConnectDialogs(app.walletDialogs, darkTheme = true)
            }
        }
    }

    private fun openSheet(query: String, source: String) {
        startActivity(SheetActivity.intent(this, query, source))
    }

    // The Lab lives in the debug source set only, so it is referenced by name.
    private fun openLab() {
        startActivity(Intent().setClassName(this, LAB_ACTIVITY))
    }

    private companion object {
        const val LAB_ACTIVITY = "trade.scouter.app.lab.LabActivity"
    }
}

/** A bare word typed in search is treated as a ticker. */
private fun searchQuery(input: String): String =
    if (input.startsWith("$") || TokenExtractor.isAddress(input)) input else "$$input"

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
