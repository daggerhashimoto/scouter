package trade.scouter.app.sheet

import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verification
import trade.scouter.app.data.WorkerException
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
import trade.scouter.app.scanner.TokenExtractor

/**
 * The candidate to show without asking: the queried mint itself, or a verified `best` for a
 * ticker. Null means the user picks (or, for a mint Jupiter doesn't know, it loads directly).
 */
fun autoPick(resolve: ResolveResponse, token: Detected): Candidate? = when (token) {
    is Detected.Mint -> resolve.candidates.firstOrNull { it.mint == token.address }
    is Detected.Cashtag -> resolve.best?.takeIf { it.scouterCheck == Verification.VERIFIED }
}

/** Plain message for a failed resolve or token load. */
fun loadErrorMessage(e: Throwable): String = when ((e as? WorkerException)?.code) {
    "NOT_FOUND" -> "CoinGecko has no market data for this token yet."
    "RATE_LIMITED" -> "Too many requests. Try again in a minute."
    "BAD_REQUEST" -> "That doesn't look like a token."
    else -> "Couldn't load token data. Check your connection and retry."
}

/** Jupiter writes some symbols with a `$` (`$WIF`); show them bare. */
fun displaySymbol(symbol: String?): String? = symbol?.trim()?.removePrefix("$")?.takeIf { it.isNotEmpty() }

/**
 * The token a clipboard scout opens: the first mint, else the first `$TICKER`, else null.
 * A copied contract address is the most specific thing the user can mean.
 */
fun clipboardPick(text: CharSequence?): Detected? {
    if (text.isNullOrBlank()) return null
    val found = TokenExtractor.extract(text.take(MAX_SCOUT_TEXT))
    return found.firstOrNull { it is Detected.Mint } ?: found.firstOrNull { it is Detected.Cashtag }
}

/** Every token in copied text, in text order, capped at [ScreenTokens.MAX_TOKENS]. One opens straight away; several open the list. */
fun clipboardTokens(text: CharSequence?): List<Detected> {
    if (text.isNullOrBlank()) return emptyList()
    return TokenExtractor.extract(text.take(MAX_SCOUT_TEXT)).take(ScreenTokens.MAX_TOKENS)
}

/**
 * The candidate a token-list row shows: the queried mint itself, or a ticker's best match
 * (whatever its check, so a COPYCAT-only ticker still shows as one), else the top candidate.
 */
fun rowCandidate(resolve: ResolveResponse, token: Detected): Candidate? = when (token) {
    is Detected.Mint -> resolve.candidates.firstOrNull { it.mint == token.address }
    is Detected.Cashtag -> resolve.best ?: resolve.candidates.firstOrNull()
}

/** Search box input as a sheet query: a bare word is treated as a ticker. */
fun searchQuery(input: String): String {
    val trimmed = input.trim()
    return if (trimmed.startsWith("$") || TokenExtractor.isAddress(trimmed)) trimmed else "$$trimmed"
}

/** Cap on untrusted text (share extras, clipboard) handed to [TokenExtractor]. */
const val MAX_SCOUT_TEXT = 10_000

/** A prepared order older than this is re-fetched before signing: Jupiter orders expire within about a minute. */
const val PREPARED_FRESH_MS = 20_000L

fun needsRefresh(preparedAtMillis: Long?, nowMillis: Long): Boolean =
    preparedAtMillis == null || nowMillis - preparedAtMillis > PREPARED_FRESH_MS

/**
 * A re-fetched order can be signed without asking again only if the user still gets at least the
 * minimum they confirmed. Otherwise the confirm dialog is shown again with the new amounts.
 */
fun refreshedIsNoWorse(confirmed: trade.scouter.app.swap.SwapTicket, refreshed: trade.scouter.app.swap.SwapTicket): Boolean {
    val before = confirmed.minOutAmount ?: return false
    val after = refreshed.minOutAmount ?: return false
    return confirmed.inAmount == refreshed.inAmount && after >= before
}

/**
 * The Spotted log entry for a token the sheet just loaded, or null when it shouldn't be recorded
 * (re-opened from Spotted itself). The price is CoinGecko's ([TokenHud.priceUsd]) only, never
 * Jupiter's candidate price, so "% since spotted" compares like with like against `/v1/prices`.
 */
fun spottedSighting(mint: String, source: String, hud: TokenHud, candidate: Candidate?, nowMillis: Long): SpottedEntry? {
    if (source == SheetRequest.SOURCE_SPOTTED) return null
    return SpottedEntry(
        mint = mint,
        symbol = displaySymbol(hud.symbol ?: candidate?.symbol),
        name = hud.name ?: candidate?.name,
        imageUrl = hud.image ?: candidate?.icon,
        firstSeenMillis = nowMillis,
        firstPriceUsd = hud.priceUsd?.takeIf { it.isFinite() && it > 0.0 },
        verdict = hud.scouterCheck?.verdict,
        source = SpottedSource.fromRequestSource(source),
        lastSeenMillis = nowMillis,
    )
}
