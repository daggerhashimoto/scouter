package trade.scouter.app.ui.home

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.view.Gravity
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import trade.scouter.app.overlay.QuickTile
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.ui.components.shortAddress
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import trade.scouter.app.R
import trade.scouter.app.overlay.ScouterTileService
import trade.scouter.app.scout.ClipboardIcon
import trade.scouter.app.scout.ScoutIcon
import trade.scouter.app.scout.ScoutTool
import trade.scouter.app.scout.rememberScreenshotPicker
import trade.scouter.app.scouterApp
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.ui.components.GlassDivider
import trade.scouter.app.ui.components.GlassPanel
import trade.scouter.app.ui.components.SmallGlassButton
import trade.scouter.app.ui.theme.AppType
import trade.scouter.app.ui.theme.HudType
import trade.scouter.app.ui.theme.IrisMint
import trade.scouter.app.ui.theme.TextMuted
import trade.scouter.app.ui.theme.TextPrimary
import trade.scouter.app.ui.theme.TextSecondary

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun EditionHome(setup: SetupState, actions: SetupActions, wallet: @Composable () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf<ScoutTool?>(null) }
    val context = LocalContext.current
    val pick = rememberScreenshotPicker()
    val pinned = rememberQuickTile()
    GlassPanel(padding = PaddingValues(0.dp)) {
        ScoutAction(ScoutTool.Screenshot, "Choose screenshot", "Review the matches on this phone", pick)
        GlassDivider(Modifier.padding(horizontal = 18.dp))
        ScoutAction(ScoutTool.Quick, "Check clipboard", "Read copied text once", { scoutClipboard(context) })
    }
    RecentCheck()
    Spacer(Modifier.height(24.dp))
    Text("How to scout", style = AppType.CardTitle, color = TextPrimary)
    Spacer(Modifier.height(10.dp))
    GlassPanel(padding = PaddingValues(0.dp)) {
        for (tool in listOf(ScoutTool.Quick, ScoutTool.Select)) {
            if (tool == ScoutTool.Select) GlassDivider(Modifier.padding(horizontal = 18.dp))
            val open = expanded == tool
            val detail = when {
                tool == ScoutTool.Select -> "Check text in another app"
                pinned == true -> "Find your Quick Settings tile"
                pinned == false -> "Add the shortcut again"
                else -> "Find or add the Quick Settings tile"
            }
            ScoutAction(tool, tool.title, detail, { expanded = if (open) null else tool }, open)
            AnimatedVisibility(visible = open) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                    if (tool == ScoutTool.Quick) QuickHelp(pinned) else SelectionHelp()
                }
            }
        }
    }
}

