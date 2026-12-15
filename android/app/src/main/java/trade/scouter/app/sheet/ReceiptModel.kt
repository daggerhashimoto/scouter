package trade.scouter.app.sheet

import trade.scouter.app.BuildConfig
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.toUiAmount
import trade.scouter.app.ui.components.BadgeKind
import trade.scouter.app.ui.components.HudPriceParts
import trade.scouter.app.ui.components.hudPriceParts
import trade.scouter.app.ui.components.shortAddress
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// The pure half of the share image: what it shows and how text fits. No android.graphics here,
// so the decisions are unit-tested on the JVM; ReceiptArt and the two compositions only draw.

/** The two share-image compositions. [HERO] is the default; [TICKET] is picked in the Lab (debug builds). */
enum class ReceiptStyle { HERO, TICKET }

/**
 * What the sheet had loaded for the scouted token when the fill landed, for the share image.
 * Every field is optional: the image draws what it has and lays out without the rest.
 */
data class ReceiptSnapshot(
    /** The [SwapReceipt.id] this was taken for: a snapshot never decorates another receipt. */
    val receiptId: String,
    val name: String? = null,
    val logoUrl: String? = null,
    /** Scouter's check at fill time; null when it was never known. */
    val badge: BadgeKind? = null,
    /** The one-line reason under a COPYCAT, DANGER or CAUTION badge. */
    val warning: String? = null,
    /** Last closes of the loaded OHLCV, oldest first, at most [RECEIPT_CHART_POINTS]. */
    val closes: List<Double> = emptyList(),
    /** `1h`, `15m`…: the candles' timeframe; null without closes. */
    val timeframe: String? = null,
)

const val RECEIPT_CHART_POINTS = 48

/** Fewer closes than this draw no chart: a handful of points reads as noise, not a trend. */
const val RECEIPT_CHART_MIN_POINTS = 8

/** The badge as the sheet shows it, xSTOCK included (it is a tag beside VERIFIED there). */
fun receiptBadge(intel: IntelState): BadgeKind? = if (showsXStockTag(intel)) BadgeKind.XSTOCK else statusBadge(intel)

/**
 * The snapshot for [receipt] from what [intel] has loaded. Only when the sheet still shows the
 * receipt's token: anything else would put another token's logo or verdict on the image.
 */
fun receiptSnapshot(intel: IntelState, receipt: SwapReceipt): ReceiptSnapshot {
    if (intel.mint == null || intel.mint != receipt.token.mint) return ReceiptSnapshot(receipt.id)
    val hud = intel.hud
    val closes = hud?.candleList.orEmpty().map { it.close }.filter { it.isFinite() && it > 0.0 }.takeLast(RECEIPT_CHART_POINTS)
    return ReceiptSnapshot(
        receiptId = receipt.id,
        name = (hud?.name ?: intel.selected?.name)?.trim()?.takeIf { it.isNotEmpty() },
        logoUrl = (hud?.image ?: intel.selected?.icon)?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
        badge = receiptBadge(intel),
        warning = reasonLine(intel),
        closes = closes,
        // The candles' own timeframe: a timeframe switch updates intel.timeframe before they reload.
        timeframe = if (closes.isEmpty()) null else hud?.timeframe ?: intel.timeframe,
    )
}

/** The closes to chart, or null to lay out without a chart. */
fun receiptChart(snapshot: ReceiptSnapshot?): List<Double>? =
    snapshot?.closes?.takeIf { it.size >= RECEIPT_CHART_MIN_POINTS }

/** A COPYCAT or DANGER verdict, which the image must never let look endorsed. */
fun BadgeKind.isAlarm(): Boolean = this == BadgeKind.COPYCAT || this == BadgeKind.COPYCAT_DANGER || this == BadgeKind.DANGER || this == BadgeKind.CAUTION

/** Every string the image draws, decided once for both compositions. */
data class ReceiptCopy(
    val paper: Boolean,
    /** A buy (true) or a sell: told apart by shape and words, never by a new colour. */
    val buy: Boolean,
    /** The direction chip: `BOUGHT`, `SOLD`, `PAPER BUY`, `PAPER SELL`. */
    val direction: String,
    /** The chart marker's tag: `Bought here`, `Sold here`, `Paper buy here`, `Paper sell here`. */
    val markerLabel: String,
    /** `Bought`, `Sold`, `Paper buy`, `Paper sell`. */
    val verb: String,
    /** `$BONK`. */
    val symbol: String,
    /** The scouted token's amount, the hero: `538,560.94`. */
    val amount: String,
    /** Its unit: `BONK`. */
    val unit: String,
    /** The other leg and its dollar value: `0.007142 SOL · $1.00`; "for …" on a buy, "→ …" (the proceeds) on a sell. */
    val counter: String,
    val price: HudPriceParts,
    val route: String,
    val time: String,
    /** Short transaction signature; null for a paper fill. */
    val tx: String?,
    /** The status banner: `PAPER FILL · SIMULATED` or `SWAPPED ON SOLANA`. */
    val status: String,
)

