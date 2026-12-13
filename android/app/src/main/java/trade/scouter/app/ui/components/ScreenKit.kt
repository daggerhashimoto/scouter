package trade.scouter.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import trade.scouter.app.R
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.TextFaint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.glass

// Obsidian Glass for the in-app tabs (Home, Spotted, Sandbox, Settings). Built on the overlay kit
// in GlassKit.kt and Glass.kt, which stays untouched.

val PanelShape = RoundedCornerShape(24.dp)
val RowShape = RoundedCornerShape(18.dp)

private val Ink = Color(0xFF080A0F)

fun Modifier.obsidianBackdrop(): Modifier = background(Ink)

/** Keep room for text on narrow phones and at larger font scales. */
@Composable
internal fun compactLayout(): Boolean {
    val density = LocalDensity.current
    return LocalWindowInfo.current.containerSize.width / density.density < 368f * density.fontScale
}

/** The optical artwork scrolls away with the title, so rows always sit on solid ink. */
@Composable
fun Modifier.horizon(home: Boolean = false): Modifier {
    val artwork = ImageBitmap.imageResource(R.drawable.scouter_horizon)
    val compact = compactLayout()
    return drawBehind {
        val inset = 20.dp.roundToPx()
        val width = size.width.toInt() + 2 * inset
        val height = (if (home) 278.dp else 182.dp).roundToPx()
        val area = Size(width.toFloat(), height.toFloat())
        drawImage(
            artwork,
            dstOffset = IntOffset(-inset, -inset),
            dstSize = IntSize(width, height),
            alpha = when {
                compact -> 0.34f
                home -> 1f
                else -> 0.72f
            },
        )
        drawRect(
            Brush.horizontalGradient(
                0f to Ink.copy(alpha = 0.4f),
                0.53f to Ink.copy(alpha = if (home) 0.21f else 0.74f),
                0.92f to Color.Transparent,
                endX = size.width,
            ),
            topLeft = Offset(-inset.toFloat(), -inset.toFloat()),
            size = area,
        )
    }
}

/** Scrollable tab body: header, then glass groups. */
@Composable
fun GlassScreen(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        content = content,
    )
}

/** A tab title with its one-line purpose. */
@Composable
fun ScreenHeader(title: String, lede: String?, modifier: Modifier = Modifier, below: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().horizon().padding(start = 2.dp, top = 12.dp, bottom = 22.dp)) {
        Text(title, Modifier.semantics { heading() }, style = AppType.ScreenTitle, color = Color.White)
        if (lede != null) {
            Spacer(Modifier.height(6.dp))
            Text(lede, Modifier.fillMaxWidth(0.76f), style = AppType.Lede, color = TextSecondary)
        }
        if (below != null) {
            Spacer(Modifier.height(10.dp))
            below()
        }
    }
}

/** Section heading, with an optional description. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, note: String? = null) {
    Column(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp)) {
        Text(text, style = AppType.CardTitle, color = TextPrimary)
        if (note != null) {
            Spacer(Modifier.height(4.dp))
            Text(note, style = HudType.Label, color = TextMuted)
        }
    }
}

/** A quiet surface for in-app controls. Keep the stronger glow for warnings. */
fun Modifier.appPanel(shape: Shape = PanelShape): Modifier =
    clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFF171C25), Color(0xFF11151D))))
        .border(
            1.dp,
            Brush.verticalGradient(listOf(Color(0x2FFFFFFF), Color(0x0EFFFFFF), Color(0x18FFFFFF))),
            shape,
        )

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    tone: GlassTone = GlassTone.Neutral,
    outer: Boolean = false,
    shape: Shape = PanelShape,
    padding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = if (tone == GlassTone.Neutral) Modifier.appPanel(shape) else Modifier.glass(shape, tone, outer).clip(shape)
    Column(modifier.fillMaxWidth().then(surface).padding(padding), content = content)
}

/** A tinted outline label in the [StatusBadge] style, for states that have no [BadgeKind]. */
@Composable
fun TagBadge(label: String, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Text(
        label.uppercase(),
        modifier
            .clip(shape)
            .background(color.copy(alpha = if (color == TextMuted) 0.08f else 0.15f))
            .border(1.dp, color.copy(alpha = 0.32f), shape)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        style = HudType.Badge,
        color = color,
        maxLines = 1,
    )
}

/** Where a token was spotted: a quiet neutral chip. */
@Composable
fun SourceChip(label: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Text(
        label,
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        style = AppType.Caption,
        color = TextSecondary,
        maxLines = 1,
    )
}

