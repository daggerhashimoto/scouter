package trade.scouter.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.BuildConfig
import trade.scouter.app.ui.components.ChevronGlyph
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.GroupLabel
import trade.scouter.app.ui.components.KeyValueRow
import trade.scouter.app.ui.components.ScreenHeader
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.home.Grants
import trade.scouter.app.ui.home.SCANNER_PRIVACY_NOTE
import trade.scouter.app.ui.home.SetupActions
import trade.scouter.app.ui.home.SetupState
import trade.scouter.app.ui.home.ToggleRow
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextFaint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary

/**
 * Switches show what is actually running: a missing Android grant turns the switch off and
 * offers the link that fixes it. [onOpenLab] is null in release builds, which hides the Lab entry.
 */
@Composable
fun SettingsScreen(
    setup: SetupState,
    actions: SetupActions,
    onOpenLab: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    GlassScreen(modifier) {
        ScreenHeader("Settings", "Manage the pill and token detection.")

        GroupLabel("Pill")
        GlassPanel {
            ToggleRow(
                title = "Pill",
                body = if (setup.grants.overlay) {
                    "An edge tab over other apps. Tap it to scout a token."
                } else {
                    "Needs permission to display over other apps."
                },
                checked = setup.pillOn,
                enabled = setup.grants.overlay,
                onCheckedChange = actions.onPillChange,
            )
            if (!setup.grants.overlay) {
                Spacer(Modifier.height(14.dp))
                SmallGlassButton("Allow", actions.onAllowOverlay)
            }
        }

        if (setup.hasScanner) {
            Spacer(Modifier.height(24.dp))
            GroupLabel("Scanner")
            GlassPanel {
                ToggleRow(
                    title = "Scan Telegram and X",
                    body = if (setup.grants.scanner) SCANNER_PRIVACY_NOTE else "Off in Android settings. Turn on Scouter token scanner.",
                    checked = setup.scanOn,
                    enabled = setup.grants.scanner,
                    onCheckedChange = actions.onScanChange,
                )
                if (!setup.grants.scanner) {
                    Spacer(Modifier.height(14.dp))
                    SmallGlassButton("Open settings", actions.onOpenAccessibility)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        GroupLabel("About")
        GlassPanel(padding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
            KeyValueRow("Version", BuildConfig.VERSION_NAME.removeSuffix("-scanner"))
            GlassDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("API", Modifier.padding(end = 16.dp), style = AppType.Body, color = TextMuted)
                Spacer(Modifier.weight(1f))
                Text(
                    BuildConfig.SCOUTER_API_BASE_URL.removePrefix("https://"),
                    style = HudType.Value,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
            GlassDivider()
            KeyValueRow("Market data", "CoinGecko API")
            GlassDivider()
            KeyValueRow("Swaps", "Jupiter")
            GlassDivider()
            Text(
                "Scouter checks are Scouter's own read of CoinGecko and Jupiter data, not advice.",
                Modifier.padding(vertical = 12.dp),
                style = HudType.Label,
                color = TextMuted,
            )
        }
        Spacer(Modifier.height(14.dp))
        CoinGeckoAttribution(Modifier.align(Alignment.CenterHorizontally))

        onOpenLab?.let { openLab ->
            Spacer(Modifier.height(24.dp))
            GroupLabel("Developer")
            GlassPanel(padding = PaddingValues(0.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = openLab)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Open Lab (debug)", Modifier.weight(1f), style = AppType.BodyStrong, color = TextPrimary)
                    ChevronGlyph(TextFaint, Modifier.size(width = 6.dp, height = 11.dp), stroke = 1.6.dp)
                }
            }
        }
    }
}

@Preview
@Composable
private fun SettingsPreview() {
    ScouterTheme { SettingsScreen(SetupState(hasScanner = true, grants = Grants(overlay = true)), SetupActions(), onOpenLab = {}) }
}