const val SIMULATED_TAG = "SIMULATED"
internal const val PRACTICE_COMPLETE = "Practice complete · no funds moved"

fun receiptCopy(receipt: SwapReceipt): ReceiptCopy {
    val buy = receipt.side == Side.BUY
    val prefix = if (BuildConfig.HAS_SCANNER) "Paper" else "Practice"
    val tokenLeg = if (buy) receipt.outAmount to receipt.output else receipt.inAmount to receipt.input
    val otherLeg = if (buy) receipt.inAmount to receipt.input else receipt.outAmount to receipt.output
    val other = otherLeg.first.toBigIntegerOrNull()?.let { formatShortAmount(it.toUiAmount(otherLeg.second.decimals)) } ?: "—"
    val usd = receipt.usdValue?.takeIf { it.isFinite() && it > 0.0 }?.let(::formatBagUsd)
    return ReceiptCopy(
        paper = receipt.paper,
        buy = buy,
        direction = when {
            receipt.paper -> if (buy) "${prefix.uppercase()} BUY" else "${prefix.uppercase()} SELL"
            else -> if (buy) "BOUGHT" else "SOLD"
        },
        markerLabel = when {
            receipt.paper -> if (buy) "$prefix buy here" else "$prefix sell here"
            else -> if (buy) "Bought here" else "Sold here"
        },
        verb = when {
            receipt.paper -> if (buy) "$prefix buy" else "$prefix sell"
            else -> if (buy) "Bought" else "Sold"
        },
        symbol = "\$${receipt.token.symbol}",
        amount = tokenLeg.first.toBigIntegerOrNull()?.let { heroAmount(it.toUiAmount(tokenLeg.second.decimals)) } ?: "—",
        unit = tokenLeg.second.symbol,
        counter = listOfNotNull("$other ${otherLeg.second.symbol}", usd).joinToString(" · "),
        price = hudPriceParts(receipt.fillPriceUsd),
        route = "Jupiter",
        time = receiptTime(receipt.timeMillis),
        tx = if (receipt.paper) null else receipt.signature?.shortAddress(),
        status = when {
            !receipt.paper -> "SWAPPED ON SOLANA"
            BuildConfig.HAS_SCANNER -> "PAPER FILL · $SIMULATED_TAG"
            else -> "PRACTICE · $SIMULATED_TAG"
        },
    )
}

/** UTC: unambiguous for whoever sees the shared image, and it doesn't reveal the sharer's region. */
fun receiptTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(millis)) + " UTC"

/**
 * The hero amount, as short as it can be without overstating (rounded down): whole from a
 * million (`123,456,789`), cents-like from a thousand (`538,560.94`), four decimals from 1
 * (`2.557`), six significant digits below (`0.000123`).
 */
fun heroAmount(value: BigDecimal): String {
    if (value.signum() == 0) return "0"
    val v = value.abs()
    val decimals = when {
        v >= BigDecimal(1_000_000) -> 0
        v >= BigDecimal(1_000) -> 2
        v >= BigDecimal.ONE -> 4
        else -> return v.round(MathContext(6, RoundingMode.DOWN)).stripTrailingZeros().toPlainString()
    }
    val text = String.format(Locale.US, "%,.${decimals}f", v.setScale(decimals, RoundingMode.DOWN))
    return if (decimals == 0) text else text.trimEnd('0').trimEnd('.')
}

// --- Text fitting. Canvas text never shrinks by itself: every run is measured and fitted. ---

/**
 * The size that fits a run measuring [widthAtSize] px at [size] into [available] px: text width
 * scales linearly with size, so one measurement is enough. Never above [size], never below [min];
 * a run that still overflows at [min] needs [ellipsize].
 */
fun fitTextSize(size: Float, widthAtSize: Float, available: Float, min: Float): Float {
    if (widthAtSize <= available || widthAtSize <= 0f) return size
    return (size * available / widthAtSize).coerceIn(min, size)
}

/** [text] cut to fit [available] px by [measure], with an ellipsis; whole when it fits. */
fun ellipsize(text: String, available: Float, measure: (String) -> Float): String {
    if (measure(text) <= available) return text
    var lo = 0
    var hi = text.length
    while (lo < hi) {
        val mid = (lo + hi + 1) / 2
        if (measure(text.take(mid).trimEnd() + "…") <= available) lo = mid else hi = mid - 1
    }
    return if (lo == 0) "…" else text.take(lo).trimEnd() + "…"
}

/** Width of a subscript-zero price at a lead size, with the zero count at [SUBSCRIPT_SCALE] of it. */
fun priceWidth(parts: HudPriceParts, measure: (String, Float) -> Float, size: Float): Float =
    if (parts.zeros == 0) {
        measure(parts.lead, size)
    } else {
        measure(parts.lead, size) + measure(parts.zeros.toString(), size * SUBSCRIPT_SCALE) + measure(parts.digits, size)
    }

/** The zero count's size relative to the price, and its drop below the baseline (as in the HUD). */
const val SUBSCRIPT_SCALE = 0.58f
const val SUBSCRIPT_DROP = 0.16f