/** Compact outline button for in-row actions ("Allow", "App info"). */
@Composable
fun SmallGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    spokenLabel: String? = null,
) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Color(0xDD1B222D))
            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val label = if (spokenLabel == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = spokenLabel }
        Text(text, label, style = HudType.ValueStrong, color = if (enabled) TextPrimary else TextFaint, maxLines = 1)
    }
}

/** The kit's switch: mint track when on (the selected state), a recessed glass track when off. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = OnMint,
            checkedTrackColor = IrisMint,
            checkedBorderColor = IrisMint,
            uncheckedThumbColor = TextSecondary,
            uncheckedTrackColor = Color.White.copy(alpha = 0.06f),
            uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
            disabledUncheckedThumbColor = TextFaint,
            disabledUncheckedTrackColor = Color.White.copy(alpha = 0.03f),
            disabledUncheckedBorderColor = Color.White.copy(alpha = 0.08f),
        ),
    )
}

private val avatarColors = listOf(IrisMint, Color(0xFFA8B7FF), Color(0xFFF2B5DD), Color(0xFFFFC585), Color(0xFF84CFFF))

internal fun avatarColor(name: String) = avatarColors[name.hashCode().mod(avatarColors.size)]

/** A token logo with its initial underneath, so a missing or slow image still reads. */
@Composable
fun CoinLogo(url: String?, symbol: String?, size: Dp, modifier: Modifier = Modifier) {
    val tint = avatarColor(symbol.orEmpty())
    Box(
        modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.04f))))
            .border(1.dp, tint.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // The adjacent symbol already names the asset, even when its image is missing.
        Text(symbol?.trimStart('$')?.take(1)?.uppercase().orEmpty(), Modifier.clearAndSetSemantics {}, style = AppType.Symbol, color = tint)
        if (url != null) AsyncImage(url, null, Modifier.size(size).clip(CircleShape))
    }
}

/** A change rounded to what is shown (two decimals), so `-0.004` reads and colours as flat. */
private fun shownChange(value: Double?): Double? =
    if (value == null || !value.isFinite()) null else Math.round(value * 100.0) / 100.0

/** `+2.59%`, `−0.87%` with a true minus (as wide as the plus), and `+0.00%` when flat, as on the HUD. */
fun signedPercent(value: Double?): String {
    val shown = shownChange(value) ?: return "—"
    return if (shown == 0.0) "+0.00%" else formatPercent(shown).replace('-', '\u2212')
}

/** Mint up, red down, muted when unknown or flat at two decimals. */
fun changeTint(value: Double?): Color {
    val shown = shownChange(value)
    return when {
        shown == null || shown == 0.0 -> TextMuted
        shown > 0.0 -> Mint
        else -> Crimson
    }
}

/** Label on the left, value on the right: one line of a settings group. */
@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = TextPrimary) {
    Row(modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.padding(end = 16.dp), style = AppType.Body, color = TextMuted, maxLines = 1)
        Spacer(Modifier.weight(1f))
        Text(value, style = AppType.BodyStrong, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** ✓ drawn as a path, matching the kit's stroke glyphs. */
@Composable
fun CheckGlyph(color: Color, modifier: Modifier = Modifier, stroke: Dp = 1.8.dp) {
    Canvas(modifier) {
        val s = stroke.toPx()
        val p = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.54f)
            lineTo(size.width * 0.40f, size.height * 0.80f)
            lineTo(size.width * 0.88f, size.height * 0.22f)
        }
        drawPath(p, color, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// ---- Bottom navigation ------------------------------------------------------------------------

enum class NavGlyph { Home, Spotted, Sandbox, Settings }

data class NavItem(val label: String, val glyph: NavGlyph)

/** A single line of light tracks the selected tab. Mirrored coordinates follow the row in RTL. */
@Composable
private fun Modifier.tabLight(index: Int, count: Int, bottom: Boolean): Modifier {
    val position = animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = tween(if (rememberReducedMotion()) 0 else 225, easing = Emphasized),
        label = "Tab position",
    )
    return drawBehind {
        val cell = size.width / count
        val logicalX = (position.value + 0.5f) * cell
        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - logicalX else logicalX
        val y = if (bottom) 0f else size.height
        val center = Offset(x, y)
        drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        val beam = if (bottom) 32.dp.toPx() else cell * 0.63f
        drawRect(Brush.radialGradient(listOf(IrisMint.copy(alpha = 0.095f), Color.Transparent), center, cell * 0.59f))
        drawRoundRect(
            IrisMint,
            Offset(x - beam / 2f, if (bottom) 0f else y - 2.dp.toPx()),
            Size(beam, 2.dp.toPx()),
            CornerRadius(2.dp.toPx()),
        )
    }
}

@Composable
private fun selectedTint(selected: Boolean): Color {
    val tint by animateColorAsState(
        if (selected) IrisMint else Color(0xFFA1AABE),
        animationSpec = tween(if (rememberReducedMotion()) 0 else 165),
        label = "Tab color",
    )
    return tint
}

@Composable
fun <T> ScreenTabs(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup().tabLight(options.indexOf(selected), options.size, bottom = false),
    ) {
        for (item in options) {
            val active = selected == item
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics { this.selected = active }
                    .clickable(role = Role.Tab) { onSelect(item) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(item), style = AppType.BodyStrong, color = selectedTint(active))
            }
        }
    }
}

