package trade.scouter.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.Crimson
import trade.scouter.app.ui.theme.GlassBottom
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.GlassTop
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.OnMint
import trade.scouter.app.ui.theme.SurfaceRaised
import trade.scouter.app.ui.theme.TextFaint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary
import trade.scouter.app.ui.theme.glass

// Obsidian Glass for the in-app tabs (Home, Sandbox, Spotted, Settings). Built on the overlay kit
// in GlassKit.kt and Glass.kt, which stays untouched.

val PanelShape = RoundedCornerShape(22.dp)
val RowShape = RoundedCornerShape(18.dp)

/** The screen behind every tab: obsidian with a faint cool light from the top, so glass has depth. */
fun Modifier.obsidianBackdrop(): Modifier = drawBehind {
    drawRect(Color(0xFF090B0E))
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFF1B2433).copy(alpha = 0.55f), Color.Transparent),
            center = Offset(size.width * 0.5f, -size.width * 0.15f),
            radius = size.width * 1.15f,
        ),
    )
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        content = content,
    )
}

/** A tab title with its one-line purpose. */
@Composable
fun ScreenHeader(title: String, lede: String?, modifier: Modifier = Modifier, below: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(start = 2.dp, top = 8.dp, bottom = 20.dp)) {
        Text(title, style = AppType.ScreenTitle, color = TextPrimary)
        if (lede != null) {
            Spacer(Modifier.height(6.dp))
            Text(lede, style = AppType.Lede, color = TextMuted)
        }
        if (below != null) {
            Spacer(Modifier.height(10.dp))
            below()
        }
    }
}

/** Uppercase label above a glass group, with an optional muted note on the right or below. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, note: String? = null) {
    Column(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp)) {
        Text(text.uppercase(), style = AppType.Group, color = TextSecondary)
        if (note != null) {
            Spacer(Modifier.height(4.dp))
            Text(note, style = HudType.Label, color = TextMuted)
        }
    }
}

/** A glass group: the HUD's surface, with padding. Shadows and glow stay off for stacked panels. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    tone: GlassTone = GlassTone.Neutral,
    outer: Boolean = false,
    shape: Shape = PanelShape,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().glass(shape, tone, outer).clip(shape).padding(padding), content = content)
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
fun SmallGlassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier
            .heightIn(min = 34.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = HudType.ValueStrong, color = if (enabled) TextPrimary else TextFaint, maxLines = 1)
    }
}

/** The kit's switch: mint track when on (the selected state), a recessed glass track when off. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = OnMint,
            checkedTrackColor = Mint,
            checkedBorderColor = Mint,
            uncheckedThumbColor = TextSecondary,
            uncheckedTrackColor = Color.White.copy(alpha = 0.06f),
            uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
            disabledUncheckedThumbColor = TextFaint,
            disabledUncheckedTrackColor = Color.White.copy(alpha = 0.03f),
            disabledUncheckedBorderColor = Color.White.copy(alpha = 0.08f),
        ),
    )
}

/** A token logo with its initial underneath, so a missing or slow image still reads. */
@Composable
fun CoinLogo(url: String?, symbol: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(SurfaceRaised).border(1.dp, Color.White.copy(alpha = 0.06f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol?.trimStart('$')?.take(1)?.uppercase().orEmpty(), style = HudType.ValueStrong, color = TextMuted)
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

/** The edge pill in miniature: a dark glass capsule with its mint handle when it is on. */
@Composable
fun PillMark(on: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.size(width = 30.dp, height = 44.dp).glass(shape, outer = false), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 3.dp, height = 18.dp)
                .clip(CircleShape)
                .background(if (on) Mint else Color.White.copy(alpha = 0.18f)),
        )
    }
}

// ---- Bottom navigation ------------------------------------------------------------------------

enum class NavGlyph { Home, Sandbox, Spotted, Settings }

data class NavItem(val label: String, val glyph: NavGlyph)

/** A quiet glass tab bar: muted glyphs, the selected tab in mint with a short mint bar above it. */
@Composable
fun GlassNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(GlassTop, GlassBottom)))
                drawRect(Color.White.copy(alpha = 0.07f), size = Size(size.width, 1.dp.toPx()))
            }
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp)) {
            items.forEachIndexed { i, item ->
                val on = i == selected
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .semantics { this.selected = on }
                        .clickable(role = Role.Tab) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(width = 22.dp, height = 2.dp)
                            .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(if (on) Mint else Color.Transparent),
                    )
                    Spacer(Modifier.height(10.dp))
                    NavIcon(item.glyph, if (on) Mint else TextMuted, Modifier.size(24.dp))
                    Spacer(Modifier.height(5.dp))
                    Text(item.label, style = AppType.Nav, color = if (on) TextPrimary else TextMuted, maxLines = 1)
                }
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
            NavGlyph.Sandbox -> sandbox(color, stroke)
            NavGlyph.Spotted -> spotted(color, stroke)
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
    // A chat bubble: the mock chat the Sandbox stands in for.
    val r = size.width * 0.16f
    val path = Path().apply {
        moveTo(size.width * 0.16f + r, size.height * 0.20f)
        lineTo(size.width * 0.84f - r, size.height * 0.20f)
        quadraticTo(size.width * 0.84f, size.height * 0.20f, size.width * 0.84f, size.height * 0.20f + r)
        lineTo(size.width * 0.84f, size.height * 0.66f - r)
        quadraticTo(size.width * 0.84f, size.height * 0.66f, size.width * 0.84f - r, size.height * 0.66f)
        lineTo(size.width * 0.46f, size.height * 0.66f)
        lineTo(size.width * 0.28f, size.height * 0.82f)
        lineTo(size.width * 0.30f, size.height * 0.66f)
        lineTo(size.width * 0.16f + r, size.height * 0.66f)
        quadraticTo(size.width * 0.16f, size.height * 0.66f, size.width * 0.16f, size.height * 0.66f - r)
        lineTo(size.width * 0.16f, size.height * 0.20f + r)
        quadraticTo(size.width * 0.16f, size.height * 0.20f, size.width * 0.16f + r, size.height * 0.20f)
        close()
    }
    drawPath(path, color, style = stroke)
    drawLine(color, p(0.33f, 0.37f), p(0.67f, 0.37f), stroke.width, StrokeCap.Round)
    drawLine(color, p(0.33f, 0.49f), p(0.55f, 0.49f), stroke.width, StrokeCap.Round)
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
