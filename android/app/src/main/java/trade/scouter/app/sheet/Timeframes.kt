package trade.scouter.app.sheet

/**
 * Chart timeframes: the Worker's `tf` codes and how they read on screen. The Worker lists the ones a
 * token offers in `timeframes` (1w and 1mo only with enough pool history); an older Worker sends none.
 */
object Timeframes {
    /** Tabs when the payload has no `timeframes` (a Worker from before 1w/1mo). */
    val DEFAULT = listOf("15m", "1h", "4h", "1d")

    /** Where a timeframe the token doesn't offer falls back to. */
    const val FALLBACK = "1d"

    /** Minutes and hours stay lower case; day and up read as `1D 1W 1M`. Not `1m`: that's a minute. */
    private val LABELS = mapOf(
        "5m" to "5m", "15m" to "15m", "1h" to "1h", "4h" to "4h",
        "1d" to "1D", "1w" to "1W", "1mo" to "1M",
    )

    /** The one place a timeframe becomes text: the chart tabs and the receipt image. */
    fun label(code: String): String = LABELS[code] ?: code

    /** The Worker's list in its order, minus codes this build can't label; [DEFAULT] without one. */
    fun tabs(available: List<String>?): List<String> =
        available?.filter { it in LABELS }?.takeIf { it.isNotEmpty() } ?: DEFAULT

    /** [selected] if the token offers it, else [FALLBACK] (a long timeframe kept from another token). */
    fun effective(selected: String, available: List<String>?): String =
        if (selected in tabs(available)) selected else FALLBACK
}
