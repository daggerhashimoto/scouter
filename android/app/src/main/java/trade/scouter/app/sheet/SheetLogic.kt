package trade.scouter.app.sheet

import trade.scouter.app.BuildConfig
import trade.scouter.app.scanner.query
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.CheckMethod
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.SpottedEntry
import trade.scouter.app.data.SpottedSource
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verification
import trade.scouter.app.data.WalletResponse
import trade.scouter.app.data.WalletToken
import trade.scouter.app.data.WorkerException
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
import trade.scouter.app.scanner.TokenExtractor
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.SOL_MINT
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.USDC_MINT
import trade.scouter.app.swap.planMaxSwap
import trade.scouter.app.swap.spendAsset
import trade.scouter.app.ui.components.BadgeKind
import java.math.BigInteger
import java.time.Instant

/**
 * The candidate to show without asking: the queried mint itself, or a verified `best` for a
 * ticker. Null means the user picks (or, for a mint Jupiter doesn't know, it loads directly).
 */
fun autoPick(resolve: ResolveResponse, token: Detected): Candidate? = when (token) {
    is Detected.Mint -> resolve.candidates.firstOrNull { it.mint == token.address }
    is Detected.Cashtag -> if (resolve.partial) null else resolve.best?.takeIf { best ->
        best.scouterCheck == Verification.VERIFIED &&
            resolve.verifiedFor(token.symbol).singleOrNull()?.mint == best.mint
    }
}

internal fun normalizedSymbol(value: String) = value.trim().trimStart('$').uppercase()

internal fun ResolveResponse.verifiedFor(symbol: String): List<Candidate> {
    val key = normalizedSymbol(symbol)
    if (partial || key.isEmpty()) return emptyList()
    return candidates.filter { it.scouterCheck == Verification.VERIFIED && normalizedSymbol(it.symbol) == key }.distinctBy { it.mint }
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
    is Detected.Cashtag -> {
        val exact = resolve.candidates.filter { normalizedSymbol(it.symbol) == normalizedSymbol(token.symbol) }
        autoPick(resolve, token) ?: exact.singleOrNull()?.takeIf { it.scouterCheck != Verification.VERIFIED && !resolve.partial }
    }
}

/**
 * The tokens in [tokens] whose list row would carry the COPYCAT badge ([rowCandidate] then
 * [rowBadge], exactly as the sheet decides), keyed by [Detected.key], with the copycat's own
 * symbol to show (`TSLAx` for a fake TSLAx mint). Tokens [resolved] doesn't know are left out.
 */
fun copycatsOnScreen(tokens: List<Detected>, resolved: (Detected) -> ResolveResponse?): Map<String, String> =
    tokens.mapNotNull { token ->
        val candidate = resolved(token)?.let { rowCandidate(it, token) }
        if (candidate == null || rowBadge(candidate) != BadgeKind.COPYCAT_DANGER) return@mapNotNull null
        token.key to (displaySymbol(candidate.symbol) ?: queryLabel(token).removePrefix("$"))
    }.toMap()

/**
 * The mint each token's list row resolves to ([rowCandidate], exactly as the sheet decides),
 * keyed by [Detected.key]. Tokens [resolved] doesn't know, or that resolve to nothing, are left out.
 */
fun knownMints(tokens: List<Detected>, resolved: (Detected) -> ResolveResponse?): Map<String, String> =
    tokens.mapNotNull { token ->
        val mint = resolved(token)?.let { rowCandidate(it, token) }?.mint ?: return@mapNotNull null
        token.key to mint
    }.toMap()

/**
 * [items] with the later ones that resolve to an earlier one's mint dropped, in order: `$JUP` and
 * JUP's own address on one screen are one token. Different mints never merge (a fake TSLAx mint
 * stays beside the real `$TSLAx`), and an item with no known mint is always kept.
 */
fun <T> distinctByMint(items: List<T>, mintOf: (T) -> String?): List<T> {
    val seen = HashSet<String>()
    return items.filter { item -> mintOf(item)?.let(seen::add) ?: true }
}

/**
 * The token list's rows with the duplicates merged ([distinctByMint]) by their resolved
 * candidate's mint, each in the place of the first. Not [TokenRow.mint]: an unresolved or failed
 * address row has no candidate yet, so it is never merged.
 *
 * A cashtag only opens its token directly when that token is verified ([autoPick]); otherwise it
 * asks the user to pick. So an unverified cashtag merged with its own address takes the address
 * row's place, and a tap still opens that exact token.
 */
fun distinctRows(rows: List<TokenRow>): List<TokenRow> =
    distinctByMint(rows) { it.candidate?.mint }.map { row ->
        val candidate = row.candidate
        if (row.token !is Detected.Cashtag || candidate == null) return@map row
        rows.firstOrNull { it.token is Detected.Mint && it.candidate?.mint == candidate.mint } ?: row
    }

/**
 * [request] after its list merged down to the [kept] tokens. The tokens narrow to [kept], so
 * the count, the list and Back agree. When one token is left the request is a single-token one:
 * that token opens directly (or the one the user already picked stays), with no list to go back to.
 */
