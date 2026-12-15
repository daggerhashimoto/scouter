package trade.scouter.app.sheet

import android.app.Application
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.solanamobile.seekerconnect.SeekerConnectException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.BuildConfig
import trade.scouter.app.ScouterApp
import trade.scouter.app.alerts.PriceAlertJobService
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.TokenHud
import trade.scouter.app.data.Verification
import trade.scouter.app.data.WorkerException
import trade.scouter.app.data.priceBatches
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.TokenExtractor
import trade.scouter.app.scanner.query
import trade.scouter.app.swap.Asset
import trade.scouter.app.swap.PaperExecutor
import trade.scouter.app.swap.QuoteAsset
import trade.scouter.app.swap.SeedVaultExecutor
import trade.scouter.app.swap.Side
import trade.scouter.app.swap.SubmissionInterrupted
import trade.scouter.app.swap.SwapErrors
import trade.scouter.app.swap.SwapExecutor
import trade.scouter.app.swap.SwapFailure
import trade.scouter.app.swap.SwapProblem
import trade.scouter.app.swap.SwapReceipt
import trade.scouter.app.swap.SwapTicket
import trade.scouter.app.swap.TransactionSigner
import trade.scouter.app.swap.legUsdEstimate
import trade.scouter.app.swap.parseUsd
import trade.scouter.app.swap.planMaxSwap
import trade.scouter.app.swap.planSwap
import trade.scouter.app.swap.spendAsset
import trade.scouter.app.wallet.WalletMessage
import trade.scouter.app.wallet.logWalletFailure
import trade.scouter.app.wallet.walletMessage
import java.math.BigDecimal

/** Intel half of the sheet: resolve → pick → token HUD. */
data class IntelState(
    val resolving: Boolean = false,
    val resolve: ResolveResponse? = null,
    /** Ambiguous ticker: the user picks from [resolve]'s candidates. */
    val picking: Boolean = false,
    val selected: Candidate? = null,
    val mint: String? = null,
    val hud: TokenHud? = null,
    val loading: Boolean = false,
    val timeframe: String = DEFAULT_TIMEFRAME,
    val error: String? = null,
    val verificationFailed: Boolean = false,
) {
    val isCopycat: Boolean get() = selected?.scouterCheck == Verification.COPYCAT

    /** The scouted token as a swap side; null until symbol and decimals are known. */
    val asset: Asset?
        get() {
            val mint = mint ?: return null
            val symbol = displaySymbol(hud?.symbol ?: selected?.symbol) ?: return null
            val decimals = hud?.decimals ?: selected?.decimals ?: return null
            if (decimals !in 0..255) return null
            return Asset(mint, symbol, decimals)
        }

    val priceUsd: Double? get() = if (hud != null) hud.priceUsd?.takeUnless { hud.stale } else selected?.priceUsd
}

data class SwapUiState(
    val side: Side = Side.BUY,
    val quoteAsset: QuoteAsset = QuoteAsset.SOL,
    val usd: BigDecimal? = null,
    val customText: String = "",
    val quotePrices: Map<String, Double?> = emptyMap(),
    val quoting: Boolean = false,
    val ticket: SwapTicket? = null,
    val problem: SwapProblem? = null,
    /** Outcome of a failed wallet call: "Cancelled in wallet." (neutral) or a wallet error. Keeps the quote. */
    val walletNote: WalletMessage? = null,
    /** Hint when a quote can't be built at all (missing price or decimals). */
    val unavailable: String? = null,
    /** A Seed Vault order prepared with the wallet as taker, awaiting the user's confirm. */
    val confirming: SwapTicket? = null,
    val filling: Boolean = false,
    val receipt: SwapReceipt? = null,
    /** What the sheet had loaded for [receipt]'s token when it landed: logo, verdict, closes, for the share image. */
    val receiptSnapshot: ReceiptSnapshot? = null,
    /** MAX: spend the whole wallet balance of the input asset (less a SOL reserve) instead of [usd]. */
    val max: Boolean = false,
) {
    val busy: Boolean get() = filling || confirming != null
    val actionableTicket: SwapTicket?
        get() = ticket?.takeUnless { busy || quoting || receipt != null || it.pausedForImpact }

    /** Typing immediately retires the previous order, even before submitting the new value. */
    fun editingAmount(text: String) = if (busy || receipt != null) this else copy(
        usd = null, max = false, customText = text, ticket = null, quoting = false,
        problem = null, walletNote = null, unavailable = null,
    )
}

class SheetViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScouterApp
    private val api = app.api
    private val seekerConnect = app.seekerConnect

    private val _intel = MutableStateFlow(IntelState())
    val intel: StateFlow<IntelState> = _intel.asStateFlow()

    private val _swap = MutableStateFlow(SwapUiState())
    val swap: StateFlow<SwapUiState> = _swap.asStateFlow()

    /** Connected wallet address; null means only Paper fill is offered. */
    val walletAddress: StateFlow<String?> = seekerConnect.authorization
        .map { it?.accounts?.firstOrNull()?.address }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Primary `.skr` domain for [walletAddress] when already resolved; never blocks the sheet. */
    val walletSkrDomain: StateFlow<String?> =
        combine(walletAddress, app.settings.walletAddress, app.settings.walletSkrDomain) { live, saved, skr ->
            if (live != null && live == saved) skr else null
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Whether a ±10% CoinGecko price alert is active for the currently displayed token. */
    val watchingAlert: StateFlow<Boolean> =
        combine(app.alerts.alerts, _intel.map { it.mint }.distinctUntilChanged()) { alerts, mint ->
            mint != null && alerts.any { it.mint == mint }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private var started = false
    private var practice = false
    private var accountGeneration = 0L
    private var lastToken: Detected? = null
    private var intelJob: Job? = null
    private var quoteJob: Job? = null
    private var hudLoadedAt = 0L
    private val prices = QuotePrices(
        viewModelScope, SystemClock::elapsedRealtime, api::prices,
        publish = { values -> _swap.update { it.copy(quotePrices = values) } },
        onError = { LabLog.error("Sheet prices", it) },
    )

    /** Mints already logged to Spotted by this sheet. Main thread only. */
    private val recordedMints = mutableSetOf<String>()

    /** For the one "Wallet bag ready" timing line. */
    private val openedAt = SystemClock.elapsedRealtime()

    init {
        // The sheet can open from the share sheet without MainActivity ever running.
        viewModelScope.launch { runCatching { seekerConnect.restore() } }
        viewModelScope.launch { runCatching { app.alerts.load() } }
    }

    /** What the sheet shows; starts from the intent and changes after a clipboard read or a search. */
    private val _request = MutableStateFlow(SheetRequest(null, SheetRequest.SOURCE_SEARCH))
    val request: StateFlow<SheetRequest> = _request.asStateFlow()

    /** Display only: false = the compact HUD card, true = the full trade sheet. */
    private val _expanded = MutableStateFlow(false)
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()
    private var presented = false

    /** Several tokens found: one row each, resolved progressively. */
    private val _list = MutableStateFlow(TokenListState())
    val list: StateFlow<TokenListState> = _list.asStateFlow()
    private var listJob: Job? = null
    private var comparisonJob: Job? = null
    private var previousList: SheetRequest? = null
    private var comparisonAt = 0L

    /** Last bag loaded; the UI reads [bag], which drops it when it isn't this wallet's or this token's. */
    private val _bag = MutableStateFlow<WalletBag?>(null)

    /** "Your bag" for the token on screen: null without a wallet, in public mode, on errors, or while loading. */
    val bag: StateFlow<WalletBag?> = combine(walletAddress, _intel, _bag) { wallet, intel, bag -> visibleBag(wallet, intel.mint, bag) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val bagReload = MutableStateFlow(0)

    init {
        // Ownership is a separate, optional decoration. Never wait on it for the generic pair.
        viewModelScope.launch {
            combine(walletAddress, _list.map { it.comparison }.distinctUntilChanged(), _request) { wallet, pair, req ->
                wallet to pair.takeIf { req.listing }
            }.distinctUntilChanged().collectLatest { (wallet, pair) ->
                _list.update { it.copy(holding = null) }
                if (wallet == null || pair == null) return@collectLatest
                val snapshot = try {
                    app.walletBags.bag(wallet, pair.verified.mint, listOf(pair.supplied.mint))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } ?: return@collectLatest
                while (wallet == walletAddress.value && _list.value.comparison == pair &&
                    _request.value.listing && app.resolves.isCurrent(pair) && !app.walletBags.needsRefresh(snapshot)
                ) {
                    val note = holdingNote(pair, wallet, snapshot, System.currentTimeMillis(), app.walletBags.swappedAtMillis) ?: break
                    _list.update { it.copy(holding = note) }
                    delay(1_000)
                }
                _list.update { it.copy(holding = null) }
            }
        }
        // Ask for the whole wallet as soon as the address is known, while the token still resolves.
        viewModelScope.launch { walletAddress.filterNotNull().first().let(app.walletBags::prefetch) }
        viewModelScope.launch {
            walletAddress.drop(1).collect {
                accountGeneration++
                if (!practice && _swap.value.receipt == null && _swap.value.problem != SwapProblem.UNKNOWN_RESULT) {
                    quoteJob?.cancel()
                    _swap.update { form ->
                        form.copy(
                            ticket = null, confirming = null, max = false, quoting = false,
                            problem = if (form.ticket != null || form.confirming != null || form.quoting) SwapProblem.CHECK_WALLET else form.problem,
                        )
                    }
                }
            }
        }
        // Beside the token load, never in front of it: keyed on (wallet, mint), so it also starts
        // when restore() brings the wallet back after the token is already showing.
        viewModelScope.launch {
            combine(walletAddress, _intel.map { it.mint }.distinctUntilChanged(), bagReload) { wallet, mint, _ -> wallet to mint }
                .collectLatest { (wallet, mint) ->
                    _bag.value = null
                    if (wallet != null && mint != null) loadBag(wallet, mint)
                }
        }
        // Smart default: once the wallet's balances (or prices, or the amount) are known, pay with
        // what can actually cover the trade. Never over the user's own pick.
        viewModelScope.launch {
            combine(walletAddress, bag, _swap.map { it.usd to it.quotePrices }.distinctUntilChanged()) { _, _, _ -> }
                .collect { applyDefaultPay() }
        }
    }

    /** Sets the first presentation once; a recreated activity keeps the current one. */
    fun present(hud: Boolean) {
        if (presented) return
        presented = true
        _expanded.value = !hud
    }

    /** HUD → trade sheet ("Swipe to Trade" or a tap on the card). Never signs anything. */
    fun expand() {
        _expanded.value = true
        refreshBalanceIfNeeded()
        if (_intel.value.mint != null) prices.prefetch()
    }

    /** Starts once per ViewModel; a recreated activity keeps the loaded state. */
    fun start(request: SheetRequest) {
        if (started) return
        started = true
        practice = request.practice
        _request.value = request
        request.token?.let(::open)
        if (request.listing) loadList(request.tokens)
    }

    /**
     * Clipboard mode: called once, with the clipboard text, after the window gets focus.
     * The text is only parsed for tokens and never kept or logged.
     */
    fun onClipboard(text: CharSequence?) {
        if (!_request.value.readClipboard) return
        val tokens = if (BuildConfig.HAS_SCANNER) clipboardTokens(text) else selectedTokens(text)
        LabLog.log("Clipboard scout: ${if (tokens.isEmpty()) "nothing found" else "${tokens.size} token(s)"}")
        val next = SheetRequest.of(tokens, _request.value.source).copy(
            issue = if (!BuildConfig.HAS_SCANNER && tokens.isEmpty()) inputIssue(text) else null,
        )
        _request.value = next
        next.token?.let(::open)
        if (next.listing) loadList(next.tokens)
    }

    /** A row of the token list was tapped: show that token's details. */
    fun pickFromList(token: Detected) {
        if (_swap.value.busy || !_request.value.listing) return
        val comparison = _list.value.comparison
        if (comparison != null) {
            if (expireComparisonIfNeeded()) return
            val candidate = comparison.candidates.firstOrNull { it.mint == token.key } ?: return
            _request.update { it.copy(token = token) }
            lastToken = token
            intelJob?.cancel()
            quoteJob?.cancel()
            _intel.value = IntelState()
            _swap.update(::freshSwap)
            val market = _list.value.markets[candidate.mint]
            if (market != null && !market.stale && SystemClock.elapsedRealtime() - comparisonAt in 0 until PRICE_TTL_MS) {
                hudLoadedAt = comparisonAt
                _intel.value = IntelState(selected = candidate, mint = candidate.mint, hud = market, timeframe = market.timeframe ?: DEFAULT_TIMEFRAME)
            } else {
                intelJob = viewModelScope.launch { loadToken(candidate.mint, candidate) }
            }
            return
        }
        if (_list.value.rows.none { it.token == token && !it.resolving } || token !in _request.value.tokens) return
        _request.update { it.copy(token = token) }
        open(token)
    }

    /** Back from a token's details to the list it came from. */
    fun backToList() {
        if (_swap.value.busy || _request.value.tokens.size < 2) return
        intelJob?.cancel()
        quoteJob?.cancel()
        if (_request.value.listing) {
            val prior = previousList ?: return
            comparisonJob?.cancel()
            previousList = null
            _request.value = prior
            loadList(prior.tokens)
            return
        }
        expireComparisonIfNeeded()
        _request.update { it.copy(token = null) }
        _intel.value = IntelState()
        _swap.update(::freshSwap)
        _expanded.value = false
    }

    /**
     * Fills every row: verdicts the pill already looked up show at once, the rest come from one
     * `/v1/resolve/batch` call (the shared [ScouterApp.resolves] cache). Then batches their CoinGecko prices.
     * Rows that resolve to the same mint merge as they land ([showRows]).
     */
    private fun loadList(tokens: List<Detected>) {
        listJob?.cancel()
        val resolves = app.resolves
        fun row(token: Detected, resolve: ResolveResponse) =
            TokenRow(token, rowCandidate(resolve, token), resolving = false, failed = resolve.partial, clonesFiltered = resolve.clonesFiltered)
        _list.value = TokenListState()
        showRows(tokens.map { t -> resolves.cached(t)?.let { row(t, it) } ?: TokenRow(t) })
        if (!_request.value.listing) return // merged down to one token, which opened directly
        listJob = viewModelScope.launch {
            val pending = _list.value.rows.filter { it.resolving }.map { it.token }
            if (pending.isNotEmpty()) {
                val found = resolves.resolve(pending)
                ensureActive()
                showRows(_list.value.rows.map { r ->
                    (resolves.cached(r.token) ?: found[r.token.key])?.let { row(r.token, it) }
                        ?: r.copy(resolving = false, failed = true)
                })
                if (_request.value.tokens.size < 2) return@launch // one token left: no list to price
            }
            val pair = comparisonForRows(_list.value.rows)
            if (pair != null && _request.value.listing) {
                showComparison(pair)
                return@launch
            }
            val mints = _list.value.rows.mapNotNull { it.mint }
            for (batch in priceBatches(mints)) {
                try {
                    val response = api.prices(batch)
                    ensureActive()
                    val prices = response.prices
                    _list.update { s ->
                        s.copy(rows = s.rows.map { row -> prices[row.mint]?.let { row.copy(priceUsd = it.usd, change24h = it.change24h) } ?: row }, pricesLoaded = true, delayed = s.delayed || response.stale)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    LabLog.error("List prices", e)
                    _list.update { it.copy(delayed = true) }
                }
            }
            _list.update { it.copy(pricesLoaded = true) }
        }
    }

    private fun expireComparisonIfNeeded(): Boolean {
        val pair = _list.value.comparison ?: return false
        if (app.resolves.isCurrent(pair) && !_list.value.comparisonExpired) return false
        _list.update { it.copy(comparisonExpired = true, holding = null) }
        return true
    }

    private fun showComparison(pair: MintComparison) {
        val request = _request.value
        if (!request.listing && request.tokens.size > 1) previousList = request.copy(token = null)
        comparisonJob?.cancel()
        _expanded.value = false
        _intel.value = IntelState()
        _swap.update(::freshSwap)
        _list.value = TokenListState(comparison = pair, nested = previousList != null)
        _request.value = request.copy(token = null, tokens = pair.candidates.map { Detected.Mint(it.mint) })
        comparisonAt = SystemClock.elapsedRealtime()
        comparisonJob = viewModelScope.launch {
            launch {
                while (_list.value.comparison == pair) {
                    delay(10_000)
                    if (expireComparisonIfNeeded()) break
                }
            }
            for (candidate in pair.candidates) launch {
                val market = try {
                    api.token(candidate.mint, DEFAULT_TIMEFRAME).takeIf { it.mint == candidate.mint }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                ensureActive()
                if (_list.value.comparison != pair) return@launch
                _list.update { it.copy(markets = it.markets + (candidate.mint to market)) }
                if (market != null) recordSpotted(candidate.mint, market, candidate)
            }
        }
    }

    /**
     * Shows [rows] with the ones for the same mint merged ([distinctRows]) and narrows the request
     * to the tokens kept ([narrowedRequest]). If that leaves one token while the list is showing, it
     * opens like a single token. A token the user already picked is never reopened (that would reset its form).
     */
    private fun showRows(rows: List<TokenRow>) {
        val kept = distinctRows(rows)
        _list.update { it.copy(rows = kept) }
        val before = _request.value
        val after = narrowedRequest(before, kept.map { it.token })
        if (after == before) return
        _request.value = after
        if (before.listing && !after.listing) after.token?.let(::open)
    }

    /** The sheet's own search box (clipboard mode with nothing found). */
    fun search(input: String) {
        if (_swap.value.busy) return
        val matches = if (BuildConfig.HAS_SCANNER) {
            TokenExtractor.extract(searchQuery(input)).take(1)
        } else selectedTokens(input)
        if (matches.isEmpty()) return
        listJob?.cancel()
        comparisonJob?.cancel()
        _list.value = TokenListState()
        previousList = null
        val next = _request.value.searching(matches.first())
        if (matches.size == 1) {
            _request.value = next
            open(matches.first())
        } else {
            intelJob?.cancel()
            quoteJob?.cancel()
            _swap.update(::freshSwap)
            _intel.value = IntelState()
            _request.value = SheetRequest.of(matches, next.source)
            _expanded.value = false
            loadList(matches)
        }
    }

    /** Resolves [token] from scratch, e.g. "See the verified token" from a copycat. */
    private fun open(token: Detected) {
        if (_swap.value.busy) return
        lastToken = token
        intelJob?.cancel()
        quoteJob?.cancel()
        _intel.value = IntelState(resolving = true)
        _swap.update(::freshSwap)
        intelJob = viewModelScope.launch {
            val resolve = try {
                app.resolves.resolve(listOf(token))[token.key] ?: error("Verification unavailable")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                LabLog.error("Sheet resolve", e)
                // A mint can still be scouted without Jupiter's view of it.
                if (token is Detected.Mint) {
                    _intel.update { it.copy(resolving = false, verificationFailed = true) }
                    loadToken(token.address, candidate = null)
                } else {
                    _intel.update { it.copy(resolving = false, error = loadErrorMessage(e)) }
                }
                return@launch
            }
            ensureActive()
            var pick = autoPick(resolve, token)
            var failed = resolve.partial
            if (token is Detected.Mint && pick != null && pick.scouterCheck != Verification.VERIFIED) {
                val matches = app.resolves.inspect(pick)
                ensureActive()
                failed = failed || matches == null
                val pair = compareMints(pick, matches.orEmpty())
                if (!failed && pair != null) {
                    listJob?.cancel()
                    showComparison(pair)
                    return@launch
                }
                pick = app.resolves.cached(token)?.let { autoPick(it, token) } ?: pick
            }
            _intel.update { it.copy(resolving = false, resolve = resolve, verificationFailed = failed, picking = pick == null && token !is Detected.Mint) }
            when {
                pick != null -> loadToken(pick.mint, pick)
                token is Detected.Mint -> loadToken(token.address, candidate = null)
                resolve.candidates.isEmpty() -> _intel.update { it.copy(error = "No token found for ${token.query}.") }
            }
        }
    }

    fun pick(candidate: Candidate) {
        if (_swap.value.busy) return
        intelJob?.cancel()
        quoteJob?.cancel()
        intelJob = viewModelScope.launch { loadToken(candidate.mint, candidate) }
    }

    /** Back to the candidate list from a picked token. */
    fun showPicker() {
        if (_swap.value.busy) return
        intelJob?.cancel()
        quoteJob?.cancel()
        _intel.update { it.copy(picking = true, selected = null, mint = null, hud = null, loading = false, error = null) }
        _swap.update(::freshSwap)
    }

    fun setTimeframe(timeframe: String) {
        val mint = _intel.value.mint ?: return
        if (timeframe == _intel.value.timeframe && _intel.value.error == null) return
        _intel.update { it.copy(timeframe = timeframe) }
        intelJob?.cancel()
        intelJob = viewModelScope.launch { loadToken(mint, _intel.value.selected) }
    }

    fun retry() {
        if (_swap.value.busy) return
        if (_request.value.listing) {
            val pair = _list.value.comparison
            when {
                pair == null -> loadList(_request.value.tokens)
                !expireComparisonIfNeeded() -> showComparison(pair)
                else -> {
                    comparisonJob?.cancel()
                    _list.value = TokenListState()
                    val supplied = Detected.Mint(pair.supplied.mint)
                    _request.update { it.copy(token = supplied, tokens = listOf(supplied)) }
                    open(supplied)
                }
            }
            return
        }
        val state = _intel.value
        if (state.verificationFailed) {
            lastToken?.let(::open)
            return
        }
        val mint = state.mint
        if (mint != null) {
            intelJob?.cancel()
            intelJob = viewModelScope.launch { loadToken(mint, state.selected) }
        } else {
            lastToken?.let(::open)
        }
    }

    private suspend fun loadToken(mint: String, candidate: Candidate?) {
        val sameToken = _intel.value.mint == mint
        _intel.update {
            it.copy(
                picking = false,
                selected = candidate,
                mint = mint,
                hud = if (sameToken) it.hud else null,
                loading = true,
                error = null,
            )
        }
        if (!sameToken) _swap.update(::freshSwap)
        if (_expanded.value && !sameToken) prices.prefetch()
        try {
            var hud = api.token(mint, _intel.value.timeframe)
            currentCoroutineContext().ensureActive()
            val timeframe = Timeframes.effective(_intel.value.timeframe, hud.timeframes)
            if (timeframe != _intel.value.timeframe) {
                // A long timeframe kept from the previous token, which this one is too young for.
                _intel.update { it.copy(timeframe = timeframe) }
                hud = api.token(mint, timeframe)
                currentCoroutineContext().ensureActive()
            }
            check(hud.mint == mint) { "Token response did not match requested mint" }
            hudLoadedAt = SystemClock.elapsedRealtime()
            _intel.update { it.copy(hud = hud, loading = false) }
            recordSpotted(mint, hud, candidate, _intel.value.verificationFailed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            LabLog.error("Sheet token", e)
            _intel.update {
                // A failed timeframe change leaves the last chart visible with its original label.
                it.copy(loading = false, timeframe = it.hud?.timeframe ?: it.timeframe, error = loadErrorMessage(e))
            }
        }
    }

    /**
     * Logs the token in the Spotted feed once per sheet: a timeframe change or retry reloads the
     * same mint and must not count as another sighting. Runs in the app scope, so closing the
     * sheet doesn't cancel the write.
     */
    private fun recordSpotted(mint: String, hud: TokenHud, candidate: Candidate?, verificationFailed: Boolean = false) {
        val sighting = spottedSighting(mint, _request.value.source, hud, candidate, System.currentTimeMillis(), verificationFailed) ?: return
        if (!recordedMints.add(mint)) return
        app.scope.launch {
            try {
                app.spotted.record(sighting)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LabLog.error("Spotted record", e)
            }
        }
    }

    /** Only refresh the scouted token's price when a dollar-sized sell needs it. */
    private suspend fun sellPrice(intel: IntelState, mint: String): Double? {
        if (intel.hud?.stale == false && SystemClock.elapsedRealtime() - hudLoadedAt in 0 until PRICE_TTL_MS) {
            intel.hud.priceUsd?.let { return it }
        }
        prices.price(mint)?.let { return it }
        return try {
            api.prices(listOf(mint)).takeUnless { it.stale }?.prices?.get(mint)?.usd
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LabLog.error("Sell price", e)
            null
        }
    }

    /**
     * Loads the bag for [mint] from the app's TTL-bound [WalletBagCache]. After a real
     * swap the Worker's 30 s cache still answers with the old balances, so it polls until
     * CoinGecko's `asOf` passes the swap. Every failure only hides the row. The address is never logged.
     */
    private suspend fun loadBag(wallet: String, mint: String) {
        repeat(BAG_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(BAG_RETRY_MS)
            val loaded = try {
                app.walletBags.bag(wallet, mint)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not LabLog.error: an exception's message can carry the request URL, and so the address.
                LabLog.log("Wallet bag failed: ${(e as? WorkerException)?.code ?: e::class.simpleName}")
                return
            } ?: return // public mode: no bag
            currentCoroutineContext().ensureActive()
            if (bagIsCurrent(loaded, app.walletBags.swappedAtMillis)) {
                _bag.value = loaded
                LabLog.log("Wallet bag ready ${SystemClock.elapsedRealtime() - openedAt} ms after the sheet opened")
                return
            }
            app.walletBags.refresh() // pre-swap balances: ask the Worker again next time
        }
    }

    // --- Swap form ---

    /** Reuse the current snapshot until it expires. A deposit can land while this sheet is open. */
    fun refreshBalanceIfNeeded() {
        val form = _swap.value
        if (form.busy || form.receipt != null || form.max) return
        val shown = visibleBag(walletAddress.value, _intel.value.mint, _bag.value) ?: return
        if (!app.walletBags.needsRefresh(shown)) return
        _bag.value = null
        bagReload.update { it + 1 }
    }

    fun setSide(side: Side) = updateForm { it.copy(side = side) }

    fun setQuoteAsset(asset: QuoteAsset) {
        if (_swap.value.busy) return
        userPay = asset
        updateForm { it.copy(quoteAsset = asset) }
    }

    /** The pay asset the user picked in this sheet; it is never overridden by [applyDefaultPay]. */
    private var userPay: QuoteAsset? = null

    /** A cleared form for a new token: keeps the prices and the pay asset (the user's, or the last default). */
    private fun freshSwap(previous: SwapUiState) = SwapUiState(quotePrices = previous.quotePrices, quoteAsset = userPay ?: previous.quoteAsset)

    /**
     * Switches a Buy's pay asset to [defaultPayAsset] for the current wallet, unless the user picked
     * one or a fill is under way (confirming, filling, or a receipt on screen). Requotes if an amount is set.
     */
    private fun applyDefaultPay() {
        val s = _swap.value
        if (userPay != null || s.busy || s.max || s.receipt != null || s.problem == SwapProblem.UNKNOWN_RESULT) return
        val pick = defaultPayAsset(!practice && walletAddress.value != null, bag.value, _intel.value.mint, s.usd ?: DEFAULT_TRADE_USD, s.quotePrices) ?: return
        if (pick == s.quoteAsset) return
        LabLog.log("Default pay asset: ${pick.asset.symbol}")
        _swap.update { it.copy(quoteAsset = pick, ticket = null, problem = null, walletNote = null, unavailable = null) }
        if (s.usd != null) quote()
    }

    /** Mints whose COPYCAT/DANGER verdict already buzzed in this sheet. Main thread only. */
    private val warnedMints = mutableSetOf<String>()

    /** True once per mint, when a verdict that [warnsOnLanding] has landed: the caller plays the warning haptic. */
    fun claimVerdictHaptic(): Boolean {
        val intel = _intel.value
        val mint = intel.mint ?: return false
        return intel.hud != null && warnsOnLanding(statusBadge(intel)) && warnedMints.add(mint)
    }

    fun setPreset(usd: BigDecimal) = updateForm { it.copy(usd = usd, customText = "", max = false) }

    /** MAX: the whole balance of what this trade spends, in exact base units. Shown only when that balance is known. */
    fun setMax() {
        if (!practice) updateForm { it.copy(max = true, usd = null, customText = "") }
    }

    fun setCustomText(text: String) {
        if (_swap.value.busy) return
        quoteJob?.cancel()
        _swap.update {
            if (text.length <= MAX_CUSTOM_CHARS) it.editingAmount(text)
            else it.editingAmount("").copy(unavailable = "Amount too long. Enter up to $10,000.")
        }
    }

    fun submitCustom() {
        if (_swap.value.busy) return
        val usd = parseUsd(_swap.value.customText)
        if (usd == null) {
            quoteJob?.cancel()
            _swap.update { it.editingAmount(it.customText).copy(unavailable = "Enter an amount from $0.01 to $10,000.") }
            return
        }
        updateForm { it.copy(usd = usd, max = false) }
    }

    /** Any form change invalidates the quote and fetches a new one when an amount is set. */
    private fun updateForm(change: (SwapUiState) -> SwapUiState) {
        if (_swap.value.busy || _swap.value.receipt != null) return
        _swap.update { change(it).copy(ticket = null, problem = null, walletNote = null, unavailable = null, receipt = null, receiptSnapshot = null, confirming = null) }
        quote()
    }

    fun quote() {
        val form = _swap.value
        if (form.busy || form.receipt != null) return
        val usd = form.usd
        if (usd == null && !form.max) return
        if (usd != null) refreshBalanceIfNeeded()
        val intel = _intel.value
        val token = intel.asset
        if (token == null) {
            _swap.update { it.copy(unavailable = "Token details are still loading.") }
            return
        }
        val quoteAsset = if (token.mint == form.quoteAsset.mint) QuoteAsset.entries.first { it.mint != token.mint } else form.quoteAsset
        if (quoteAsset != form.quoteAsset) _swap.update { it.copy(quoteAsset = quoteAsset) }

        quoteJob?.cancel()
        quoteJob = viewModelScope.launch {
            _swap.update { it.copy(quoting = true, ticket = null, problem = null, walletNote = null, unavailable = null) }
            val quotePrice = if (usd != null && form.side == Side.BUY) prices.get(quoteAsset.mint) else prices.price(quoteAsset.mint)
            val tokenPrice = if (usd != null && form.side == Side.SELL) sellPrice(intel, token.mint) else intel.priceUsd
            val maxBag = if (form.max) walletAddress.value?.let { wallet ->
                try {
                    app.walletBags.bagForMax(wallet, token.mint)?.takeIf { wallet == walletAddress.value }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null // the last displayed balance is unsafe to use after a failed refresh
                }
            } else null
            ensureActive()
            if (maxBag != null) _bag.value = maxBag
            val leg = if (usd != null) {
                planSwap(form.side, token, tokenPrice, quoteAsset, quotePrice, usd)
            } else {
                planMaxSwap(form.side, token, quoteAsset, maxBag?.amountOf(spendAsset(form.side, token, quoteAsset).mint))
            }
            if (leg == null && usd == null) {
                val why = maxUnavailableText(maxBag, spendAsset(form.side, token, quoteAsset))
                _swap.update { it.copy(quoting = false, unavailable = why) }
                return@launch
            }
            if (leg == null) {
                val missing = if (form.side == Side.SELL) "${token.symbol} price" else "${quoteAsset.asset.symbol} price"
                _swap.update { it.copy(quoting = false, unavailable = "Can't size this trade: $missing unavailable.") }
                return@launch
            }
            try {
                val order = api.swapOrder(leg.input.mint, leg.output.mint, leg.amount)
                ensureActive()
                // A MAX ticket has no typed amount: carry the input's estimated USD value instead.
                val ticketUsd = usd ?: legUsdEstimate(leg, if (form.side == Side.BUY) quotePrice else tokenPrice)
                val ticket = SwapTicket(form.side, token, leg.input, leg.output, ticketUsd, tokenPrice, order, maxWallet = maxBag?.wallet, practice = practice)
                val problem = if (ticket.matchesOrder(leg.amount)) null else SwapErrors.forOrderError(order)
                _swap.update { it.copy(quoting = false, ticket = ticket.takeIf { problem == null }, problem = problem) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LabLog.error("Sheet quote", e)
                ensureActive()
                _swap.update { it.copy(quoting = false, problem = SwapErrors.forThrowable(e)) }
            }
        }
    }

    /** Default path: record the quote as a simulated fill. Needs no wallet. */
    fun paperFill() {
        val ticket = _swap.value.actionableTicket ?: return
        val executor = PaperExecutor(app.paperFills)
        viewModelScope.launch { fill(executor, ticket) }
    }

    /** Toggles a periodic ±10% CoinGecko price alert for the current token. */
    fun toggleAlert() {
        if (practice) return
        val intel = _intel.value
        val mint = intel.mint ?: return
        val hud = intel.hud
        val price = hud?.priceUsd?.takeIf { it.isFinite() && it > 0.0 }
            ?: intel.priceUsd?.takeIf { it.isFinite() && it > 0.0 }
            ?: return
        val symbol = displaySymbol(hud?.symbol ?: intel.selected?.symbol)
        viewModelScope.launch {
            runCatching {
                app.alerts.toggle(mint, symbol, price)
                PriceAlertJobService.syncSchedule(app, app.alerts.alerts.value.size)
            }.onFailure { LabLog.error("Sheet toggle alert", it) }
        }
    }

    /** A taker-specific or refreshed order can be worse than the displayed preview.
     * Keep only the figures for review and discard the executable transaction. */
    private fun pauseIfNeeded(ticket: SwapTicket): Boolean {
        if (!ticket.pausedForImpact) return false
        val preview = ticket.copy(
            order = ticket.order.copy(transaction = null, requestId = null),
            preparedFor = null, preparedAtMillis = null,
        )
        _swap.update { it.copy(filling = false, confirming = null, ticket = preview) }
        return true
    }

    /** Connect a Seeker / MWA wallet directly inside the sheet without leaving X or Telegram. */
    fun connectWallet(host: ComponentActivity) {
        if (!started || practice || _swap.value.busy) return
        if (!BuildConfig.HAS_SCANNER && (_swap.value.quoting || _swap.value.ticket?.pausedForImpact == true)) return
        host.lifecycleScope.launch {
            _swap.update { it.copy(filling = true, walletNote = null) }
            try {
                val auth = seekerConnect.connect(host)
                val address = auth.accounts.firstOrNull()?.address
                if (address != null) {
                    runCatching { app.settings.setWallet(address) }
                    app.walletBags.prefetch(address)
                }
                _swap.update { it.copy(filling = false) }
            } catch (e: CancellationException) {
                _swap.update { it.copy(filling = false) }
                throw e
            } catch (e: Exception) {
                logWalletFailure("Sheet connect", e)
                _swap.update { it.copy(filling = false, walletNote = walletMessage(e, app.walletKind())) }
            }
        }
    }

    /** Step 1 of Seed Vault: fetch the order with the wallet as taker and show it for confirmation. */
    fun prepareSeedVault(host: ComponentActivity) {
        if (!started || practice) return
        val ticket = _swap.value.actionableTicket ?: return
        if (ticket.practice || ticket.token.mint != _intel.value.mint) return
        val executor = seedVaultExecutor(host) ?: return
        host.lifecycleScope.launch {
            _swap.update { it.copy(filling = true, problem = null, walletNote = null) }
            try {
                val prepared = executor.prepare(ticket)
                ensureActive()
                if (prepared.preparedFor != walletAddress.value) {
                    _swap.update { it.copy(filling = false, problem = SwapProblem.CHECK_WALLET) }
                    return@launch
                }
                if (pauseIfNeeded(prepared)) return@launch
                _swap.update { it.copy(filling = false, confirming = prepared) }
            } catch (e: CancellationException) {
                _swap.update { it.copy(filling = false) }
                throw e
            } catch (e: Exception) {
                failed("Seed Vault prepare", e)
            }
        }
    }

    /** Step 2 of Seed Vault: the user confirmed the exact amounts; sign and submit. */
    fun confirmSeedVault(host: ComponentActivity) {
        if (!started || practice) return
        val confirmed = _swap.value.confirming ?: return
        if (pauseIfNeeded(confirmed)) return
        if (confirmed.practice || confirmed.token.mint != _intel.value.mint ||
            confirmed.preparedFor == null || confirmed.preparedFor != walletAddress.value
        ) {
            _swap.update { it.copy(confirming = null, problem = SwapProblem.CHECK_WALLET) }
            return
        }
        val executor = seedVaultExecutor(host) ?: return
        _swap.update { it.copy(confirming = null) }
        // Wallet calls run in the host's scope, as Seeker Connect expects.
        host.lifecycleScope.launch {
            var ticket = confirmed
            if (needsRefresh(confirmed.preparedAtMillis, System.currentTimeMillis())) {
                // The user lingered on the dialog: re-fetch so the order doesn't expire in the wallet.
                _swap.update { it.copy(filling = true, problem = null, walletNote = null) }
                val refreshed = try {
                    executor.prepare(confirmed)
                } catch (e: CancellationException) {
                    _swap.update { it.copy(filling = false) }
                    throw e
                } catch (e: Exception) {
                    failed("Seed Vault re-prepare", e)
                    return@launch
                }
                if (refreshed.preparedFor != walletAddress.value) {
                    _swap.update { it.copy(filling = false, problem = SwapProblem.CHECK_WALLET, ticket = null) }
                    return@launch
                }
                if (pauseIfNeeded(refreshed)) return@launch
                if (!refreshedIsNoWorse(confirmed, refreshed)) {
                    LabLog.log("Re-prepared order is worse than confirmed: asking again")
                    _swap.update { it.copy(filling = false, confirming = refreshed) }
                    return@launch
                }
                ticket = refreshed
            }
            fill(executor, ticket)
        }
    }

    fun cancelConfirm() {
        _swap.update { it.copy(confirming = null) }
    }

    fun dismissReceipt() {
        // MAX is never carried into the next trade: the balance it was sized from just changed.
        _swap.update { it.copy(receipt = null, receiptSnapshot = null, max = false) }
    }

    private fun seedVaultExecutor(host: ComponentActivity): SwapExecutor? {
        if (practice) return null
        val taker = walletAddress.value ?: return null
        val generation = accountGeneration
        val signer = TransactionSigner { unsigned -> seekerConnect.signTransactions(host, listOf(unsigned)).single() }
        return SeedVaultExecutor(api, taker, signer, activeWallet = {
            val current = seekerConnect.authorization.value?.accounts?.firstOrNull()?.address
            current?.takeIf { it == walletAddress.value && generation == accountGeneration }
        })
    }

    private fun invalidateBalances(atMillis: Long) {
        app.walletBags.onSwapped(atMillis)
        _bag.value = null
        bagReload.update { it + 1 }
    }

    private suspend fun fill(executor: SwapExecutor, ticket: SwapTicket) {
        if (pauseIfNeeded(ticket)) return
        if (ticket.token.mint != _intel.value.mint || ((practice || ticket.practice) && !executor.isPaper)) return
        _swap.update { it.copy(filling = true, problem = null, walletNote = null) }
        try {
            val receipt = executor.execute(ticket)
            if (!receipt.paper) invalidateBalances(receipt.timeMillis)
            LabLog.log("Fill ok: paper=${receipt.paper}")
            // Snapshot at fill time, from what is on screen now: the share image must not depend on later loads.
            val snapshot = receiptSnapshot(_intel.value, receipt)
            _swap.update { it.copy(filling = false, receipt = receipt, receiptSnapshot = snapshot, ticket = null) }
        } catch (e: SubmissionInterrupted) {
            failed("Submit interrupted", SwapFailure(SwapProblem.UNKNOWN_RESULT, "Submission interrupted"))
            throw e
        } catch (e: CancellationException) {
            // Coroutine cancellation only: a cancel in the wallet is a SeekerConnectException (SESSION_CLOSED).
            _swap.update { it.copy(filling = false) }
            throw e
        } catch (e: Exception) {
            failed("Fill (paper=${executor.isPaper})", e)
        }
    }

    /**
     * A wallet failure (including the user cancelling the signature) keeps the quote and shows the
     * wallet's message. Anything else is a [SwapProblem]; a stale quote can't be filled again, so
     * "price moved" drops it and offers a new one.
     */
    private fun failed(what: String, e: Exception) {
        if (e is SeekerConnectException) {
            logWalletFailure(what, e)
            val note = walletMessage(e, app.walletKind())
            _swap.update { it.copy(filling = false, problem = null, walletNote = note) }
            return
        }
        LabLog.error(what, e)
        val problem = SwapErrors.forThrowable(e)
        if (problem == SwapProblem.UNKNOWN_RESULT) invalidateBalances(System.currentTimeMillis())
        _swap.update {
            it.copy(filling = false, problem = problem, ticket = it.ticket.takeUnless {
                problem == SwapProblem.PRICE_MOVED || problem == SwapProblem.EXPIRED || problem == SwapProblem.UNKNOWN_RESULT
            })
        }
    }

    companion object {
        private const val MAX_CUSTOM_CHARS = 32

        /** Bag fetches per load: one normally; after a real swap, polls until the balances move (about 2 min). */
        private const val BAG_ATTEMPTS = 8
        private const val BAG_RETRY_MS = 15_000L
    }
}

private const val DEFAULT_TIMEFRAME = "1h"
