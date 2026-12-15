package trade.scouter.app.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun EditionHome(setup: SetupState, actions: SetupActions, wallet: @Composable () -> Unit) {
    wallet()
    Spacer(Modifier.height(16.dp))
    if (setup.showOnboarding) SetupCard(setup, actions) else PillCard(setup, actions)
}
