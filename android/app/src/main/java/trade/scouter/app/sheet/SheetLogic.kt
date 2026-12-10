package trade.scouter.app.sheet

import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.Verification
import trade.scouter.app.data.WorkerException
import trade.scouter.app.scanner.Detected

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
