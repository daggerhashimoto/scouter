package trade.scouter.app.scanner

/** A token seen on screen in [sourcePackage]. Carries only the match, never the surrounding text. */
data class Detection(val detected: Detected, val sourcePackage: String)

/** The string the sheet resolves: `$SYMBOL` for cashtags, the address for mints. */
val Detected.query: String
    get() = when (this) {
        is Detected.Cashtag -> "$$symbol"
        is Detected.Mint -> address
    }
