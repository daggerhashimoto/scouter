package trade.scouter.app.scout

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.IntSize
import trade.scouter.app.sheet.SearchField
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
    onFocus: (String) -> Unit,
    onSwitchMode: () -> Unit,
    onManual: (String) -> Unit,
    onSwapReading: (String) -> Unit,
) {
    var inspecting by remember { mutableStateOf(false) }
    val ready = state as? CaptureState.Review
    val image = ready?.bitmap?.asImageBitmap()
    if (inspecting && image != null) {
        InspectScreenshot(image) { inspecting = false }
        return
    }
    if (ready != null && image != null && ready.tokens.isNotEmpty()) {
        Picks(ready, image, onClose, onFocus, onToggle, onSwitchMode, onScout, onPick, onSwapReading) { inspecting = true }
        return
    }
    GlassScreen(Modifier.obsidianBackdrop().safeDrawingPadding()) {
        ReviewHeader(onClose)
        Spacer(Modifier.height(20.dp))
        val title = when (state) {
            CaptureState.Reading -> "Reading image…"
            CaptureState.Unreadable -> "Can’t read image"
            CaptureState.Expired -> "Review closed"
            is CaptureState.Review -> "No tokens found"
        }
        Text(title, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = AppType.ScreenTitle, color = TextPrimary)
        Spacer(Modifier.height(16.dp))
        if (state == CaptureState.Reading) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = IrisMint)
            Spacer(Modifier.height(16.dp))
            Text("Looking for tickers and mint addresses on this phone.", style = AppType.Body, color = TextSecondary)
            return@GlassScreen
        }
        if (ready != null && image != null) {
            Excerpt(image, null) { inspecting = true }
            Spacer(Modifier.height(18.dp))
        }
        if (ready != null) ScanWarnings(ready)
        Text(
            when {
                state == CaptureState.Expired -> "Your image wasn’t saved. Choose it again to start a new review."
                ready == null -> "Choose a single screenshot up to 12 MB, or share it again from your gallery."
                ready.unreadableAddress || ready.limited -> "Try another image or a closer crop."
                else -> "Look for a ticker like \$SKR or a full Solana mint address. Try cropping closer to the text."
            },
            style = AppType.Lede, color = TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryCta("Choose another image", onPick, accent = IrisMint)
        Spacer(Modifier.height(24.dp))
        Text("Enter a ticker or mint", style = HudType.BodyStrong, color = TextPrimary)
        Spacer(Modifier.height(10.dp))
        SearchField(onSearch = onManual)
    }
}

@Composable
private fun ReviewHeader(onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().horizon(home = true), verticalAlignment = Alignment.CenterVertically) {
        ScouterLogo(Modifier.height(26.dp))
        Spacer(Modifier.weight(1f))
        SmallGlassButton("Close", onClose)
    }
}

