package trade.scouter.app.overlay

import trade.scouter.app.ScouterApp

/** No window, accessibility reader or foreground service is built into Standard, even in debug. */
@Suppress("UNUSED_PARAMETER")
internal fun createOverlay(app: ScouterApp): ScannerControls? = null
