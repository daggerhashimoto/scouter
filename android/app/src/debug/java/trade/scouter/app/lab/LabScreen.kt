package trade.scouter.app.lab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import trade.scouter.app.BuildConfig
import trade.scouter.app.sheet.ReceiptImage
import trade.scouter.app.sheet.ReceiptStyle
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.Hairline
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.Mono
import trade.scouter.app.ui.theme.Obsidian
import trade.scouter.app.ui.theme.TextMuted

/** Activity-bound callbacks: wallet calls need the Activity as host, deep links need it to start. */
class LabActions(
    val connect: () -> Unit,
    val signIn: () -> Unit,
    val signMessage: () -> Unit,
    val swap: (execute: Boolean) -> Unit,
    val openOverlaySettings: () -> Unit,
    val openAccessibilitySettings: () -> Unit,
    val openAppInfo: () -> Unit,
    /** Opens the design backdrop: light variant, fake screen set (`jup`, `set`, `copycat`, `clear`), queries to open as a HUD. */
    val backdrop: (light: Boolean, screen: String?, hud: String?) -> Unit = { _, _, _ -> },
    val copy: (String) -> Unit = {},
)

@Composable
fun LabScreen(viewModel: LabViewModel, actions: LabActions) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val authorization by viewModel.authorization.collectAsStateWithLifecycle()
    val overlayRunning by viewModel.overlayRunning.collectAsStateWithLifecycle()
    val lines by LabLog.lines.collectAsStateWithLifecycle()
    val address = authorization?.accounts?.firstOrNull()?.address

    Surface(Modifier.fillMaxSize(), color = Obsidian) {
        LabBody(viewModel, actions, state, address, overlayRunning, lines)
    }
}

@Composable
private fun LabBody(
    viewModel: LabViewModel,
    actions: LabActions,
    state: LabUiState,
    address: String?,
    overlayRunning: Boolean,
    lines: List<String>,
) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Lab", style = MaterialTheme.typography.titleLarge)

            Section("1 · Device") {
                Text(state.facts.summary, style = MaterialTheme.typography.bodyMedium)
                if (BuildConfig.HAS_SCANNER) {
                    Flag("Overlay permission", state.facts.overlayGranted)
                    Flag("Accessibility enabled", state.facts.accessibilityEnabled)
                    Flag("Accessibility connected", state.facts.accessibilityConnected)
                }
                Buttons {
                    OutlinedButton(onClick = viewModel::refreshDeviceFacts) { Text("Refresh") }
                    OutlinedButton(onClick = viewModel::pingWorker) { Text("Ping Worker") }
                }
            }

            Section("2 · Wallet") {
                Text(address?.shortAddress() ?: "Not connected", style = Mono)
                Buttons {
                    OutlinedButton(onClick = actions.connect, enabled = !state.busy) { Text("Connect") }
                    OutlinedButton(onClick = actions.signIn, enabled = !state.busy) { Text("SIWS") }
                    OutlinedButton(onClick = actions.signMessage, enabled = !state.busy && address != null) { Text("Sign message") }
                    OutlinedButton(onClick = viewModel::checkIdentity, enabled = !state.busy && address != null) { Text("Check SGT/.skr") }
                    OutlinedButton(onClick = viewModel::disconnect, enabled = address != null) { Text("Disconnect") }
                }
            }

            Section("3 · Swap spike") {
                Field("Input mint", state.inputMint) { viewModel.updateSwap(inputMint = it) }
                Field("Output mint", state.outputMint) { viewModel.updateSwap(outputMint = it) }
                Field("Amount (base units)", state.amount) { viewModel.updateSwap(amount = it) }
                if (state.inputMint.trim() == LabViewModel.SOL_MINT) {
                    state.amount.trim().toBigIntegerOrNull()?.let {
                        Text("= ${it.toUiAmount(9).toPlainString()} SOL", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    }
                }
                Buttons {
                    OutlinedButton(onClick = { actions.swap(false) }, enabled = !state.busy && address != null) {
                        Text("Sign only (don't execute)")
                    }
                    OutlinedButton(onClick = { actions.swap(true) }, enabled = !state.busy && address != null) {
                        Text("Order → sign → execute", color = Amber)
                    }
                }
            }

            if (BuildConfig.HAS_SCANNER) {
                Section("4 · Overlay spike") {
                    Buttons { OutlinedButton(onClick = actions.openOverlaySettings) { Text("Overlay permission") } }
                    Toggle("Pill running", overlayRunning, viewModel::setOverlay)
                    Toggle("Pill opens default-affinity sheet", state.defaultAffinitySheet, viewModel::setDefaultAffinitySheet)
                }
            }

            Section("6 · Design harness") {
                Text(
                    if (BuildConfig.HAS_SCANNER) "Generic chat backdrops for judging the pill, HUD and sheet. Turn the pill on first to see it react."
                    else "Generic chat backdrops for judging the HUD and sheet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                )
                ReceiptStyleToggle()
                Buttons {
                    OutlinedButton(onClick = { actions.backdrop(false, null, null) }) { Text("Backdrop dark") }
                    OutlinedButton(onClick = { actions.backdrop(true, null, null) }) { Text("Backdrop light") }
                    if (BuildConfig.HAS_SCANNER) {
                        OutlinedButton(onClick = { actions.backdrop(false, "jup", null) }) { Text("Fake detection \$JUP") }
                        OutlinedButton(onClick = { actions.backdrop(false, "set", null) }) { Text("Fake on-screen set") }
                        OutlinedButton(onClick = { actions.backdrop(false, "copycat", null) }) { Text("Fake copycat set") }
                        OutlinedButton(onClick = { actions.backdrop(false, "clear", null) }) { Text("Clear on-screen set") }
                    }
                    OutlinedButton(onClick = { actions.copy(DesignBackdropActivity.TEST_CA) }) { Text("Copy test CA") }
                    OutlinedButton(onClick = { actions.copy(DesignBackdropActivity.TEST_MESSAGE) }) { Text("Copy test message") }
                }
                SectionLabel("Open HUD")
                Buttons {
                    OutlinedButton(onClick = { actions.backdrop(false, null, BONK) }) { Text("BONK") }
                    OutlinedButton(onClick = { actions.backdrop(false, null, DesignBackdropActivity.TEST_CA) }) { Text("Fake TSLAx") }
                    OutlinedButton(onClick = { actions.backdrop(false, null, COPYCAT_WIF) }) { Text("Copycat \$WIF") }
                    OutlinedButton(onClick = { actions.backdrop(false, null, DANGER_XV) }) { Text("Danger (no pool)") }
                    OutlinedButton(onClick = { actions.backdrop(false, null, MESSAGE_QUERIES) }) { Text("Test message") }
                }
            }

            // The store flavor declares no accessibility service, so there is nothing to test.
            if (BuildConfig.HAS_SCANNER) {
                Section("5 · Accessibility spike") {
                    Buttons {
                        OutlinedButton(onClick = actions.openAccessibilitySettings) { Text("Accessibility settings") }
                        OutlinedButton(onClick = actions.openAppInfo) { Text("App info") }
                        OutlinedButton(onClick = viewModel::dumpTrees) { Text("Dump trees") }
                    }
                }
            }
        }
        LogPanel(lines, Modifier.weight(0.8f))
    }
}

