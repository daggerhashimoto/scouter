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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
    val pick = rememberScreenshotPicker()
    GlassPanel(padding = PaddingValues(0.dp)) {
        ScoutTool.entries.forEachIndexed { index, tool ->
            if (index > 0) GlassDivider(Modifier.padding(horizontal = 18.dp))
            val open = expanded == tool
            val screenshot = tool == ScoutTool.Screenshot
            val detail = when (tool) {
                ScoutTool.Screenshot -> "Choose an image or share one to Scouter"
                ScoutTool.Quick -> "Check copied text from Quick Settings"
                ScoutTool.Select -> "Look up highlighted text in another app"
            }
            val angle by animateFloatAsState(if (screenshot) -90f else if (open) 180f else 0f, label = "disclosure")
            val tint = if (screenshot) tool.tint.copy(0.075f) else tool.tint.copy(0f)
            Row(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(tint, tint.copy(0f))))
                    .semantics { if (!screenshot) stateDescription = if (open) "Expanded" else "Collapsed" }
                    .clickable(role = Role.Button) {
                        if (screenshot) pick() else expanded = if (open) null else tool
                    }
                    .padding(horizontal = 17.dp, vertical = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScoutIcon(tool)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(tool.title, style = AppType.Symbol, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(detail, style = HudType.Label, color = TextSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Canvas(Modifier.size(16.dp).rotate(angle)) {
                    val w = size.width
                    val color = if (screenshot) IrisMint else TextMuted
                    val mid = Offset(w * 0.5f, w * 0.65f)
                    drawLine(color, Offset(w * 0.19f, w * 0.34f), mid, 1.7.dp.toPx(), StrokeCap.Round)
                    drawLine(color, mid, Offset(w * 0.81f, w * 0.34f), 1.7.dp.toPx(), StrokeCap.Round)
                }
            }
            AnimatedVisibility(visible = open) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                    when (tool) {
                        ScoutTool.Quick -> QuickHelp()
                        ScoutTool.Select -> SelectionHelp()
                        ScoutTool.Screenshot -> Unit
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    wallet()
}

@Composable
private fun QuickHelp() {
    val context = LocalContext.current
    var added by rememberSaveable { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(Build.VERSION.SDK_INT < 33) }
    Text(
        if (manual) "Swipe down twice, tap Edit and drag Quick Scout into Quick Settings."
        else "Copy a ticker or mint, swipe down and tap Quick Scout. Scouter reads the clipboard once, only when you tap.",
        style = AppType.Body, color = TextSecondary,
    )
    Spacer(Modifier.height(10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!manual) {
            SmallGlassButton(
                if (added) "Tile added" else "Add tile",
                {
                    requestQuickTile(context) { success ->
                        added = success
                        manual = !success
                    }
                },
                enabled = !added,
                spokenLabel = if (added) "Quick Scout tile added" else "Add Quick Scout tile",
            )
        }
        SmallGlassButton("Check clipboard", {
            context.scouterApp.armClipboardScout()
            context.startActivity(SheetActivity.clipboardIntent(context))
        })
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
    Text(
        "Long-press SKR below. In the text menu, choose Select to Scout. Look under ⋮ or use Share → Scouter if needed.",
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
