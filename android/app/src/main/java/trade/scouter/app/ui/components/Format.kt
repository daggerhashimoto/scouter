package trade.scouter.app.ui.components

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlin.math.abs

// Display formatting for prices, amounts and ages. Pure Kotlin; US-style separators throughout.

private const val DASH = "—"

/** `$351.41`, `$0.002652`, `$0.00000001774`: two decimals from $1, else four significant digits. */
fun formatUsd(value: Double?): String {
    if (value == null || !value.isFinite()) return DASH
    if (value == 0.0) return "$0"
    val sign = if (value < 0) "-" else ""
    val v = abs(value)
    val body = if (v >= 1) {
        String.format(Locale.US, "%,.2f", v)
    } else {
        BigDecimal.valueOf(v).round(MathContext(4, RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString()
    }
    return "$sign$$body"
}

/** `$1.91M`, `$56.3K`, `$812`. */
fun formatCompactUsd(value: Double?): String {
    if (value == null || !value.isFinite()) return DASH
    val v = abs(value)
    val sign = if (value < 0) "-" else ""
    return sign + when {
        v >= 1e9 -> String.format(Locale.US, "$%.2fB", v / 1e9)
        v >= 1e6 -> String.format(Locale.US, "$%.2fM", v / 1e6)
        v >= 1e3 -> String.format(Locale.US, "$%.1fK", v / 1e3)
        else -> String.format(Locale.US, "$%.0f", v)
    }
}

/** `+2.59%` / `-0.87%`. */
fun formatPercent(value: Double?, signed: Boolean = true): String {
    if (value == null || !value.isFinite()) return DASH
    return if (signed) String.format(Locale.US, "%+.2f%%", value) else String.format(Locale.US, "%.1f%%", value)
}

/** Token amounts: grouped, at most 6 significant digits below 1 and 4 decimals above. */
fun formatAmount(value: BigDecimal): String {
    if (value.signum() == 0) return "0"
    return if (value.abs() >= BigDecimal.ONE) {
        String.format(Locale.US, "%,.4f", value).trimEnd('0').trimEnd('.')
    } else {
        value.round(MathContext(6, RoundingMode.DOWN)).stripTrailingZeros().toPlainString()
    }
}

/** Age of an ISO-8601 timestamp: `45 min`, `5 h`, `3 d`, `10 mo`, `2 y`. Null if unparseable. */
fun formatAge(isoTimestamp: String?, now: Instant = Instant.now()): String? {
    val then = isoTimestamp?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    val minutes = Duration.between(then, now).toMinutes().coerceAtLeast(0)
    return when {
        minutes < 60 -> "$minutes min"
        minutes < 60 * 24 -> "${minutes / 60} h"
        minutes < 60 * 24 * 30 -> "${minutes / (60 * 24)} d"
        minutes < 60 * 24 * 365 -> "${minutes / (60 * 24 * 30)} mo"
        else -> "${minutes / (60 * 24 * 365)} y"
    }
}

/** Hours since an ISO-8601 timestamp, or null. */
fun ageHours(isoTimestamp: String?, now: Instant = Instant.now()): Long? =
    isoTimestamp?.let { runCatching { Instant.parse(it) }.getOrNull() }?.let { Duration.between(it, now).toHours() }
