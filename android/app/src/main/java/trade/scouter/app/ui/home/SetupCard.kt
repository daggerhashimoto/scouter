package trade.scouter.app.ui.home

import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.R
import trade.scouter.app.ui.components.ControlGlyph
import trade.scouter.app.ui.components.ControlIcon
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassSwitch
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.compactLayout
import trade.scouter.app.ui.components.rememberReducedMotion
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

/** Grant and toggle callbacks shared by the Home setup card and Settings. */
class SetupActions(
    val onAllowOverlay: () -> Unit = {},
    val onAllowNotifications: () -> Unit = {},
    val onOpenAccessibility: () -> Unit = {},
    val onOpenAppInfo: () -> Unit = {},
    val onPillChange: (Boolean) -> Unit = {},
    val onScanChange: (Boolean) -> Unit = {},
    val onReadXPostsChange: (Boolean) -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** Android blocks these grants for apps installed from a download until the user unlocks them in App info. */
const val RESTRICTED_HELP = "Says \"App was denied access\"? Open App info, tap ⋮ (top right), choose Allow restricted settings, then tap Allow again."

val SCANNER_PRIVACY_NOTE = buildString {
    append("Scouter sends matched tickers and Solana addresses from X and Telegram to its server. It skips text fields.")
    if (Build.VERSION.SDK_INT >= 34) {
        append(" By default, it reads open X posts using temporary screenshots on this phone. You can turn this off in Settings.")
    }
}

/** Turning the pill on without the overlay grant takes the user to the grant instead of doing nothing. */
fun SetupActions.requestPill(state: SetupState, on: Boolean) {
    if (on && !state.grants.overlay) onAllowOverlay() else onPillChange(on)
}

/** Show the next missing grant. Clipboard use and notifications are independent of scanning. */
@Composable
fun SetupCard(state: SetupState, actions: SetupActions) {
    val compact = compactLayout()
    val needsOverlay = !state.grants.overlay
    val needsScanner = state.hasScanner && !state.grants.scanner
    val steps = if (state.hasScanner) 3 else 2
    val current = when {
        needsOverlay -> 1
        needsScanner -> 2
        else -> steps
    }
    var help by rememberSaveable(current) { mutableStateOf(false) }
    GlassPanel(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        needsOverlay -> "Set up the pill"
                        needsScanner -> "Detect tokens"
                        else -> "Start the pill"
                    },
                    style = AppType.CardTitle,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    when {
                        needsOverlay -> "Tap the pill to check tokens in your X feed or Telegram chats."
                        needsScanner -> "Enable Scouter token scanner in Accessibility."
                        state.scanOn -> "Tap the pill when it lights up beside a token in X or Telegram."
                        else -> "Copy a ticker or address, then tap the pill to check it."
                    },
                    style = AppType.Body, color = TextSecondary,
                )
            }
            if (!compact && (!needsScanner || needsOverlay)) {
                Image(
                    painterResource(R.drawable.pill_detail),
                    contentDescription = null,
                    modifier = Modifier.size(width = 106.dp, height = 111.dp),
                )
            }
        }
        if (needsScanner && !needsOverlay) {
            Spacer(Modifier.height(10.dp))
            Text(SCANNER_PRIVACY_NOTE, style = HudType.Value, color = TextSecondary)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Step $current of $steps", Modifier.padding(end = 6.dp), style = HudType.Label, color = TextSecondary)
            repeat(steps) { step ->
                Box(
                    Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (step < current) IrisMint else TextMuted.copy(alpha = 0.24f)),
                )
            }
        }
        val (button, onClick) = when {
            needsOverlay -> (if (compact) "Allow overlay" else "Allow display over apps") to actions.onAllowOverlay
            needsScanner -> "Open Accessibility" to actions.onOpenAccessibility
            else -> "Turn on the pill" to { actions.requestPill(state, true) }
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp))
                .background(IrisMint)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(button, style = AppType.CardTitle, color = OnMint, textAlign = TextAlign.Center)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (needsOverlay || needsScanner) Arrangement.SpaceBetween else Arrangement.Center,
        ) {
            if (needsOverlay || needsScanner) {
                QuietAction(if (help) "Hide help" else "Need help?", { help = !help }, color = TextMuted)
            }
            if (!needsOverlay && needsScanner) {
                QuietAction("Use clipboard", { actions.requestPill(state, true) }, color = TextSecondary)
            } else {
                QuietAction("Set up later", actions.onDismiss, color = TextSecondary)
            }
        }
        Column(Modifier.fillMaxWidth().animateContentSize(tween(if (rememberReducedMotion()) 0 else 190))) {
            if (help) {
                Text(RESTRICTED_HELP, style = AppType.Body, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                SmallGlassButton("App info", actions.onOpenAppInfo)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** Title, muted body and a switch; used by Settings. */
@Composable
fun ToggleRow(
    icon: ControlGlyph,
    title: String,
    body: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!compactLayout()) ControlIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.CardTitle, color = TextPrimary)
            Spacer(Modifier.height(3.dp))
            Text(body, style = AppType.Body, color = TextMuted)
        }
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

@Preview
@Composable
private fun SetupCardPreview() {
    ScouterTheme { SetupCard(SetupState(hasScanner = true, grants = Grants(overlay = true)), SetupActions()) }
}