@Composable
fun GlassNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(Color(0xFF0D1017))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .selectableGroup().tabLight(selected, items.size, bottom = true),
    ) {
        items.forEachIndexed { i, item ->
            val on = i == selected
            val tint = selectedTint(on)
            Column(
                Modifier.weight(1f)
                    .semantics { this.selected = on }
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .padding(top = 12.dp, bottom = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NavIcon(item.glyph, tint, Modifier.size(26.dp))
                Spacer(Modifier.height(6.dp))
                Text(item.label, style = AppType.Nav, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Tab glyphs drawn at the kit's stroke weight, so they match the HUD's chevrons and arrows. */
@Composable
fun NavIcon(glyph: NavGlyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            NavGlyph.Home -> home(color, stroke)
            NavGlyph.Spotted -> spotted(color, stroke)
            NavGlyph.Sandbox -> sandbox(color, stroke)
            NavGlyph.Settings -> settings(color, stroke)
        }
    }
}

private fun DrawScope.p(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.home(color: Color, stroke: Stroke) {
    val path = Path().apply {
        moveTo(size.width * 0.16f, size.height * 0.46f)
        lineTo(size.width * 0.50f, size.height * 0.17f)
        lineTo(size.width * 0.84f, size.height * 0.46f)
        moveTo(size.width * 0.25f, size.height * 0.39f)
        lineTo(size.width * 0.25f, size.height * 0.83f)
        lineTo(size.width * 0.75f, size.height * 0.83f)
        lineTo(size.width * 0.75f, size.height * 0.39f)
        moveTo(size.width * 0.42f, size.height * 0.83f)
        lineTo(size.width * 0.42f, size.height * 0.62f)
        lineTo(size.width * 0.58f, size.height * 0.62f)
        lineTo(size.width * 0.58f, size.height * 0.83f)
    }
    drawPath(path, color, style = stroke)
}

private fun DrawScope.sandbox(color: Color, stroke: Stroke) {
    val w = size.width
    val path = Path().apply {
        moveTo(w * 0.38f, w * 0.14f)
        lineTo(w * 0.38f, w * 0.41f)
        lineTo(w * 0.16f, w * 0.75f)
        quadraticTo(w * 0.10f, w * 0.86f, w * 0.24f, w * 0.86f)
        lineTo(w * 0.76f, w * 0.86f)
        quadraticTo(w * 0.90f, w * 0.86f, w * 0.84f, w * 0.75f)
        lineTo(w * 0.62f, w * 0.41f)
        lineTo(w * 0.62f, w * 0.14f)
    }
    drawPath(path, color, style = stroke)
    drawLine(color, p(0.30f, 0.14f), p(0.70f, 0.14f), stroke.width, StrokeCap.Round)
    drawLine(color, p(0.27f, 0.61f), p(0.73f, 0.61f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.spotted(color: Color, stroke: Stroke) {
    // A scope: ring, centre dot and four ticks.
    val c = center
    val r = size.minDimension * 0.27f
    drawCircle(color, r, c, style = stroke)
    drawCircle(color, size.minDimension * 0.06f, c)
    val inner = r + size.minDimension * 0.04f
    val outer = size.minDimension * 0.45f
    listOf(Offset(0f, -1f), Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f)).forEach { d ->
        drawLine(color, c + d * inner, c + d * outer, stroke.width, StrokeCap.Round)
    }
}

private fun DrawScope.settings(color: Color, stroke: Stroke) {
    // Two sliders.
    val knob = size.minDimension * 0.09f
    fun slider(y: Float, x: Float) {
        drawLine(color, p(0.16f, y), Offset(size.width * x - knob - 1.5f * stroke.width, size.height * y), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(size.width * x + knob + 1.5f * stroke.width, size.height * y), p(0.84f, y), stroke.width, StrokeCap.Round)
        drawCircle(color, knob, p(x, y), style = stroke)
    }
    slider(0.34f, 0.62f)
    slider(0.66f, 0.38f)
}

/** Rounded-rect helper for skeleton bars in rows. */
@Composable
fun SkeletonBar(width: Dp, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    Skeleton(modifier.size(width = width, height = height), RoundedCornerShape(4.dp))
}