fun narrowedRequest(request: SheetRequest, kept: List<Detected>): SheetRequest = when {
    kept.isEmpty() || kept == request.tokens -> request
    kept.size == 1 -> (request.token ?: kept.single()).let { request.copy(token = it, tokens = listOf(it)) }
    else -> request.copy(tokens = kept)
}

/** Legacy scanner search keeps its original grammar. Standard returns only explicit matches. */
fun searchQuery(input: String): String {
    if (!BuildConfig.HAS_SCANNER) return selectedTokens(input).joinToString(" ") { it.query }
    val trimmed = input.trim()
    return if (trimmed.startsWith("$") || TokenExtractor.isAddress(trimmed)) trimmed else "$$trimmed"
}

private val bareTicker = Regex("[A-Za-z][A-Za-z0-9]{1,11}")

// A shared link is a reference to the post, not the post body. Never look up its path or query.
// Keep the hostname flat. A repeated group per subdomain can exhaust the stack on pasted text.
private val webLink = Regex(
    """(?i)(?<![a-z0-9.@-])(?:[a-z][a-z0-9+.-]*://\S+|www\.\S+|[a-z0-9][a-z0-9.-]*\.[a-z]{2,}(?::\d+)?(?:[/?#]\S*|(?=\s|$)))""",
)
private val addressFragment = Regex("""[a-zA-Z0-9]{20,}|[a-zA-Z0-9]{4,}(?:…|\.{2,3})[a-zA-Z0-9]{3,}""")

internal fun withoutWebLinks(text: String): String = webLink.replace(text, " ")

/** Only this classification crosses the activity boundary for a failed share. */
enum class InputIssue(val title: String, val detail: String) {
    LINK("Only the link came through", "Choose a screenshot of the post or enter its ticker here."),
    ADDRESS("Check the full address", "Copy the complete Solana mint. Shortened or broken addresses can’t be checked."),
    TOO_LONG("Too much text", "Select just the token or a shorter part of the post."),
    TEXT("No ticker or mint found", "Enter one ticker, a full Solana address, or text with a cashtag like \$WIF."),
}

internal fun inputIssue(text: CharSequence?): InputIssue = when {
    text == null -> InputIssue.TEXT
    text.length > MAX_SCOUT_TEXT -> InputIssue.TOO_LONG
    webLink.containsMatchIn(text) -> InputIssue.LINK
    addressFragment.containsMatchIn(text) -> InputIssue.ADDRESS
    else -> InputIssue.TEXT
}

/** Accept a bare symbol only as the entire input of a deliberate action. */
internal fun selectedTokens(raw: CharSequence?): List<Detected> {
    if (raw == null || raw.length > MAX_SCOUT_TEXT) return emptyList()
    val text = raw.toString().trim()
    val query = if (bareTicker.matches(text)) "$" + text else withoutWebLinks(text)
    return TokenExtractor.extract(query).take(ScreenTokens.MAX_TOKENS)
}

/** Cap on untrusted text (share extras, clipboard) handed to [TokenExtractor]. */
const val MAX_SCOUT_TEXT = 10_000

/** A prepared order older than this is re-fetched before signing: Jupiter orders expire within about a minute. */
const val PREPARED_FRESH_MS = 20_000L

fun needsRefresh(preparedAtMillis: Long?, nowMillis: Long): Boolean =
    preparedAtMillis == null || nowMillis - preparedAtMillis !in 0..PREPARED_FRESH_MS

/**
 * A re-fetched order can be signed without asking again only if the user still gets at least the
 * minimum they confirmed. Otherwise the confirm dialog is shown again with the new amounts.
 */
fun refreshedIsNoWorse(confirmed: trade.scouter.app.swap.SwapTicket, refreshed: trade.scouter.app.swap.SwapTicket): Boolean {
    val before = confirmed.minOutAmount ?: return false
    val after = refreshed.minOutAmount ?: return false
    if (!BuildConfig.HAS_SCANNER) {
        if (confirmed.pausedForImpact || refreshed.pausedForImpact) return false
        val prior = confirmed.impactLevel
        val next = refreshed.impactLevel
        if (prior != ImpactLevel.UNKNOWN && next == ImpactLevel.UNKNOWN) return false
        if (next >= ImpactLevel.HIGH && (next > prior || confirmed.order.priceImpact != refreshed.order.priceImpact)) return false
    }
    val previous = spotCheck(confirmed.order.fairPrice)
    val current = spotCheck(refreshed.order.fairPrice)
    if ((previous.available && !current.available) || (!previous.warning && current.warning)) return false
    if (confirmed.token != refreshed.token || confirmed.side != refreshed.side || confirmed.practice || refreshed.practice) return false
    return confirmed.input == refreshed.input && confirmed.output == refreshed.output &&
        confirmed.preparedFor == refreshed.preparedFor && confirmed.inAmount != null &&
        confirmed.inAmount == refreshed.inAmount && after >= before
}

/**
 * The Spotted log entry for a token the sheet just loaded, or null when it shouldn't be recorded
 * (re-opened from Spotted itself). The price is CoinGecko's ([TokenHud.priceUsd]) only, never
 * Jupiter's candidate price, so "% since spotted" compares like with like against `/v1/prices`.
 */
