package trade.scouter.app.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import okhttp3.RequestBody
import okio.BufferedSink
import trade.scouter.app.BuildConfig
import java.math.BigInteger

val ScouterJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
    coerceInputValues = true // an unknown enum value or a null for a defaulted field falls back to the default
}

fun createHttpClient(): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            addInterceptor { chain ->
                val request = chain.request()
                val body = request.body
                if (request.method != "POST" || body == null || !request.url.encodedPath.endsWith("/swap/execute")) {
                    return@addInterceptor chain.proceed(request)
                }
                // OkHttp can replay an ordinary buffered POST after e.g. HTTP 408.
                val signed = object : RequestBody() {
                    override fun isOneShot() = true
                    override fun contentType() = body.contentType()
                    override fun contentLength() = body.contentLength()
                    override fun writeTo(sink: BufferedSink) = body.writeTo(sink)
                }
                chain.proceed(request.newBuilder().post(signed).build())
            }
        }
    }
    expectSuccess = true // non-2xx throws ResponseException; its message carries status and body
    install(ContentNegotiation) { json(ScouterJson) }
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        socketTimeoutMillis = 30_000
        requestTimeoutMillis = 30_000
    }
    defaultRequest { header(HttpHeaders.UserAgent, "Scouter-Android/${BuildConfig.VERSION_NAME}") }
}

/**
 * A non-2xx Worker answer, decoded from its `{ "error": { "code", "message" } }` body.
 * [code] is the Worker's code (`BAD_REQUEST`, `RATE_LIMITED`, `UPSTREAM_JUPITER_REJECTED`, ...),
 * or `HTTP_<status>` when the body isn't the documented shape.
 */
class WorkerException(val status: Int, val code: String, message: String) : Exception("$status $code: $message")

/** Client for the Scouter Cloudflare Worker, which holds every upstream API key. */
class ScouterApi(private val client: HttpClient, private val baseUrl: String) {

    /** Raw `/v1/health` body, for connectivity checks. */
    suspend fun health(): String = call { client.get("$baseUrl/v1/health").bodyAsText() }

    /** Ranks candidates for a `$TICKER` (the `$` is optional and dropped here) or a mint. */
    suspend fun resolve(query: String): ResolveResponse = call {
        client.get("$baseUrl/v1/resolve") { parameter("q", query.removePrefix("$")) }.body()
    }

    /**
     * Up to [MAX_RESOLVE_BATCH] resolves in one request (one hit on the Worker's rate limit).
     * Results come back in [queries] order; a failed item has an error instead of a result.
     */
    suspend fun resolveBatch(queries: List<String>): ResolveBatchResponse = call {
        require(queries.size in 1..MAX_RESOLVE_BATCH) { "1..$MAX_RESOLVE_BATCH queries" }
        require(queries.none { ',' in it }) { "queries must not contain commas" }
        client.get("$baseUrl/v1/resolve/batch") { parameter("q", queries.joinToString(",") { it.removePrefix("$") }) }.body()
    }

    /**
     * HUD payload for one token; [timeframe] is one of `5m`, `15m`, `1h`, `4h`, `1d`, `1w`, `1mo`.
     * The Worker builds `1w`/`1mo` from daily candles; the payload's `timeframes` lists the ones
     * this token offers.
     */
    suspend fun token(mint: String, timeframe: String? = null): TokenHud = call {
        client.get("$baseUrl/v1/token/${mint.encodeURLPathPart()}") { parameter("tf", timeframe) }.body()
    }

    /** USD spot prices for 1–[MAX_PRICE_MINTS] mints. Split longer lists with [priceBatches]. */
    suspend fun prices(mints: Collection<String>): PricesResponse = call {
        val distinct = mints.distinct()
        require(distinct.size in 1..MAX_PRICE_MINTS) { "1..$MAX_PRICE_MINTS mints" }
        client.get("$baseUrl/v1/prices") { parameter("mints", distinct.joinToString(",")) }.body()
    }

    /**
     * "Your bag": [address]'s balances and P&L for up to [MAX_WALLET_MINTS] [mints] (Analyst only;
     * `available: false` otherwise). The address goes in the path; never log the URL or this call's exceptions' messages.
     */
    suspend fun wallet(address: String, mints: Collection<String>): WalletResponse = call {
        client.get("$baseUrl/v1/wallet/${address.encodeURLPathPart()}") {
            val distinct = mints.distinct().take(MAX_WALLET_MINTS)
            if (distinct.isNotEmpty()) parameter("mints", distinct.joinToString(","))
        }.body()
    }

    /**
     * Seeker identity: Seeker Genesis Token (SGT) ownership + primary `.skr` domain.
     * The address goes in the path; never log the URL or this call's exceptions' messages.
     */
    suspend fun identity(address: String): WalletIdentityResponse = call {
        client.get("$baseUrl/v1/identity/${address.encodeURLPathPart()}").body()
    }

    /**
     * Jupiter swap order plus the Worker's fair-price check. Without [taker] it is a quote only
     * (`transaction` is null); with it, the order carries the unsigned transaction to sign.
     */
    suspend fun swapOrder(inputMint: String, outputMint: String, amount: BigInteger, taker: String? = null): SwapOrder = call {
        client.get("$baseUrl/v1/swap/order") {
            parameter("inputMint", inputMint)
            parameter("outputMint", outputMint)
            parameter("amount", amount.toString())
            parameter("taker", taker) // a null value adds no parameter
        }.body()
    }

    /** Submits a wallet-signed order transaction through Jupiter `/execute`. */
    suspend fun swapExecute(signedTransaction: String, requestId: String): SwapExecution = call {
        client.post("$baseUrl/v1/swap/execute") {
            contentType(ContentType.Application.Json)
            setBody(SwapExecuteRequest(signedTransaction, requestId))
        }.body()
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: ResponseException) {
        throw e.toWorkerException()
    }
}

/** `/v1/resolve/batch` accepts at most this many items per call (worker/API.md). */
const val MAX_RESOLVE_BATCH = 8

/** `/v1/wallet` accepts at most this many mints per call (worker/API.md). */
const val MAX_WALLET_MINTS = 10

/** `/v1/prices` accepts at most this many mints per call (worker/API.md). */
const val MAX_PRICE_MINTS = 30

/** Distinct, non-empty batches of at most [size] mints, in order. No batches for no mints (0 mints is a 400). */
fun priceBatches(mints: Collection<String>, size: Int = MAX_PRICE_MINTS): List<List<String>> = mints.distinct().chunked(size)

private suspend fun ResponseException.toWorkerException(): WorkerException {
    val status = response.status.value
    val text = try {
        response.bodyAsText()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ""
    }
    return parseWorkerError(status, text)
}

/** Decodes a Worker error body; falls back to `HTTP_<status>` for anything else (e.g. a Cloudflare page). */
fun parseWorkerError(status: Int, body: String): WorkerException {
    val detail = runCatching { ScouterJson.decodeFromString<ApiErrorBody>(body).error }.getOrNull()
    return WorkerException(status, detail?.code ?: "HTTP_$status", detail?.message ?: "")
}
