package trade.scouter.app.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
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
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import trade.scouter.app.BuildConfig
import java.math.BigInteger

val ScouterJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
}

fun createHttpClient(): HttpClient = HttpClient(OkHttp) {
    expectSuccess = true // non-2xx throws ResponseException; its message carries status and body
    install(ContentNegotiation) { json(ScouterJson) }
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 30_000
    }
    defaultRequest { header(HttpHeaders.UserAgent, "Scouter-Android/${BuildConfig.VERSION_NAME}") }
}

/** Client for the Scouter Cloudflare Worker, which holds every upstream API key. */
class ScouterApi(private val client: HttpClient, private val baseUrl: String) {

    /** Raw `/v1/health` body, for connectivity checks. */
    suspend fun health(): String = client.get("$baseUrl/v1/health").bodyAsText()

    /** Jupiter swap order (quote + unsigned tx when [taker] is set) plus the Worker's fair-price check. */
    suspend fun swapOrder(inputMint: String, outputMint: String, amount: BigInteger, taker: String): SwapOrder =
        client.get("$baseUrl/v1/swap/order") {
            parameter("inputMint", inputMint)
            parameter("outputMint", outputMint)
            parameter("amount", amount.toString())
            parameter("taker", taker)
        }.body()

    /** Submits a wallet-signed order transaction through Jupiter `/execute`. */
    suspend fun swapExecute(signedTransaction: String, requestId: String): SwapExecution =
        client.post("$baseUrl/v1/swap/execute") {
            contentType(ContentType.Application.Json)
            setBody(SwapExecuteRequest(signedTransaction, requestId))
        }.body()
}
