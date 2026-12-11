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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import trade.scouter.app.ScouterApp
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
import trade.scouter.app.swap.SwapErrors
import trade.scouter.app.swap.SwapExecutor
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
) {
    val isCopycat: Boolean get() = selected?.scouterCheck == Verification.COPYCAT

    /** The scouted token as a swap side; null until symbol and decimals are known. */
    val asset: Asset?
        get() {
            val mint = mint ?: return null
            val symbol = displaySymbol(hud?.symbol ?: selected?.symbol) ?: return null
            val decimals = hud?.decimals ?: selected?.decimals ?: return null
            return Asset(mint, symbol, decimals)
        }

    val priceUsd: Double? get() = hud?.priceUsd ?: selected?.priceUsd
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
)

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

    private var started = false
    private var lastToken: Detected? = null
    private var intelJob: Job? = null
    private var quoteJob: Job? = null

    /** Mints already logged to Spotted by this sheet. Main thread only. */
    private val recordedMints = mutableSetOf<String>()

    /** For the one "Wallet bag ready" timing line. */
    private val openedAt = SystemClock.elapsedRealtime()

    init {
        // The sheet can open from the share sheet without MainActivity ever running.
        viewModelScope.launch { runCatching { seekerConnect.restore() } }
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

    /** Last bag loaded; the UI reads [bag], which drops it when it isn't this wallet's or this token's. */
    private val _bag = MutableStateFlow<WalletBag?>(null)

    /** "Your bag" for the token on screen: null without a wallet, in public mode, on errors, or while loading. */
    val bag: StateFlow<WalletBag?> = combine(walletAddress, _intel, _bag) { wallet, intel, bag -> visibleBag(wallet, intel.mint, bag) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Bags by mint for the sheet's lifetime, so going back and forth between tokens doesn't refetch. Main thread only. */
    private val bagCache = mutableMapOf<String, WalletBag>()

    private val bagReload = MutableStateFlow(0)

    init {
        // Ask for the whole wallet as soon as the address is known, while the token still resolves.
        viewModelScope.launch { walletAddress.filterNotNull().first().let(app.walletBags::prefetch) }
        // Beside the token load, never in front of it: keyed on (wallet, mint), so it also starts
        // when restore() brings the wallet back after the token is already showing.
        viewModelScope.launch {
            combine(walletAddress, _intel.map { it.mint }.distinctUntilChanged(), bagReload) { wallet, mint, _ -> wallet to mint }
                .collectLatest { (wallet, mint) -> if (wallet != null && mint != null) loadBag(wallet, mint) }
        }
        // Smart default: once the wallet's balances (or prices, or the amount) are known, pay with
        // what can actually cover the trade. Never over the user's own pick.
        viewModelScope.launch {
            combine(walletAddress, bag, _swap.map { it.usd to it.quotePrices }.distinctUntilChanged()) { _, _, _ -> }
                .collect { applyDefaultPay() }
        }
        // A real swap changed the balances: drop them (so MAX can't overspend) and fetch them again.
        viewModelScope.launch {
            _swap.map { it.receipt }.distinctUntilChanged().collect { receipt ->
                if (receipt != null && !receipt.paper) {
                    app.walletBags.onSwapped(receipt.timeMillis)
                    bagCache.clear()
                    _bag.value = null
                    bagReload.update { it + 1 }
                }
            }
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
    }

    /** Starts once per ViewModel; a recreated activity keeps the loaded state. */
    fun start(request: SheetRequest) {
        if (started) return
        started = true
        _request.value = request
        request.token?.let(::open)
        if (request.listing) loadList(request.tokens)
    }

    /**
     * Clipboard mode: called once, with the clipboard text, after the window gets focus.
     * The text is only passed to [clipboardTokens] and never kept or logged.
     */
    fun onClipboard(text: CharSequence?) {
        if (!_request.value.readClipboard) return
        val tokens = clipboardTokens(text)
        LabLog.log("Clipboard scout: ${if (tokens.isEmpty()) "nothing found" else "${tokens.size} token(s)"}")
        val next = SheetRequest.of(tokens, _request.value.source)
        _request.value = next
        next.token?.let(::open)
        if (next.listing) loadList(next.tokens)
    }

    /** A row of the token list was tapped: show that token's details. */
    fun pickFromList(token: Detected) {
        _request.update { it.copy(token = token) }
        open(token)
    }

    /** Back from a token's details to the list it came from. */
    fun backToList() {
        if (_request.value.tokens.size < 2) return
        intelJob?.cancel()
        quoteJob?.cancel()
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
            TokenRow(token, rowCandidate(resolve, token), resolving = false, clonesFiltered = resolve.clonesFiltered)
        _list.value = TokenListState()
        showRows(tokens.map { t -> resolves.cached(t)?.let { row(t, it) } ?: TokenRow(t) })
        if (!_request.value.listing) return // merged down to one token, which opened directly
        listJob = viewModelScope.launch {
            val pending = _list.value.rows.filter { it.resolving }.map { it.token }
            if (pending.isNotEmpty()) {
                val found = resolves.resolve(pending)
                showRows(
                    _list.value.rows.map { r -> if (!r.resolving) r else found[r.token.key]?.let { row(r.token, it) } ?: r.copy(resolving = false, failed = true) },
                )
                if (_request.value.tokens.size < 2) return@launch // one token left: no list to price
            }
            val mints = _list.value.rows.mapNotNull { it.mint }
            for (batch in priceBatches(mints)) {
                try {
                    val prices = api.prices(batch).prices
                    _list.update { s ->
                        s.copy(rows = s.rows.map { row -> prices[row.mint]?.let { row.copy(priceUsd = it.usd, change24h = it.change24h) } ?: row }, pricesLoaded = true)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    LabLog.error("List prices", e)
                }
            }
            _list.update { it.copy(pricesLoaded = true) }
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
        val token = TokenExtractor.extract(searchQuery(input)).firstOrNull() ?: return
        _request.value = SheetRequest(token, SheetRequest.SOURCE_SEARCH)
        open(token)
    }

    /** Resolves [token] from scratch, e.g. "See the verified token" from a copycat. */
    fun open(token: Detected) {
        lastToken = token
        intelJob?.cancel()
        quoteJob?.cancel()
        _intel.value = IntelState(resolving = true)
        _swap.update(::freshSwap)
        intelJob = viewModelScope.launch {
            val resolve = try {
                app.resolves.cached(token) ?: api.resolve(token.query).also { app.resolves.put(token, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LabLog.error("Sheet resolve", e)
                // A mint can still be scouted without Jupiter's view of it.
                if (token is Detected.Mint) {
                    loadToken(token.address, candidate = null)
                } else {
                    _intel.update { it.copy(resolving = false, error = loadErrorMessage(e)) }
                }
                return@launch
            }
            val pick = autoPick(resolve, token)
            _intel.update { it.copy(resolving = false, resolve = resolve, picking = pick == null && token !is Detected.Mint) }
            when {
                pick != null -> loadToken(pick.mint, pick)
                token is Detected.Mint -> loadToken(token.address, candidate = null)
                resolve.candidates.isEmpty() -> _intel.update { it.copy(error = "No token found for ${token.query}.") }
            }
        }
    }

    fun pick(candidate: Candidate) {
        intelJob?.cancel()
        intelJob = viewModelScope.launch { loadToken(candidate.mint, candidate) }
    }

    /** Back to the candidate list from a picked token. */
    fun showPicker() {
        intelJob?.cancel()
        quoteJob?.cancel()
        _intel.update { it.copy(picking = true, selected = null, mint = null, hud = null, loading = false, error = null) }
        _swap.update(::freshSwap)
    }

    fun setTimeframe(timeframe: String) {
        val mint = _intel.value.mint ?: return
        if (timeframe == _intel.value.timeframe && _intel.value.hud != null) return
        _intel.update { it.copy(timeframe = timeframe) }
        intelJob?.cancel()
        intelJob = viewModelScope.launch { loadToken(mint, _intel.value.selected) }
    }

    fun retry() {
        val state = _intel.value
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
        if (_swap.value.quotePrices.isEmpty()) viewModelScope.launch { loadQuotePrices() }
        try {
            var hud = api.token(mint, _intel.value.timeframe)
            val timeframe = Timeframes.effective(_intel.value.timeframe, hud.timeframes)
            if (timeframe != _intel.value.timeframe) {
                // A long timeframe kept from the previous token, which this one is too young for.
                _intel.update { it.copy(timeframe = timeframe) }
                hud = api.token(mint, timeframe)
            }
            _intel.update { it.copy(hud = hud, loading = false) }
            recordSpotted(mint, hud, candidate)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LabLog.error("Sheet token", e)
            _intel.update { it.copy(loading = false, error = loadErrorMessage(e)) }
        }
    }

    /**
     * Logs the token in the Spotted feed once per sheet: a timeframe change or retry reloads the
     * same mint and must not count as another sighting. Runs in the app scope, so closing the
     * sheet doesn't cancel the write.
     */
    private fun recordSpotted(mint: String, hud: TokenHud, candidate: Candidate?) {
        if (!recordedMints.add(mint)) return
        val sighting = spottedSighting(mint, _request.value.source, hud, candidate, System.currentTimeMillis()) ?: return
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

    private suspend fun loadQuotePrices() {
        try {
            val prices = api.prices(QuoteAsset.entries.map { it.mint })
            _swap.update { s -> s.copy(quotePrices = prices.prices.mapValues { it.value.usd }) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LabLog.error("Sheet prices", e)
        }
    }

    /**
     * Loads the bag for [mint] from this sheet's cache or the app's [WalletBagCache]. After a real
     * swap the Worker's 30 s cache still answers with the old balances, so it polls until
     * CoinGecko's `asOf` passes the swap. Every failure only hides the row. The address is never logged.
     */
    private suspend fun loadBag(wallet: String, mint: String) {
        bagCache[mint]?.takeIf { it.wallet == wallet }?.let {
            _bag.value = it
            return
        }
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
            if (bagIsCurrent(loaded, app.walletBags.swappedAtMillis)) {
                bagCache[mint] = loaded
                _bag.value = loaded
                LabLog.log("Wallet bag ready ${SystemClock.elapsedRealtime() - openedAt} ms after the sheet opened")
                return
            }
            app.walletBags.refresh() // pre-swap balances: ask the Worker again next time
        }
    }

    // --- Swap form ---

    fun setSide(side: Side) = updateForm { it.copy(side = side) }

    fun setQuoteAsset(asset: QuoteAsset) {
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
        if (userPay != null || s.confirming != null || s.filling || s.receipt != null) return
        val pick = defaultPayAsset(walletAddress.value != null, bag.value, _intel.value.mint, s.usd ?: DEFAULT_TRADE_USD, s.quotePrices) ?: return
        if (pick == s.quoteAsset) return
        LabLog.log("Default pay asset: ${pick.asset.symbol}")
        _swap.update { it.copy(quoteAsset = pick, ticket = null, problem = null, walletNote = null, unavailable = null) }
        if (s.usd != null || s.max) quote()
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
    fun setMax() = updateForm { it.copy(max = true, usd = null, customText = "") }

    fun setCustomText(text: String) {
        _swap.update { it.copy(customText = text.take(MAX_CUSTOM_CHARS)) }
    }

    fun submitCustom() {
        val usd = parseUsd(_swap.value.customText)
        if (usd == null) {
            _swap.update { it.copy(unavailable = "Enter an amount from $0.01 to $10,000.", ticket = null) }
            return
        }
        updateForm { it.copy(usd = usd, max = false) }
    }

    /** Any form change invalidates the quote and fetches a new one when an amount is set. */
    private fun updateForm(change: (SwapUiState) -> SwapUiState) {
        _swap.update { change(it).copy(ticket = null, problem = null, walletNote = null, unavailable = null, receipt = null, receiptSnapshot = null, confirming = null) }
        quote()
    }

    fun quote() {
        val form = _swap.value
        val usd = form.usd
        if (usd == null && !form.max) return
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
            if (_swap.value.quotePrices[quoteAsset.mint] == null) loadQuotePrices()
            val quotePrice = _swap.value.quotePrices[quoteAsset.mint]
            val leg = if (usd != null) {
                planSwap(form.side, token, intel.priceUsd, quoteAsset, quotePrice, usd)
            } else {
                planMaxSwap(form.side, token, quoteAsset, bag.value?.amountOf(spendAsset(form.side, token, quoteAsset).mint))
            }
            if (leg == null && usd == null) {
                val spend = spendAsset(form.side, token, quoteAsset).symbol
                val why = if (bag.value == null) "Wallet balance isn't loaded." else "Not enough $spend in your wallet for MAX."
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
                // A MAX ticket has no typed amount: carry the input's estimated USD value instead.
                val ticketUsd = usd ?: legUsdEstimate(leg, if (form.side == Side.BUY) quotePrice else intel.priceUsd)
                val ticket = SwapTicket(form.side, token, leg.input, leg.output, ticketUsd, intel.priceUsd, order)
                val problem = if (ticket.outAmount == null || ticket.outAmount?.signum() == 0) SwapErrors.forOrderError(order.errorCodeInt) else null
                _swap.update { it.copy(quoting = false, ticket = ticket.takeIf { problem == null }, problem = problem) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LabLog.error("Sheet quote", e)
                _swap.update { it.copy(quoting = false, problem = SwapErrors.forThrowable(e)) }
            }
        }
    }

    /** Default path: record the quote as a simulated fill. Needs no wallet. */
    fun paperFill() {
        val ticket = _swap.value.ticket ?: return
        val executor = PaperExecutor(app.paperFills)
        viewModelScope.launch { fill(executor, ticket) }
    }

    /** Step 1 of Seed Vault: fetch the order with the wallet as taker and show it for confirmation. */
    fun prepareSeedVault(host: ComponentActivity) {
        val ticket = _swap.value.ticket ?: return
        val executor = seedVaultExecutor(host) ?: return
        host.lifecycleScope.launch {
            _swap.update { it.copy(filling = true, problem = null, walletNote = null) }
            try {
                val prepared = executor.prepare(ticket)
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
        val confirmed = _swap.value.confirming ?: return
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
        val taker = walletAddress.value ?: return null
        val signer = TransactionSigner { unsigned -> seekerConnect.signTransactions(host, listOf(unsigned)).single() }
        return SeedVaultExecutor(api, taker, signer)
    }

    private suspend fun fill(executor: SwapExecutor, ticket: SwapTicket) {
        _swap.update { it.copy(filling = true, problem = null, walletNote = null) }
        try {
            val receipt = executor.execute(ticket)
            LabLog.log("Fill ok: paper=${receipt.paper} in=${receipt.inAmount} out=${receipt.outAmount} sig=${receipt.signature}")
            // Snapshot at fill time, from what is on screen now: the share image must not depend on later loads.
            val snapshot = receiptSnapshot(_intel.value, receipt)
            _swap.update { it.copy(filling = false, receipt = receipt, receiptSnapshot = snapshot, ticket = null) }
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
        _swap.update {
            it.copy(filling = false, problem = problem, ticket = it.ticket.takeIf { problem != SwapProblem.PRICE_MOVED && problem != SwapProblem.EXPIRED })
        }
    }

    companion object {
        private const val MAX_CUSTOM_CHARS = 10

        /** Bag fetches per load: one normally; after a real swap, polls until the balances move (about 2 min). */
        private const val BAG_ATTEMPTS = 8
        private const val BAG_RETRY_MS = 15_000L
    }
}

private const val DEFAULT_TIMEFRAME = "1h"