private const val BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"

/** A live \$WIF copycat (COPYCAT, and DANGER like every live copycat seen so far). */
private const val COPYCAT_WIF = "HSwBnbLRMeyxfYGwjwLegCYViHGjSDzkt3oZ4MhYpump"

/** "Tesla XV": DANGER without being a copycat (no pool, concentrated holders). */
private const val DANGER_XV = "2ocZgMY4MsdphQVKBegLAqXBtLvjTmMLbyaSifjtpump"

private const val MESSAGE_QUERIES = "\$JUP,\$WIF,\$TSLAx,${DesignBackdropActivity.TEST_CA}"

@Composable
private fun LogPanel(lines: List<String>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex) }
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(color = Hairline)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Log · ${lines.size}", Modifier.weight(1f).padding(start = 8.dp))
            TextButton(onClick = { clipboard.setText(AnnotatedString(lines.joinToString("\n"))) }) { Text("Copy") }
            TextButton(onClick = LabLog::clear) { Text("Clear") }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            items(lines) { Text(it, style = Mono, modifier = Modifier.padding(vertical = 2.dp)) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard {
        SectionLabel(title)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Flag(label: String, on: Boolean) {
    Text(
        "${if (on) "●" else "○"} $label",
        style = MaterialTheme.typography.bodyMedium,
        color = if (on) Mint else TextMuted,
    )
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        textStyle = Mono,
    )
}

/** Which share-image composition Share uses in this debug build: A (hero card, the default) or B (ticket). */
@Composable
private fun ReceiptStyleToggle() {
    val context = LocalContext.current
    var ticket by remember { mutableStateOf(ReceiptImage.style(context) == ReceiptStyle.TICKET) }
    Toggle("Share image: B (ticket) instead of A (hero card)", ticket) {
        ticket = it
        ReceiptImage.setDebugStyle(context, if (it) ReceiptStyle.TICKET else ReceiptStyle.HERO)
        LabLog.log("Share image style: ${if (it) "B (ticket)" else "A (hero card)"}")
    }
}
