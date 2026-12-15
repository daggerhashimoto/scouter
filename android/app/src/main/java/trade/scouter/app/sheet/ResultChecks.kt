package trade.scouter.app.sheet

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import trade.scouter.app.alerts.LocalWatches
import trade.scouter.app.data.Verdict
import trade.scouter.app.ui.components.DisclosureGlyph
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.glassInset
import trade.scouter.app.ui.components.shortAddress
import trade.scouter.app.ui.theme.*

/** Keep the exact mint one tap away, including when an issuer uses a familiar ticker. */
@Composable
internal fun ResultMint(intel: IntelState) {
    val mint = intel.hud?.mint ?: return
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var open by rememberSaveable(mint) { mutableStateOf(false) }
    var copied by remember(mint) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(2_000); copied = false } }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clickable(role = Role.Button, onClickLabel = if (open) "Hide full mint" else "Show full mint") { open = !open }
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (open) "Hide full mint" else "Mint ${mint.shortAddress()}", style = HudType.ValueStrong, color = TextPrimary)
            Spacer(Modifier.width(7.dp))
            DisclosureGlyph(TextSecondary, open, Modifier.size(10.dp, 7.dp))
        }
        QuietAction(if (copied) "Copied" else "Copy mint", {
            context.getSystemService(ClipboardManager::class.java)?.let {
                it.setPrimaryClip(ClipData.newPlainText("Solana mint", mint))
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                copied = true
            }
        }, color = IrisMint, modifier = Modifier.heightIn(min = 48.dp))
    }
    if (open) SelectionContainer { Text(mint, Modifier.padding(bottom = 10.dp), style = Mono, color = TextPrimary) }
    intel.resolve?.takeIf {
        !intel.isCopycat && !intel.verificationFailed && !it.partial && it.clonesFiltered > 0 &&
            it.query.kind == "ticker" && it.best?.mint == mint
    }?.let {
        val n = it.clonesFiltered
        Text(if (n == 1) "1 possible copycat filtered" else "$n possible copycats filtered",
            Modifier.padding(bottom = 10.dp), style = HudType.Label, color = TextSecondary)
    }
}

@Composable
internal fun ResultChecks(intel: IntelState, practice: Boolean) {
    val hud = intel.hud ?: return
    val controls = LocalWatches.current
    var open by rememberSaveable(hud.mint) { mutableStateOf(false) }
    val price = intel.priceUsd?.takeIf { it.isFinite() && it > 0 }
    Spacer(Modifier.height(10.dp))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically) {
        QuietAction(if (open) "Hide checks" else "See checks", { open = !open }, Modifier.heightIn(min = 48.dp), color = TextPrimary) {
            DisclosureGlyph(TextSecondary, open, Modifier.size(10.dp, 7.dp))
        }
        if (!practice && controls != null && (price != null || controls.saved(hud.mint) != null)) {
            QuietAction(controls.label(hud.mint), {
                controls.open(hud.mint, displaySymbol(hud.symbol ?: intel.selected?.symbol), price)
            }, Modifier.heightIn(min = 48.dp), color = IrisMint)
        }
    }
    if (open) {
        val candidate = intel.selected?.takeIf { it.mint == hud.mint }
        val unavailable = intel.verificationFailed || intel.resolve?.partial == true
        val identity = when {
            intel.isCopycat -> "Possible copycat"
            hud.isCanonical || candidate?.isCanonical == true -> "Scouter reference mint"
            unavailable -> "Identity check incomplete"
            hud.isVerified == true || candidate?.isVerified == true -> "Verified by Jupiter"
            else -> "Unverified mint"
        }
        Column(Modifier.fillMaxWidth().glassInset().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Mint identity", style = HudType.Label, color = TextSecondary)
            Text(identity, style = HudType.ValueStrong, color = if (intel.isCopycat) Amber else TextPrimary)
            if (unavailable) Text("Jupiter unavailable", style = HudType.Body, color = Amber)
            Text("A mint match doesn’t guarantee a safe trade.", style = HudType.Body, color = TextSecondary)
            GlassDivider(Modifier.padding(vertical = 4.dp))
            Text("Market and mint risk", style = HudType.Label, color = TextSecondary)
            val check = hud.scouterCheck
            val missing = buildList {
                if (hud.stale) add("live market data")
                if (hud.poolUnavailable || hud.topPool == null) add("pool data")
                if (hud.priceUsd == null) add("price")
                if (hud.mintAuthority == null) add("mint authority")
                if (hud.freezeAuthority == null) add("freeze authority")
                if (hud.holders?.top10Pct == null) add("holder concentration")
            }
            val verdict = when (check?.verdict) {
                Verdict.DANGER -> "Danger"
                Verdict.CAUTION -> "Caution"
                Verdict.SAFE -> if (missing.isEmpty()) "No flags in these checks" else "Checks incomplete"
                null -> "Risk check unavailable"
            }
            Text(verdict, style = HudType.ValueStrong, color = when {
                check?.verdict == Verdict.DANGER -> Coral
                check?.verdict == Verdict.CAUTION || missing.isNotEmpty() || check == null -> Amber
                else -> TextPrimary
            })
            check?.reasons?.forEach { Text(it, style = HudType.Body, color = TextPrimary) }
            if (missing.isNotEmpty()) Text("Missing " + missing.joinToString() + ".", style = HudType.Body, color = TextSecondary)
            Text("Scouter checks CoinGecko, Jupiter and Solana mint data.", style = HudType.Caption, color = TextSecondary)
        }
    }
    Spacer(Modifier.height(10.dp))
}
