package trade.scouter.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import trade.scouter.app.scout.rememberScreenshotPicker
import trade.scouter.app.ui.theme.VioletText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import trade.scouter.app.WalletUiState
import trade.scouter.app.scout.ScoutIcon
import trade.scouter.app.scout.ScoutTool
import trade.scouter.app.scout.Viewfinder
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.ScouterLogo
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.horizon
import trade.scouter.app.ui.components.obsidianBackdrop
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Coral
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

/** Same host as Full Scanner. Standard is ready immediately, with no permission or wallet steps. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun SetupWalkthroughScreen(
    setup: SetupState,
    actions: SetupActions,
    wallet: WalletUiState,
    onConnectWallet: () -> Unit,
    onClose: () -> Unit,
    onFinishToSandbox: () -> Unit,
    initialStep: WalkthroughStep = WalkthroughStep.WELCOME,
    readLiveGrants: () -> Grants = { setup.grants },
) {
    BackHandler(onBack = onClose)
    val pick = rememberScreenshotPicker(onClose)
    GlassScreen(Modifier.obsidianBackdrop().safeDrawingPadding()) {
        Column(Modifier.fillMaxWidth().horizon(home = true)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScouterLogo(Modifier.height(32.dp))
                Spacer(Modifier.weight(1f))
                SmallGlassButton("Skip", onClose)
            }
            Spacer(Modifier.height(30.dp))
            Text("Spot a ticker.", style = AppType.ScreenTitle, color = TextPrimary)
            Text("Check the mint.", style = AppType.ScreenTitle, color = IrisMint)
            Spacer(Modifier.height(22.dp))
            Text("Two tokens can use the same symbol. Compare the addresses before you swap.",
                style = AppType.Lede, color = TextSecondary)
            Spacer(Modifier.height(22.dp))
            SampleChart(onFinishToSandbox)
        }
        Spacer(Modifier.height(8.dp))
        Text("Simulation · no funds move", style = HudType.Label, color = VioletText)
        Spacer(Modifier.height(26.dp))
        PrimaryCta("Choose my screenshot", pick, accent = IrisMint)
        Spacer(Modifier.height(12.dp))
        Text("Your image stays on this phone. You choose which matches to look up.",
            style = AppType.Body, color = TextSecondary)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoutIcon(ScoutTool.Select)
            Spacer(Modifier.width(14.dp))
            Text("You can also select text in another app or check a copied ticker from Home.",
                style = AppType.Body, color = TextSecondary)
        }
    }
}

/** A framed, illustrative cashtag. The chart has no prices or market-data claims. */
@Composable
private fun SampleChart(start: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = start)
            .background(Brush.horizontalGradient(listOf(IrisMint.copy(0.11f), IrisMint.copy(0.025f)))),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = size.width / 30f
            repeat(31) {
                drawLine(IrisMint.copy(0.055f), Offset(it * step, 0f), Offset(it * step, size.height))
            }
            val closes = listOf(64, 58, 61, 49, 38, 46, 43, 57, 51, 36, 31, 38, 28, 19, 27, 23)
            closes.zipWithNext().forEachIndexed { i, (a, b) ->
                val x = size.width - (15.5f - i) * step
                val from = Offset(x, a * size.height / 88f)
                val to = Offset(x, b * size.height / 88f)
                val tint = if (b < a) IrisMint else Coral
                val wick = Offset(0f, (5 + i % 5) * size.height / 88f)
                val top = if (b < a) to else from
                val bottom = if (b < a) from else to
                drawLine(tint.copy(0.7f), top - wick, bottom + wick, 1.dp.toPx())
                drawLine(tint, from, to, step * 0.55f, StrokeCap.Butt)
            }
        }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 24.dp)) {
            Text("\$SKR", style = HudType.Price, color = IrisMint)
            Spacer(Modifier.height(10.dp))
            Text("Try a sample", style = AppType.BodyStrong, color = TextPrimary)
        }
        Viewfinder(Modifier.matchParentSize().padding(12.dp))
    }
}
