package trade.scouter.app.scout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.query
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.GlassScreen
import trade.scouter.app.ui.components.PrimaryCta
import trade.scouter.app.ui.components.QuietAction
import trade.scouter.app.ui.components.ScouterLogo
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.components.horizon
import trade.scouter.app.ui.components.obsidianBackdrop
import trade.scouter.app.ui.theme.Amber
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Mono
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

@Composable
internal fun ScreenshotReview(
    state: CaptureState,
    onToggle: (String) -> Unit,
    onScout: () -> Unit,
    onPick: () -> Unit,
    onClose: () -> Unit,
) {
    var inspecting by remember { mutableStateOf(false) }
    val ready = state as? CaptureState.Review
    val image = ready?.bitmap?.asImageBitmap()
    if (inspecting && image != null) {
        InspectScreenshot(image) { inspecting = false }
        return
    }
    GlassScreen(Modifier.obsidianBackdrop().safeDrawingPadding()) {
        Column(Modifier.fillMaxWidth().horizon(home = ready != null)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScouterLogo(Modifier.height(30.dp))
                Spacer(Modifier.weight(1f))
                SmallGlassButton("Close", onClose)
            }
            Spacer(Modifier.height(26.dp))
            Text("Screenshot to Scout", style = HudType.ValueStrong, color = IrisMint)
            Spacer(Modifier.height(8.dp))
            val title = when (state) {
                CaptureState.Reading -> "Reading image…"
                CaptureState.Unreadable -> "Can’t read image"
                is CaptureState.Review -> if (state.tokens.isEmpty()) "No tokens found" else "Review tokens"
            }
            Text(
                title, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = AppType.ScreenTitle, color = TextPrimary,
            )
            Spacer(Modifier.height(16.dp))
        }
        if (state == CaptureState.Reading) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = IrisMint)
            Spacer(Modifier.height(16.dp))
            Text("Looking for tickers and mint addresses on this phone.", style = AppType.Body, color = TextSecondary)
            return@GlassScreen
        }
        if (ready != null && image != null) {
            Excerpt(image, ready.focusY) { inspecting = true }
            Spacer(Modifier.height(18.dp))
        }
        if (ready?.unreadableAddress == true) {
            Text(
                "Couldn’t read a possible mint address. Copy it from the original post and use Quick Scout.",
                style = HudType.BodyStrong, color = Amber,
            )
            Spacer(Modifier.height(12.dp))
        }
        if (ready?.limited == true) {
            Text("Some content was skipped. Crop to the tokens you want to check.", style = HudType.BodyStrong, color = Amber)
            Spacer(Modifier.height(12.dp))
        }
        if (ready == null || ready.tokens.isEmpty()) {
            Text(
                if (ready == null) "Choose a single screenshot up to 12 MB, or share it again from your gallery."
                else if (ready.unreadableAddress || ready.limited) "Try another image or a closer crop."
                else "Look for a visible ticker like \$SKR or a full Solana mint address. Try cropping closer to the text.",
                style = AppType.Lede, color = TextSecondary,
            )
            Spacer(Modifier.height(20.dp))
            PrimaryCta("Choose another image", onPick, accent = IrisMint)
            return@GlassScreen
        }
        Text("Only checked tokens are looked up. The image stays on this phone.", style = AppType.Body, color = TextSecondary)
        Spacer(Modifier.height(14.dp))
        GlassPanel(padding = PaddingValues(vertical = 4.dp)) {
            ready.tokens.forEachIndexed { index, token ->
                if (index > 0) GlassDivider(Modifier.padding(horizontal = 16.dp))
                val checked = token.key in ready.checked
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(checked, role = Role.Checkbox) { onToggle(token.key) }
                        .padding(horizontal = 18.dp, vertical = 17.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        when (token) {
                            is Detected.Cashtag -> Text(token.query, style = AppType.Symbol, color = TextPrimary)
                            is Detected.Mint -> {
                                Text("Check every character before selecting", style = HudType.Label, color = Amber)
                                Spacer(Modifier.height(6.dp))
                                Text(token.address, style = Mono, color = TextPrimary)
                            }
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Checkbox(
                        checked, onCheckedChange = null, modifier = Modifier.size(22.dp),
                        colors = CheckboxDefaults.colors(
                            checkedColor = IrisMint, checkmarkColor = OnMint, uncheckedColor = TextMuted,
                        ),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        val label = when (val n = ready.checked.size) {
            0 -> "Select a token"
            1 -> "Scout 1 token"
            else -> "Scout $n tokens"
        }
        PrimaryCta(label, onScout, enabled = ready.checked.isNotEmpty(), accent = IrisMint)
        Spacer(Modifier.height(6.dp))
        QuietAction("Choose another image", onPick, Modifier.align(Alignment.CenterHorizontally), color = TextSecondary)
    }
}

@Composable
private fun Excerpt(image: ImageBitmap, focus: Float, inspect: () -> Unit) {
    val alignment = remember(focus) {
        Alignment { size, space, _ ->
            val x = (space.width - size.width) / 2
            val y = (space.height / 2f - size.height * focus).roundToInt()
            IntOffset(x, y.coerceIn(minOf(0, space.height - size.height), 0))
        }
    }
    Box(
        Modifier.fillMaxWidth().height(162.dp).clip(RoundedCornerShape(16.dp))
            .background(Color.Black).clickable(role = Role.Button, onClickLabel = "Inspect screenshot", onClick = inspect),
    ) {
        Image(image, null, Modifier.fillMaxSize(), alignment = alignment, contentScale = ContentScale.Crop)
        Viewfinder(Modifier.matchParentSize().padding(11.dp))
        Text(
            "View full image",
            Modifier.align(Alignment.BottomEnd).padding(16.dp)
                .background(Color.Black.copy(0.78f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
            style = HudType.Label, color = Color.White,
        )
    }
}

@Composable
private fun InspectScreenshot(image: ImageBitmap, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pinch to zoom", Modifier.weight(1f), style = HudType.Body, color = TextSecondary)
            SmallGlassButton("Done", onClose)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            Image(
                image, "Original screenshot",
                Modifier.fillMaxSize().pointerInput(image) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(1f, 6f)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = offset + pan + (centroid - center - offset) * (1f - next / scale)
                        val max = center * (next - 1f)
                        offset = Offset(delta.x.coerceIn(-max.x, max.x), delta.y.coerceIn(-max.y, max.y))
                        scale = next
                    }
                }.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            )
        }
    }
}
