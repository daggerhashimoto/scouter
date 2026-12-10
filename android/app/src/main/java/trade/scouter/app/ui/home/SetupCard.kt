package trade.scouter.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.components.CheckGlyph
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassSwitch
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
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
    val onDismiss: () -> Unit = {},
)

/** Android blocks these grants for apps installed from a download until the user unlocks them in App info. */
const val RESTRICTED_HELP = "Says \"App was denied access\"? Open App info, tap ⋮ (top right), choose Allow restricted settings, then tap Allow again."

const val SCANNER_PRIVACY_NOTE = "Chat text is read on this phone only and never stored or uploaded. Text you type is never read."

/** Turning the pill on without the overlay grant takes the user to the grant instead of doing nothing. */
fun SetupActions.requestPill(state: SetupState, on: Boolean) {
    if (on && !state.grants.overlay) onAllowOverlay() else onPillChange(on)
}

private class StepSpec(val title: String, val body: String, val done: Boolean, val action: String, val onAction: () -> Unit)

/** Home checklist: each grant with its live status and the button that fixes it, then the pill itself. */
@Composable
fun SetupCard(state: SetupState, actions: SetupActions) {
    val steps = buildList {
        add(StepSpec("Display over other apps", "Lets the pill sit on the screen edge.", state.grants.overlay, "Allow", actions.onAllowOverlay))
        add(StepSpec("Notifications", "Shows when the pill is on, with a Stop button.", state.grants.notifications, "Allow", actions.onAllowNotifications))
        if (state.hasScanner) {
            add(StepSpec("Scan Telegram and X", SCANNER_PRIVACY_NOTE, state.grants.scanner, "Open settings", actions.onOpenAccessibility))
        }
        add(
            StepSpec(
                "Start the pill",
                if (state.grants.overlay) "Stays on until you stop it." else "Allow display over other apps first.",
                state.pillOn,
                "Start",
            ) { actions.requestPill(state, true) },
        )
    }
    val done = steps.count { it.done }
    GlassPanel(padding = PaddingValues(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Set up the pill", style = AppType.CardTitle, color = TextPrimary)
                Spacer(Modifier.height(3.dp))
                Text("$done of ${steps.size} done", style = HudType.Label, color = TextMuted)
            }
            QuietAction("Hide", actions.onDismiss, color = TextMuted)
        }
        Spacer(Modifier.height(12.dp))
        Progress(done, steps.size, Modifier.padding(end = 8.dp))
        Spacer(Modifier.height(10.dp))
        Text(
            if (state.hasScanner) {
                "Scouter spots tokens in Telegram and X. Or copy one and tap the pill."
            } else {
                "Copy a contract address or \$TICKER anywhere, then tap the pill to scout it."
            },
            Modifier.padding(end = 8.dp),
            style = AppType.Body,
            color = TextSecondary,
        )
        Spacer(Modifier.height(6.dp))
        steps.forEachIndexed { i, step ->
            if (i > 0) GlassDivider(Modifier.padding(start = 40.dp, end = 8.dp))
            Step(i + 1, step)
        }
        val needsRestricted = !state.grants.overlay || (state.hasScanner && !state.grants.scanner)
        if (needsRestricted) {
            Row(
                Modifier.padding(top = 8.dp, end = 8.dp).fillMaxWidth().glassInset().padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(RESTRICTED_HELP, Modifier.weight(1f), style = HudType.Label, color = TextMuted)
                SmallGlassButton("App info", actions.onOpenAppInfo)
            }
        }
    }
}

/** One segment per step: mint for done. */
@Composable
private fun Progress(done: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(if (i < done) Mint else Color.White.copy(alpha = 0.09f)),
            )
        }
    }
}

@Composable
private fun Step(number: Int, step: StepSpec) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics { contentDescription = if (step.done) "${step.title}: done" else step.title },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepMark(number, step.done)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(step.title, style = AppType.BodyStrong, color = if (step.done) TextSecondary else TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(step.body, style = HudType.Label, color = TextMuted)
        }
        Spacer(Modifier.width(10.dp))
        if (step.done) {
            Text("On", Modifier.padding(end = 12.dp), style = HudType.ValueStrong, color = Mint)
        } else {
            SmallGlassButton(step.action, step.onAction, Modifier.padding(end = 6.dp))
        }
    }
}

/** A numbered ring, or a mint check once the step is done. */
@Composable
private fun StepMark(number: Int, done: Boolean) {
    val shape = CircleShape
    Box(
        Modifier
            .size(26.dp)
            .clip(shape)
            .background(if (done) Mint.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, if (done) Mint.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (done) CheckGlyph(Mint, Modifier.size(12.dp)) else Text("$number", style = HudType.ValueStrong, color = TextSecondary)
    }
}

/** Title, muted body and a switch; used by Settings. */
@Composable
fun ToggleRow(title: String, body: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.CardTitle, color = TextPrimary)
            Spacer(Modifier.height(3.dp))
            Text(body, style = AppType.Body, color = TextMuted)
        }
        GlassSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Preview
@Composable
private fun SetupCardPreview() {
    ScouterTheme { SetupCard(SetupState(hasScanner = true, grants = Grants(overlay = true)), SetupActions()) }
}
