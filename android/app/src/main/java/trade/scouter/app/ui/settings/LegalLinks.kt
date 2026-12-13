package trade.scouter.app.ui.settings

import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import trade.scouter.app.R
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.obsidianBackdrop
import trade.scouter.app.ui.components.webLink
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

private enum class Document(val title: String, @RawRes val resource: Int, val url: String) {
    Privacy("Privacy policy", R.raw.privacy, "https://scouter.trade/privacy/"),
    Terms("Terms of use", R.raw.terms, "https://scouter.trade/terms/"),
}

@Composable
internal fun LegalLinks(modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableStateOf<Document?>(null) }
    FlowRow(modifier, horizontalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
        Document.entries.forEach { document ->
            QuietAction(document.name, { selected = document }, Modifier.heightIn(min = 48.dp), color = TextSecondary)
        }
        Text(
            buildAnnotatedString { webLink("Support", "https://scouter.trade/support/") },
            Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
            style = HudType.Value,
            color = TextSecondary,
        )
    }
    selected?.let { document -> DocumentReader(document, onClose = { selected = null }) }
}

/** Bundled website fragments. Render each block as native text, including inline emphasis and HTTPS links. */
@Composable
private fun DocumentReader(document: Document, onClose: () -> Unit) {
    val resources = LocalResources.current
    val blocks = remember(document, resources) {
        resources.openRawResource(document.resource).bufferedReader().useLines { lines ->
            lines.map(String::trim).filter(String::isNotEmpty).toList()
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().obsidianBackdrop().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(document.title, Modifier.weight(1f).semantics { heading() }, style = HudType.Title, color = TextPrimary)
                QuietAction("Done", onClose, Modifier.heightIn(min = 48.dp), color = IrisMint)
            }
            GlassDivider()
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    buildAnnotatedString { webLink("View on scouter.trade", document.url) },
                    style = HudType.Value, color = IrisMint,
                )
                blocks.forEach { block ->
                    when {
                        block.startsWith("<time ") -> Text(
                            block.substringAfter('>').removeSuffix("</time>"), style = HudType.Label, color = TextMuted,
                        )
                        block.startsWith("<h2>") -> Text(
                            block.removeSurrounding("<h2>", "</h2>"),
                            Modifier.padding(top = 10.dp).semantics { heading() },
                            style = AppType.CardTitle, color = TextPrimary,
                        )
                        else -> Text(
                            remember(block) {
                                AnnotatedString.fromHtml(
                                    block.removeSurrounding("<p>", "</p>"),
                                    TextLinkStyles(SpanStyle(color = IrisMint, textDecoration = TextDecoration.Underline)),
                                )
                            },
                            style = AppType.Lede, color = TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
