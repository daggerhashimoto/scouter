package trade.scouter.app.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

// The Spotted log: every token the sheet loaded intel for, with its CoinGecko price at first sight.
// The models below are persisted in `spotted.json`; renaming a field or an enum's @SerialName
// breaks existing logs.

/** Where a token was spotted. Persisted by its lowercase name. */
@Serializable // persisted in spotted.json
enum class SpottedSource {
    @SerialName("telegram") TELEGRAM,
    @SerialName("x") X,
    @SerialName("clipboard") CLIPBOARD,
    @SerialName("search") SEARCH,
    @SerialName("share") SHARE,
    @SerialName("sandbox") SANDBOX,

    /** Anything else, e.g. an exported-sheet intent from an unknown app. Also the decode fallback. */
    @SerialName("other") OTHER,
    ;

    companion object {
        /**
         * Maps a sheet request's source (a scanner package name or a `SheetRequest.SOURCE_*` value)
         * to a Spotted source. Unrecognised values become [OTHER].
         */
        fun fromRequestSource(source: String): SpottedSource = when (source) {
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.telegram.messenger.beta",
            "org.thunderdog.challegram",
            "org.forkgram.messenger",
            "tw.nekomimi.nekogram",
            "app.nicegram",
            "com.iMe.android",
            -> TELEGRAM
            "com.twitter.android", "com.twitter.android.lite" -> X
            "clipboard" -> CLIPBOARD
            "search" -> SEARCH
            "share", "selection", "screenshot" -> SHARE
            "sandbox" -> SANDBOX
            else -> OTHER
        }
    }
}

/** Optional detail for new Standard sightings. The original source field stays compatible
 * with older releases and never acquires an app name, URL, or raw post. */
@Serializable
enum class CheckMethod(val label: String) {
    @SerialName("image") SCREENSHOT("Screenshot"),
    @SerialName("selection") SELECTION("Selected text"),
    @SerialName("shared_text") SHARED_TEXT("Shared text"),
    @SerialName("quick") QUICK("Quick Scout"),
    @SerialName("search") SEARCH("Search"),
}

/**
 * One spotted token. [firstPriceUsd], [verdict] and [source] are from the first sighting and never
 * change on a re-spot; [lastSeenMillis] and [count] do.
 */
@Serializable // persisted in spotted.json
data class SpottedEntry(
    val mint: String,
    val symbol: String? = null,
    val name: String? = null,
    val imageUrl: String? = null,
    val firstSeenMillis: Long,
    /** CoinGecko USD price when first spotted; null if CoinGecko had none. */
    val firstPriceUsd: Double? = null,
    /** The Scouter check verdict when first spotted. */
    val verdict: Verdict? = null,
    val source: SpottedSource = SpottedSource.OTHER,
    val lastSeenMillis: Long = firstSeenMillis,
    val count: Int = 1,
    /** Optional so older history still decodes. No screen text or wallet state is stored. */
    val firstIdentity: Verification? = null,
    val firstChecksComplete: Boolean = false,
    val method: CheckMethod? = null,
) {
    /** Sandbox entries are demo taps: labelled "Sandbox" and listed below real sightings. */
    val isSandbox: Boolean get() = source == SpottedSource.SANDBOX
}

const val MAX_SPOTTED = 200
const val MAX_SPOTTED_SANDBOX = 20

/**
 * Adds [sighting] (a fresh entry with count 1) to [entries] and returns the new list, most
 * recently seen first. Rules:
 * - A mint appears once. Re-spotting it bumps [SpottedEntry.lastSeenMillis] and
 *   [SpottedEntry.count] and fills in a missing symbol, name or image; the first price, first-seen
 *   time, verdict and source stay.
 * - A Sandbox tap never touches a real entry for the same mint.
 * - A real sighting of a Sandbox-only entry replaces it: the Sandbox price was a demo, not a sighting.
 * - At most [maxSandbox] Sandbox entries and [maxEntries] in total; Sandbox entries go first,
 *   then the least recently seen.
 */
