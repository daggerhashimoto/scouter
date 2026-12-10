package trade.scouter.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import trade.scouter.app.WalletUiState
import trade.scouter.app.ui.components.GlassCard
import trade.scouter.app.ui.components.ScreenColumn
import trade.scouter.app.ui.components.SectionLabel
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.Mono
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted

@Composable
fun HomeScreen(
    setup: SetupState,
    setupActions: SetupActions,
    wallet: WalletUiState,
    onConnect: () -> Unit,
    onSignIn: () -> Unit,
    onDisconnect: () -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenColumn("Scouter", modifier) {
        if (setup.showOnboarding) SetupCard(setup, setupActions)
        WalletCard(wallet, onConnect, onSignIn, onDisconnect)
        SearchCard(onSearch)
    }
}

@Composable
fun WalletCard(
    state: WalletUiState,
    onConnect: () -> Unit,
    onSignIn: () -> Unit,
    onDisconnect: () -> Unit,
) {
    GlassCard {
        SectionLabel("Wallet")
        if (state.address == null) {
            Text(
                "Connect your Seeker wallet to sign in and swap.",
                modifier = Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
            )
            SeekerConnectButton(onClick = onConnect, enabled = !state.isLoading)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(state.address.shortAddress(), style = Mono.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize))
                Text(
                    if (state.signedIn) "Signed in" else "Connected",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.signedIn) Mint else TextMuted,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!state.signedIn) {
                    Button(onClick = onSignIn, enabled = !state.isLoading) { Text("Sign in with Solana") }
                }
                OutlinedButton(onClick = onDisconnect, enabled = !state.isLoading) { Text("Disconnect") }
            }
        }
        state.message?.let {
            Text(it, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
    }
}

@Composable
private fun SearchCard(onSearch: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val submit = { if (input.isNotBlank()) onSearch(input.trim()) }
    GlassCard {
        SectionLabel("Scout a token")
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            placeholder = { Text("\$TICKER or mint address") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
        )
        Button(onClick = submit, enabled = input.isNotBlank(), modifier = Modifier.padding(top = 12.dp)) {
            Text("Scout")
        }
    }
}

@Preview
@Composable
private fun HomeDisconnectedPreview() {
    ScouterTheme { HomeScreen(SetupState(hasScanner = false), SetupActions(), WalletUiState(), {}, {}, {}, {}) }
}

@Preview
@Composable
private fun HomeConnectedPreview() {
    ScouterTheme {
        HomeScreen(
            SetupState(hasScanner = false, onboardingDismissed = true),
            SetupActions(),
            WalletUiState(address = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"),
            {}, {}, {}, {},
        )
    }
}
