package trade.scouter.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import trade.scouter.app.R
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.TextMuted

val CardShape = RoundedCornerShape(18.dp)

@Composable
fun ScouterLogo(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.scouter_lockup), stringResource(R.string.app_name), modifier)
}

/** A neutral glass card (the Lab's sections); the tabs use [GlassPanel]. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(modifier, shape = CardShape, padding = PaddingValues(16.dp), content = content)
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

internal fun AnnotatedString.Builder.webLink(label: String, url: String) {
    val styles = TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.Underline))
    withLink(LinkAnnotation.Url(url, styles)) { append(label) }
}

/** Required on every surface that shows CoinGecko market data. */
@Composable
fun CoinGeckoAttribution(modifier: Modifier = Modifier, suffix: String? = null) {
    Text(
        buildAnnotatedString {
            webLink("Powered by CoinGecko API", "https://www.coingecko.com/en/api")
            if (suffix != null) append(" · $suffix")
        },
        modifier.padding(vertical = 6.dp),
        style = HudType.Caption,
        color = TextMuted,
    )
}

/** `Ho5v…bjfU` style shortening for addresses. */
fun String.shortAddress(): String = if (length <= 10) this else "${take(4)}…${takeLast(4)}"
