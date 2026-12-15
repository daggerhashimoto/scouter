package trade.scouter.app.scout

import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
import trade.scouter.app.scanner.TokenExtractor
import trade.scouter.app.scanner.query
import trade.scouter.app.sheet.MAX_SCOUT_TEXT
import trade.scouter.app.sheet.withoutWebLinks

private val spacedDollar = Regex("""(?<![a-zA-Z0-9_$])\$[ \t]+(?=[a-zA-Z])""")

private val longRun = Regex("[A-Za-z0-9]{20,}")

internal data class ImageMatches(
    val tokens: List<Detected>,
    val lines: Map<String, Int>,
    val unreadableAddress: Boolean,
    val limited: Boolean,
) {
    val firstMatch: Int? get() = lines.values.firstOrNull()
}

/** ML Kit occasionally separates a dollar sign from its ticker. Never join or guess addresses. */
internal fun scanLines(lines: List<String>): ImageMatches {
    val matches = linkedMapOf<String, Detected>()
    var remaining = MAX_SCOUT_TEXT
    val positions = linkedMapOf<String, Int>()
    var unreadable = false
    var limited = false
    for ((index, line) in lines.withIndex()) {
        if (line.length > remaining) {
            limited = true
            break
        }
        remaining -= line.length + 1
        val content = withoutWebLinks(line)
        val tokens = TokenExtractor.extract(spacedDollar.replace(content) { "$" })
        // A damaged or split mint can otherwise silently disappear beside a legible ticker.
        // This heuristic only displays a warning. It never manufactures a lookup.
        if (!unreadable) {
            unreadable = longRun.findAll(content).any { match ->
                val run = match.value
                run.length <= 50 && run.any(Char::isDigit) && run.any(Char::isUpperCase) &&
                    run.any(Char::isLowerCase) && tokens.none { it is Detected.Mint && it.address == run }
            }
        }
        for (token in tokens) {
            if (token.key in matches) continue
            if (matches.size == ScreenTokens.MAX_TOKENS) {
                limited = true
                break
            }
            positions[token.key] = index
            matches[token.key] = token
        }
        if (limited) break
    }
    return ImageMatches(matches.values.toList(), positions, unreadable, limited)
}

internal fun initialSelection(tokens: List<Detected>): Set<String> =
    setOfNotNull(tokens.firstOrNull { it is Detected.Cashtag }?.key)

internal fun approvedQueries(tokens: List<Detected>, selected: Set<String>): List<String> =
    tokens.filter { it.key in selected }.map { it.query }

// Same xStocks as worker/src/canonical.ts. This list only gates a closer look at the
// screenshot. Never infer a symbol from the list, clipboard, sender, or nearby prose.
private val xStockBases = setOf("NVDA", "TSLA", "AAPL", "SPY", "MSTR", "COIN")

/** A low-resolution pass can confuse a lowercase x with y. Require both crops to agree. */
internal fun rereadXStocks(
    tokens: List<Detected>,
    read: (Detected.Cashtag, padding: Float) -> String?,
): Map<String, Detected.Cashtag> = buildMap {
    var remaining = 2 // At most four short, local OCR jobs per screenshot.
    for (token in tokens) {
        if (token !is Detected.Cashtag || !token.symbol.endsWith('y', ignoreCase = true)) continue
        val base = token.symbol.dropLast(1).uppercase()
        if (base !in xStockBases) continue
        val candidate = Detected.Cashtag(base + "x")
        if (tokens.any { it.key == candidate.key }) continue
        if (remaining-- <= 0) break
        fun confirmed(padding: Float) = read(token, padding)?.trim().equals(candidate.query, ignoreCase = true)
        if (confirmed(.15f) && confirmed(.55f)) put(token.key, candidate)
    }
}
