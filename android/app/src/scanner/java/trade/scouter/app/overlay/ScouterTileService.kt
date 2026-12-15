package trade.scouter.app.overlay

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.launch
import trade.scouter.app.MainActivity
import trade.scouter.app.scouterApp

/**
 * Android Quick Settings tile so Seeker users can toggle the Scouter floating pill directly
 * from the notification shade without switching apps. Standard uses the same tile slot for Quick Scout.
 */
class ScouterTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        renderTile()
    }

    override fun onClick() {
        super.onClick()
        val app = scouterApp
        if (app.overlay.running.value) {
            app.scope.launch { app.settings.setPillEnabled(false) }
            PillService.stop(this)
            renderTile(running = false)
            return
        }
        if (Settings.canDrawOverlays(this)) {
            app.scope.launch { app.settings.setPillEnabled(true) }
            val started = PillService.start(this)
            if (started) {
                renderTile(running = true)
                return
            }
        }
        // Without overlay permission (or if Android requires a visible activity for FGS), open Scouter.
        launchActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchActivity(open: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(this, 101, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(open)
        }
    }

    private fun renderTile(running: Boolean = scouterApp.overlay.running.value) {
        val tile = qsTile ?: return
        tile.label = "Scouter"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (running) "Pill active" else "Pill off"
        }
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