fun recordSighting(
    entries: List<SpottedEntry>,
    sighting: SpottedEntry,
    maxEntries: Int = MAX_SPOTTED,
    maxSandbox: Int = MAX_SPOTTED_SANDBOX,
): List<SpottedEntry> {
    val existing = entries.firstOrNull { it.mint == sighting.mint }
    val updated = when {
        existing == null -> sighting
        existing.isSandbox && !sighting.isSandbox -> sighting
        !existing.isSandbox && sighting.isSandbox -> return entries
        else -> existing.copy(
            symbol = existing.symbol ?: sighting.symbol,
            name = existing.name ?: sighting.name,
            imageUrl = existing.imageUrl ?: sighting.imageUrl,
            lastSeenMillis = maxOf(existing.lastSeenMillis, sighting.lastSeenMillis),
            count = existing.count + 1,
        )
    }
    val merged = (entries.filter { it.mint != sighting.mint } + updated).sortedByDescending { it.lastSeenMillis }
    return capSpotted(merged, maxEntries, maxSandbox)
}

/** Trims a most-recent-first list to the caps, dropping Sandbox entries before real ones. */
fun capSpotted(entries: List<SpottedEntry>, maxEntries: Int = MAX_SPOTTED, maxSandbox: Int = MAX_SPOTTED_SANDBOX): List<SpottedEntry> {
    val sandboxKept = entries.filter { it.isSandbox }.take(maxSandbox)
    val real = entries.filterNot { it.isSandbox }.take(maxEntries)
    val sandbox = sandboxKept.take((maxEntries - real.size).coerceAtLeast(0))
    val keep = (real + sandbox).mapTo(HashSet()) { it.mint }
    return entries.filter { it.mint in keep }
}

/** Percent change from [firstPrice] to [nowPrice]; null when either is missing, zero or not finite. */
fun percentSince(firstPrice: Double?, nowPrice: Double?): Double? {
    if (firstPrice == null || nowPrice == null) return null
    if (!firstPrice.isFinite() || !nowPrice.isFinite() || firstPrice <= 0.0 || nowPrice < 0) return null
    return (nowPrice - firstPrice) / firstPrice * 100.0
}

/** The Spotted log as a JSON array in one file, most recently seen first. */
class SpottedStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val maxEntries: Int = MAX_SPOTTED,
    private val maxSandbox: Int = MAX_SPOTTED_SANDBOX,
) {
    private val mutex = Mutex()
    private val serializer = ListSerializer(SpottedEntry.serializer())
    private var loaded = false

    private val _entries = MutableStateFlow<List<SpottedEntry>>(emptyList())

    /** Empty until [load] (or the first [record]) has read the file. */
    val entries: StateFlow<List<SpottedEntry>> = _entries.asStateFlow()

    /** Reads the file once; later calls return the in-memory list. */
    suspend fun load(): List<SpottedEntry> = mutex.withLock { ensureLoaded() }

    suspend fun record(sighting: SpottedEntry) = mutex.withLock {
        val current = ensureLoaded()
        val next = recordSighting(current, sighting, maxEntries, maxSandbox)
        if (next == current) return@withLock
        write(next)
    }

    suspend fun remove(mint: String) = mutex.withLock {
        val current = ensureLoaded()
        val next = current.filterNot { it.mint == mint }
        if (next.size == current.size) return@withLock
        write(next)
    }

    suspend fun clear() = mutex.withLock {
        ensureLoaded()
        if (_entries.value.isEmpty()) return@withLock
        write(emptyList())
    }

    private suspend fun write(next: List<SpottedEntry>) {
        withContext(io) {
            file.replaceAtomically { it.writeText(ScouterJson.encodeToString(serializer, next)) }
            // Publish before returning to the caller's dispatcher, even if its UI just closed.
            _entries.value = next
        }
    }

    private suspend fun ensureLoaded(): List<SpottedEntry> {
        if (!loaded) {
            _entries.value = withContext(io) { read() }
            loaded = true
        }
        return _entries.value
    }

    private fun read(): List<SpottedEntry> =
        file.readHistory(serializer)
            .filter { it.mint.isNotBlank() }
            .sortedByDescending { it.lastSeenMillis }
            .distinctBy { it.mint } // every LazyColumn item needs a unique key
            .let { capSpotted(it, maxEntries, maxSandbox) }
}
