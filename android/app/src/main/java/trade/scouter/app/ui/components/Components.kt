package trade.scouter.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.theme.Hairline
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.TextMuted

val CardShape = RoundedCornerShape(16.dp)

/** Surface card with the hairline border used across the app. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

/** Scrollable tab body with a title. */
@Composable
fun ScreenColumn(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        content()
    }
}

/** Small uppercase label above a card or group. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = TextMuted)
}

/** Required on every surface that shows CoinGecko market data. */
@Composable
fun CoinGeckoAttribution(modifier: Modifier = Modifier, suffix: String? = null) {
    Text(
        if (suffix == null) "Data by CoinGecko API" else "Data by CoinGecko API · $suffix",
        modifier,
        style = HudType.Caption,
        color = TextMuted,
    )
}

/** `Ho5v…bjfU` style shortening for addresses. */
fun String.shortAddress(): String = if (length <= 10) this else "${take(4)}…${takeLast(4)}"