@Composable
private fun ScanWarnings(ready: CaptureState.Review) {
    if (ready.unreadableAddress) {
        Text(
            "Couldn’t read a possible mint address. Copy it from the original post and use Quick Scout.",
            style = HudType.BodyStrong, color = Amber,
        )
        Spacer(Modifier.height(12.dp))
    }
    if (ready.limited) {
        Text("Some content was skipped. Crop to the tokens you want to check.", style = HudType.BodyStrong, color = Amber)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Picks(
    ready: CaptureState.Review,
    image: ImageBitmap,
    close: () -> Unit,
    focus: (String) -> Unit,
    toggle: (String) -> Unit,
    switch: () -> Unit,
    scout: () -> Unit,
    pick: () -> Unit,
    swapReading: (String) -> Unit,
    inspect: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().obsidianBackdrop().safeDrawingPadding().padding(horizontal = 20.dp)) {
        // Keep the source and approval visible as long lists scroll. Short landscape viewports need one scroll.
        val short = maxHeight < 560.dp || LocalDensity.current.fontScale > 1.45f
        val page = if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(page.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
            ReviewHeader(close)
            Spacer(Modifier.height(12.dp))
            Text("Review tokens", style = AppType.ScreenTitle, color = TextPrimary)
            Spacer(Modifier.height(14.dp))
            Excerpt(image, ready.bounds[ready.focused], inspect)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                Text(if (ready.batch) "${ready.checked.size} of ${ready.tokens.size} selected"
                    else if (ready.tokens.size == 1) "1 match" else "${ready.tokens.size} matches",
                    style = HudType.ValueStrong, color = TextSecondary)
                if (ready.tokens.size > 1) QuietAction(if (ready.batch) "Choose one" else "Choose several", switch, color = IrisMint)
            }
            Spacer(Modifier.height(6.dp))
            Column(if (short) Modifier else Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                ScanWarnings(ready)
                GlassPanel(padding = PaddingValues(vertical = 3.dp)) {
                    ready.tokens.forEachIndexed { index, token ->
                        if (index > 0) GlassDivider(Modifier.padding(horizontal = 16.dp))
                        PickRow(token, ready, focus, toggle)
                        ready.otherReadings[token.key]?.let { other ->
                            FlowRow(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Check the last letter", style = HudType.Label, color = TextSecondary)
                                QuietAction("Use ${other.query}", { swapReading(token.key) }, color = IrisMint)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (ready.batch) "Tap a name to see it in the image. Only checked tokens leave your phone."
                    else "Only the token you check is looked up. Your image stays on this phone.",
                    style = HudType.Body, color = TextSecondary)
            }
            Spacer(Modifier.height(14.dp))
            val only = ready.tokens.singleOrNull { it.key in ready.checked }
            val label = when {
                ready.checked.isEmpty() -> if (ready.batch) "Select a token" else "Confirm the address"
                only is Detected.Cashtag -> "Check ${only.query}"
                only is Detected.Mint -> "Check this mint"
                else -> "Check ${ready.checked.size} tokens"
            }
            PrimaryCta(label, scout, enabled = ready.checked.isNotEmpty(), accent = IrisMint)
            QuietAction("Choose another image", pick, Modifier.align(Alignment.CenterHorizontally), color = TextSecondary)
        }
    }
}

@Composable
private fun PickRow(
    token: Detected,
    review: CaptureState.Review,
    focus: (String) -> Unit,
    toggle: (String) -> Unit,
) {
    val focused = token.key == review.focused
    val checked = token.key in review.checked
    val select = review.batch || token is Detected.Mint
    Row(Modifier.fillMaxWidth().background(if (focused) IrisMint.copy(alpha = .065f) else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Show in screenshot") { focus(token.key) }
                .semantics { selected = focused }
                .heightIn(min = 58.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            when (token) {
                is Detected.Cashtag -> Text(token.query, style = AppType.Symbol, color = if (focused) IrisMint else TextPrimary)
                is Detected.Mint -> {
                    Text("Check every character before selecting", style = HudType.Label, color = Amber)
                    Spacer(Modifier.height(6.dp))
                    Text(token.address, style = Mono, color = TextPrimary)
                }
            }
        }
        if (select) {
            Box(
                Modifier.size(54.dp).toggleable(checked, role = Role.Checkbox) { toggle(token.key) }
                    .semantics { contentDescription = "Include ${token.query}" },
                contentAlignment = Alignment.Center,
            ) {
                Checkbox(checked, onCheckedChange = null, modifier = Modifier.size(22.dp),
                    colors = CheckboxDefaults.colors(checkedColor = IrisMint, checkmarkColor = OnMint, uncheckedColor = TextMuted))
            }
        } else if (focused) {
            ScoutIcon(ScoutTool.Screenshot, Modifier.padding(end = 16.dp).size(22.dp))
        }
    }
}

@Composable
private fun Excerpt(image: ImageBitmap, bounds: Rect?, inspect: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(162.dp).clip(RoundedCornerShape(16.dp))
            .background(Color.Black).clickable(role = Role.Button, onClickLabel = "Inspect screenshot", onClick = inspect),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cover = maxOf(size.width / image.width, size.height / image.height)
            val scale = if (bounds == null) cover else {
                val readable = minOf(22.dp.toPx() / bounds.height(), size.width * .88f / bounds.width())
                readable.coerceIn(cover, cover * 2.5f)
            }
            val w = (image.width * scale).roundToInt()
            val h = (image.height * scale).roundToInt()
            val cx = bounds?.exactCenterX() ?: image.width / 2f
            val cy = bounds?.exactCenterY() ?: image.height / 2f
            val x = (center.x - cx * scale).roundToInt().coerceIn(minOf(0, size.width.roundToInt() - w), 0)
            val y = (center.y - cy * scale).roundToInt().coerceIn(minOf(0, size.height.roundToInt() - h), 0)
            drawImage(image, dstOffset = IntOffset(x, y), dstSize = IntSize(w, h), filterQuality = FilterQuality.Medium)
            if (bounds != null) {
                val pad = 4.dp.toPx()
                val start = Offset(x + bounds.left * scale - pad, y + bounds.top * scale - pad)
                val frame = Size(bounds.width() * scale + 2 * pad, bounds.height() * scale + 2 * pad)
                val radius = CornerRadius(5.dp.toPx())
                drawRoundRect(Color.Black.copy(.56f), start, frame, radius, style = Stroke(3.dp.toPx()))
                drawRoundRect(IrisMint, start, frame, radius, style = Stroke(1.5.dp.toPx()))
            }
        }
        Viewfinder(Modifier.matchParentSize().padding(11.dp))
        Text(
            "View full image",
            Modifier.align(if (bounds != null && bounds.bottom > image.height * .8f) Alignment.TopEnd else Alignment.BottomEnd)
                .padding(16.dp).background(Color.Black.copy(0.78f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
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
