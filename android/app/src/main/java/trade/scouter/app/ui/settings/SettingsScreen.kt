package trade.scouter.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import trade.scouter.app.ui.components.ControlGlyph
import trade.scouter.app.ui.components.ControlIcon
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.GroupLabel
import trade.scouter.app.ui.components.KeyValueRow
import trade.scouter.app.ui.components.ScreenHeader
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.compactLayout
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
import trade.scouter.app.ui.theme.TextSecondary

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
        ScreenHeader("Settings", null)
        GlassPanel {
            ToggleRow(
                icon = ControlGlyph.Pill,
                title = "Floating pill",
                body = if (setup.grants.overlay) {
                    "Tap to check a token."
                } else {
                    "Display over other apps."
                },
                checked = setup.pillOn,
                enabled = setup.grants.overlay,
                onCheckedChange = actions.onPillChange,
            )
            if (!setup.grants.overlay) {
                Spacer(Modifier.height(14.dp))
                SmallGlassButton("Allow display over apps", actions.onAllowOverlay)
            }
        }

        if (setup.hasScanner) {
            Spacer(Modifier.height(14.dp))
            GlassPanel {
                ToggleRow(
                    icon = ControlGlyph.Scan,
                    title = "Token detection",
                    body = when {
                        !setup.grants.scanner -> "Turn on Scouter token scanner in Accessibility."
                        !setup.scanOn -> "Automatic detection is off."
                        !setup.pillOn -> "Detection starts when the pill is on."
                        else -> "Active in X and Telegram."
                    },
                    checked = setup.scanOn,
                    enabled = setup.grants.scanner,
                    onCheckedChange = actions.onScanChange,
                )
                GlassDivider(Modifier.padding(vertical = 14.dp))
                Text(SCANNER_PRIVACY_NOTE, style = AppType.Body, color = TextSecondary)
                if (!setup.grants.scanner) {
                    Spacer(Modifier.height(14.dp))
                    SmallGlassButton("Open Accessibility", actions.onOpenAccessibility)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassPanel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!compactLayout()) {
                    ControlIcon(ControlGlyph.Notification)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Notifications", style = AppType.CardTitle, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (setup.grants.notifications) "Stop the pill from the notification." else "Show a stop button while the pill is on.",
                        style = AppType.Body,
                        color = TextMuted,
                    )
                }
                SmallGlassButton(if (setup.grants.notifications) "Manage" else "Allow", actions.onAllowNotifications)
            }
        }
        Spacer(Modifier.height(24.dp))
        GroupLabel("About Scouter")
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
                "Scouter uses CoinGecko and Jupiter data to flag risks. These checks can’t guarantee a token is safe.",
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
