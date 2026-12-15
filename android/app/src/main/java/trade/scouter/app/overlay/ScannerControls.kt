package trade.scouter.app.overlay

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

/** The shared UI can coordinate with Full Scanner, but never constructs a window or service. */
internal interface ScannerControls {
    val running: StateFlow<Boolean>
    val accessibilityEnabled: Boolean
    fun startPill(): Boolean
    fun stopPill()
    fun onSheetShown()
    fun onSheetHidden()
    fun holdForWallet(hold: Boolean)

    // Debug Lab controls.
    var sheetActivity: Class<out Activity>
    val accessibilityConnected: Boolean
    fun dumpTrees(count: Int)
}