private fun scoutClipboard(context: Context) {
    if (context.getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked) return
    context.scouterApp.armClipboardScout()
    try {
        context.startActivity(SheetActivity.clipboardIntent(context))
    } catch (_: SecurityException) {
        context.scouterApp.consumeClipboardScout()
        android.widget.Toast.makeText(context, "Enter the ticker in search instead.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ScoutAction(tool: ScoutTool, title: String, detail: String, action: () -> Unit, expanded: Boolean? = null) {
    val angle by animateFloatAsState(when (expanded) { null -> -90f; true -> 180f; false -> 0f }, label = "disclosure")
    val tint = tool.tint.copy(if (expanded == null) .085f else 0f)
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(tint, tint.copy(0f))))
            .semantics { if (expanded != null) stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .clickable(role = Role.Button, onClick = action)
            .padding(horizontal = 17.dp, vertical = if (expanded == null) 17.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tool == ScoutTool.Quick && expanded == null) ClipboardIcon()
        else ScoutIcon(tool, Modifier.size(if (expanded == null) 36.dp else 28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = if (expanded == null) AppType.Symbol else AppType.BodyStrong, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(detail, style = HudType.Label, color = TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.size(16.dp).rotate(angle)) {
            val w = size.width
            val color = if (expanded == null) tool.tint else TextMuted
            val mid = Offset(w * 0.5f, w * 0.65f)
            drawLine(color, Offset(w * 0.19f, w * 0.34f), mid, 1.7.dp.toPx(), StrokeCap.Round)
            drawLine(color, mid, Offset(w * 0.81f, w * 0.34f), 1.7.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun RecentCheck() {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return
    val context = LocalContext.current
    val app = context.scouterApp
    val enabled by app.settings.recentOnHome.collectAsStateWithLifecycle(false)
    if (!enabled) return
    val history by app.spotted.entries.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { app.spotted.load() }
    val latest = history.firstOrNull { !it.isSandbox } ?: return
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) {
            context.startActivity(SheetActivity.intent(context, latest.mint, SheetRequest.SOURCE_SPOTTED, hud = true))
        }.padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Last check", style = HudType.Label, color = TextSecondary)
        Spacer(Modifier.width(12.dp))
        val label = listOfNotNull(latest.symbol, latest.mint.shortAddress()).joinToString(" · ")
        Text(label, Modifier.weight(1f), style = HudType.ValueStrong, color = IrisMint)
    }
}

@Composable
private fun rememberQuickTile(): Boolean? {
    val context = LocalContext.current
    val prefs = remember(context) { QuickTile.prefs(context) }
    var pinned by remember(prefs) { mutableStateOf(QuickTile.status(prefs)) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { changed, _ ->
            pinned = QuickTile.status(changed)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        pinned = QuickTile.status(prefs)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return pinned
}

@Composable
private fun QuickHelp(pinned: Boolean?) {
    val context = LocalContext.current
    var manual by rememberSaveable { mutableStateOf(Build.VERSION.SDK_INT < 33) }
    Text(
        when {
            pinned == true -> "Swipe down twice. Check the next page, then drag Quick Scout to the front in Edit."
            manual -> "Swipe down twice, tap Edit and drag Quick Scout into Quick Settings."
            pinned == false -> "Quick Scout was removed. Add it again to check copied text from any app."
            else -> "Swipe down twice to find Quick Scout. If it’s missing, add it below or use Edit in Quick Settings."
        },
        style = AppType.Body, color = TextSecondary,
    )
    Spacer(Modifier.height(8.dp))
    Text("Copy a ticker or mint, then tap the tile. The clipboard is read once.", style = HudType.Label, color = TextSecondary)
    if (pinned != true && Build.VERSION.SDK_INT >= 33) {
        Spacer(Modifier.height(10.dp))
        SmallGlassButton("Add tile", {
            requestQuickTile(context) { success ->
                if (success) QuickTile.confirmed(context, true)
                manual = !success
            }
        }, spokenLabel = "Add Quick Scout tile")
    }
}

private fun requestQuickTile(context: Context, onResult: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < 33) return onResult(false)
    try {
        context.getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(context, ScouterTileService::class.java),
            context.getString(R.string.quick_scout),
            Icon.createWithResource(context, R.drawable.ic_scouter_notification),
            context.mainExecutor,
        ) { result ->
            onResult(
                result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                    result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED,
            )
        }
    } catch (_: SecurityException) {
        onResult(false)
    }
}

/** A native selectable TextView exposes the same Android text-action menu as other apps. */
@Composable
private fun SelectionHelp() {
    val context = LocalContext.current
    val label = remember(context) { context.applicationInfo.loadLabel(context.packageManager) }
    Text(
        "Long-press SKR, then tap ⋮ and Select to Scout. If it’s missing, use Share → $label.",
        style = AppType.Body, color = TextSecondary,
    )
    Spacer(Modifier.height(12.dp))
    AndroidView(
        modifier = Modifier.fillMaxWidth().background(ScoutTool.Select.tint.copy(0.08f), RoundedCornerShape(12.dp)),
        factory = { context ->
            TextView(context).apply {
                // TextView omits PROCESS_TEXT if it has no view ID.
                id = R.id.scout_selection_sample
                setTextIsSelectable(true)
                setText(R.string.scout_selection_example)
                textSize = 20f
                gravity = Gravity.CENTER
                minHeight = (56 * resources.displayMetrics.density).toInt()
                setTextColor(ScoutTool.Select.tint.toArgb())
                highlightColor = ScoutTool.Select.tint.copy(0.32f).toArgb()
            }
        },
    )
}