fun spottedSighting(
    mint: String, source: String, hud: TokenHud, candidate: Candidate?, nowMillis: Long, verificationFailed: Boolean = false,
): SpottedEntry? {
    if (source == SheetRequest.SOURCE_SPOTTED || source == SheetRequest.SOURCE_SANDBOX_HISTORY) return null
    return SpottedEntry(
        mint = mint,
        symbol = displaySymbol(hud.symbol ?: candidate?.symbol),
        name = hud.name ?: candidate?.name,
        imageUrl = hud.image ?: candidate?.icon,
        firstSeenMillis = nowMillis,
        firstPriceUsd = hud.priceUsd?.takeIf { !hud.stale && it.isFinite() && it > 0.0 },
        verdict = hud.scouterCheck?.verdict,
        firstIdentity = candidate?.takeIf { it.mint == mint && !verificationFailed }?.scouterCheck,
        firstChecksComplete = !verificationFailed && !hud.stale && !hud.poolUnavailable && hud.scouterCheck != null &&
            hud.liquidityUsd != null && hud.holders?.top10Pct != null &&
            (hud.isTrusted || (hud.mintAuthority != null && hud.freezeAuthority != null && hud.isVerified != null)),
        source = SpottedSource.fromRequestSource(source),
        method = if (BuildConfig.HAS_SCANNER) null else when (source) {
            SheetRequest.SOURCE_SCREENSHOT -> CheckMethod.SCREENSHOT
            SheetRequest.SOURCE_SELECTION -> CheckMethod.SELECTION
            SheetRequest.SOURCE_SHARE -> CheckMethod.SHARED_TEXT
            SheetRequest.SOURCE_CLIPBOARD -> CheckMethod.QUICK
            SheetRequest.SOURCE_SEARCH -> CheckMethod.SEARCH
            else -> null
        },
        lastSeenMillis = nowMillis,
    )
}

// --- "Your bag": the connected wallet's balances for the viewed token and both pay assets ---

/**
 * One `/v1/wallet` answer for [wallet], fetched for the viewed [mint] plus SOL and USDC.
 * [holdings] has only what the wallet holds; a mint that is absent is not held, or unknown when
 * the scan was truncated. Either way it shows no row and no MAX.
 */
data class WalletBag(
    val wallet: String,
    val mint: String,
    val holdings: Map<String, WalletToken>,
    val stale: Boolean = false,
    /** When CoinGecko last updated these balances; null if not given or unparseable. */
    val asOfMillis: Long? = null,
    val truncated: Boolean = false,
    /** Start of this snapshot's 30 s app cache window, shared across sheets. */
    val fetchedAtMillis: Long? = null,
) {
    /** The viewed token's holding, or null when not held (or not known to be held). */
    val token: WalletToken? get() = held(mint)

    /** A held balance in UI units, or null when it is unknown or 0. */
    fun amountOf(mint: String): Double? = held(mint)?.amount

    private fun held(mint: String) = holdings[mint]?.takeIf { (it.amount ?: 0.0) > 0.0 }
}

/** The mints one `/v1/wallet` call asks for: the viewed token, then SOL and USDC (deduplicated). */
fun bagMints(mint: String): List<String> = listOf(mint, SOL_MINT, USDC_MINT).distinct()

/** The bag in a wallet answer, or null when the Worker can't tell (`available: false`, i.e. public mode). */
fun walletBag(wallet: String, mint: String, response: WalletResponse): WalletBag? {
    if (!response.available) return null
    val asOf = response.asOf?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
    return WalletBag(
        wallet, mint, response.tokens.filter { it.mint.isNotEmpty() }.associateBy { it.mint },
        response.stale, asOf, truncated = response.truncated,
    )
}

/**
 * The bag the sheet may show for the viewed [mint]: none without a connected [wallet], and none
 * that belongs to another wallet or token. No bag means no "Your bag" row and no MAX chip.
 */
fun visibleBag(wallet: String?, mint: String?, bag: WalletBag?): WalletBag? =
    bag?.takeIf { wallet != null && it.wallet == wallet && it.mint == mint }

/**
 * After a real swap at [swappedAtMillis], only a bag CoinGecko updated since then is current: the
 * Worker caches each wallet for 30 s, so the first answers still hold the pre-swap balances.
 */
fun bagIsCurrent(bag: WalletBag, swappedAtMillis: Long?): Boolean =
    swappedAtMillis == null || (bag.asOfMillis != null && bag.asOfMillis >= swappedAtMillis)

/**
 * The MAX amount for the current form, in base units of the asset it spends; null hides the chip.
 * Needs a connected [wallet] and its [bag] for this token (see [visibleBag]).
 */
fun maxSpend(
    wallet: String?,
    bag: WalletBag?,
    side: Side,
    token: Asset,
    pay: QuoteAsset,
): BigInteger? {
    val visible = visibleBag(wallet, token.mint, bag)?.takeUnless { it.stale } ?: return null
    val leg = planMaxSwap(side, token, pay, visible.amountOf(spendAsset(side, token, pay).mint))
    return leg?.amount
}
