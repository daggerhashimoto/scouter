package trade.scouter.app.overlay

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.edit
import trade.scouter.app.R
import trade.scouter.app.scouterApp
import trade.scouter.app.sheet.SheetActivity

/** The system owns the tile layout. Remember only confirmed callbacks, never a position. */
internal object QuickTile {
    private const val PINNED = "pinned"
    fun prefs(context: Context) = context.getSharedPreferences("quick_scout", Context.MODE_PRIVATE)
    fun confirmed(context: Context, pinned: Boolean) {
        val state = prefs(context)
        if (status(state) != pinned) state.edit { putBoolean(PINNED, pinned) }
    }
    fun status(prefs: SharedPreferences): Boolean? =
        if (prefs.contains(PINNED)) prefs.getBoolean(PINNED, false) else null
}

/** A momentary action, never a background clipboard listener. Only Android can bind this tile. */
class ScouterTileService : TileService() {
    override fun onTileAdded() {
        super.onTileAdded()
        QuickTile.confirmed(this, true)
    }

    override fun onTileRemoved() {
        QuickTile.confirmed(this, false)
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            QuickTile.confirmed(this@ScouterTileService, true)
            state = Tile.STATE_INACTIVE
            label = getString(R.string.quick_scout)
            if (Build.VERSION.SDK_INT >= 29) subtitle = "Clipboard"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun(::openClipboard) else openClipboard()
    }

    @Suppress("DEPRECATION") // API 26–33 only have the Intent overload.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openClipboard() {
        if (isLocked) return
        val sheet = SheetActivity.clipboardIntent(this).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_NO_ANIMATION,
        )
        // Only the private sheet can consume this request, once and after it gains focus.
        scouterApp.armClipboardScout()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(
                        this, 0, sheet,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_CANCEL_CURRENT,
                    ),
                )
            } else {
                startActivityAndCollapse(sheet)
            }
        } catch (_: SecurityException) {
            scouterApp.consumeClipboardScout()
        }
    }
}
