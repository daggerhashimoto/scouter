package trade.scouter.app.ui.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.BuildConfig
import trade.scouter.app.alerts.LocalWatches
import trade.scouter.app.alerts.WatchSettings
import trade.scouter.app.ui.components.ChevronGlyph
import trade.scouter.app.ui.components.CoinGeckoAttribution
import trade.scouter.app.ui.components.ControlGlyph
import trade.scouter.app.ui.components.ControlIcon
import trade.scouter.app.ui.components.DisclosureGlyph
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.GlassSwitch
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
import trade.scouter.app.ui.theme.IrisMint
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
    onClearSpotted: (() -> Unit)? = null,
    onCheckAlertsNow: (() -> Unit)? = null,
) {
    GlassScreen(modifier) {
        ScreenHeader("Settings", null)
        if (!BuildConfig.HAS_SCANNER) {
            GlassPanel {
                Text("How to scout", style = AppType.CardTitle, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Share a screenshot, select text or tap Quick Scout. Scouter only checks what you ask it to.",
                    style = AppType.Body, color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                SmallGlassButton("Show guide", actions.onOpenWalkthrough)
            }
        } else {
            WalkthroughBanner(setup, actions.onOpenWalkthrough)
            Spacer(Modifier.height(14.dp))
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
                    SmallGlassButton("Allow display over apps", { actions.onAllowOverlay() })
                }
            }
            Spacer(Modifier.height(14.dp))
            GlassPanel(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
                ToggleRow(
                    icon = ControlGlyph.Scan,
                    title = "Token detection",
                    body = when {
                        !setup.grants.scanner -> "Enable in Accessibility."
                        setup.scanOn && !setup.pillOn -> "Turn on the pill to scan."
                        else -> "X and Telegram"
                    },
                    checked = setup.scanOn,
                    enabled = setup.grants.scanner,
                    onCheckedChange = actions.onScanChange,
                )
                if (Build.VERSION.SDK_INT >= 34) {
                    XPostToggle(setup, actions.onReadXPostsChange)
                }
                if (!setup.grants.scanner) {
                    Spacer(Modifier.height(10.dp))
                    SmallGlassButton("Open Accessibility", { actions.onOpenAccessibility() })
                }
                ScannerPrivacy()
            }
        }

        Spacer(Modifier.height(14.dp))
        val watches = LocalWatches.current
        if (watches != null) WatchSettings(watches) else GlassPanel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!compactLayout()) {
                    ControlIcon(ControlGlyph.Notification)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Notifications", style = AppType.CardTitle, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            !BuildConfig.HAS_SCANNER -> "Get price alerts for tokens you watch."
                            setup.grants.notifications -> "Stop the pill from the notification."
                            else -> "Show a stop button while the pill is on."
                        },
                        style = AppType.Body,
                        color = TextMuted,
                    )
                }
                val action = if (setup.grants.notifications) "Manage" else "Allow"
                SmallGlassButton(action, actions.onAllowNotifications, spokenLabel = "$action notifications")
            }
        }
        Spacer(Modifier.height(24.dp))
        GroupLabel("About Scouter")
        GlassPanel(padding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
            val edition = if (BuildConfig.HAS_SCANNER) "Full scanner" else "Standard"
            KeyValueRow("Version", "${BuildConfig.VERSION_NAME.removeSuffix("-scanner")} · $edition")
            GlassDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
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
            if (watches == null && (onClearSpotted != null || onCheckAlertsNow != null)) {
                GlassDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onCheckAlertsNow != null) {
                        SmallGlassButton("Check alerts", onCheckAlertsNow)
                        Spacer(Modifier.width(10.dp))
                    }
                    if (onClearSpotted != null) {
                        var cleared by rememberSaveable { mutableStateOf(false) }
                        SmallGlassButton(if (cleared) "Spotted cleared" else "Clear Spotted", {
                            onClearSpotted()
                            cleared = true
                        })
                    }
                }
            }
        }
        LegalLinks(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp))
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

@Composable
private fun WalkthroughBanner(setup: SetupState, onOpen: () -> Unit) {
    val remaining = setup.missingPermissionCount
    GlassPanel(padding = PaddingValues(0.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!compactLayout()) {
                ControlIcon(if (setup.hasScanner) ControlGlyph.Scan else ControlGlyph.Pill)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Setup walkthrough", style = AppType.CardTitle, color = if (remaining > 0) IrisMint else TextPrimary)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (remaining == 0) {
                        "All permissions enabled · Replay visual guide"
                    } else {
                        val noun = if (remaining == 1) "permission" else "permissions"
                        "$remaining $noun remaining · Step-by-step guide"
                    },
                    style = AppType.Body,
                    color = TextSecondary,
                )
            }
            ChevronGlyph(if (remaining > 0) IrisMint else TextFaint, Modifier.size(width = 6.dp, height = 11.dp), stroke = 1.6.dp)
        }
    }
}

@Composable
private fun XPostToggle(setup: SetupState, onChange: (Boolean) -> Unit) {
    // Match the parent label's leading edge when the 44 dp scan icon is visible.
    val inset = if (compactLayout()) 12.dp else 56.dp
    GlassDivider(Modifier.padding(start = inset, top = 12.dp, bottom = 8.dp))
    Row(
        Modifier.fillMaxWidth().padding(start = inset).heightIn(min = 48.dp)
            .toggleable(setup.xPostsOn, enabled = setup.scanOn, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                "Read open X posts",
                style = AppType.BodyStrong,
                color = if (setup.scanOn) TextSecondary else TextMuted,
            )
            Spacer(Modifier.height(2.dp))
            Text("Screen captures stay on this phone.", style = HudType.Label, color = TextMuted)
        }
        GlassSwitch(
            checked = setup.xPostsOn,
            enabled = setup.scanOn,
            onCheckedChange = null,
            modifier = Modifier.scale(0.78f),
        )
    }
}

@Composable
private fun ScannerPrivacy() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button) { expanded = !expanded },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (expanded) "Hide privacy details" else "Scanner privacy", style = HudType.Value, color = TextSecondary)
        Spacer(Modifier.width(6.dp))
        DisclosureGlyph(TextMuted, expanded, Modifier.size(12.dp))
    }
    if (expanded) {
        val metrics = if (Build.VERSION.SDK_INT >= 34) " Google ML Kit sends usage and performance metrics." else ""
        Text(SCANNER_PRIVACY_NOTE + metrics, Modifier.padding(bottom = 12.dp), style = HudType.Body, color = TextSecondary)
    }
}

@Preview
@Composable
private fun SettingsPreview() {
    ScouterTheme { SettingsScreen(SetupState(hasScanner = true, grants = Grants(overlay = true)), SetupActions(), onOpenLab = {}) }
}
