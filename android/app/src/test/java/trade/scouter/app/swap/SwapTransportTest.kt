package trade.scouter.app.swap

import com.funkatronics.encoders.Base58
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import trade.scouter.app.data.ScouterApi
import trade.scouter.app.data.SwapOrder
import trade.scouter.app.data.createHttpClient
import java.math.BigDecimal
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.encoding.Base64

/** Exercise the production HTTP engine and serializer against loopback only, using inert bytes. */
class SwapTransportTest {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val client = createHttpClient()
    private val api = ScouterApi(client, "http://127.0.0.1:${server.address.port}")
    private val calls = AtomicInteger()
    private val publicQuotes = AtomicInteger()
    private val preparations = AtomicInteger()
    @Volatile private var status = 200
    @Volatile private var orderError: String? = null
    @Volatile private var result = """{"status":"Success","code":0,"signature":"fixture"}"""
    private val sol = QuoteAsset.SOL.asset
    private val usdc = QuoteAsset.USDC.asset
    private val walletA = "6tZT9AUcQn4iHMH79YZEXSy55kDLQ4VbA3PMtfLVNsFX"
    private val walletB = "7pt9tkctJPK7PPNQJ77GKg8ZffSF6QxoMiCFYHxrtaCj"
    private val validTxBase64 = Base64.encode(syntheticV0Tx(walletA))
    private val quote = SwapTicket(
        Side.BUY, usdc, sol, usdc, BigDecimal.ONE, 1.0,
        SwapOrder(inputMint = sol.mint, outputMint = usdc.mint, inAmount = "100", outAmount = "80"),
    )
    private val signer = TransactionSigner { it }

    private fun syntheticV0Tx(feePayer: String): ByteArray {
        val payer = Base58.decode(feePayer)
        return ByteArray(1 + 64 + 1 + 3 + 1 + 32 + 32 + 1).apply {
            this[0] = 1 // 1 signature slot
            // 64 zero signature bytes [1..64]
            this[65] = 0x80.toByte() // v0 message prefix
            this[66] = 1 // numRequiredSignatures
            this[67] = 0 // numReadonlySigned
            this[68] = 0 // numReadonlyUnsigned
            this[69] = 1 // 1 static account key
            payer.copyInto(this, destinationOffset = 70)
        }
    }

    @Before fun start() {
        server.createContext("/v1/swap/") { call ->
            call.requestBody.use { it.readBytes() }
            val order = call.requestURI.path.endsWith("/order")
            val response = if (order && !call.requestURI.rawQuery.contains("taker=")) {
                publicQuotes.incrementAndGet()
                """{"inputMint":"${sol.mint}","outputMint":"${usdc.mint}","inAmount":"100","outAmount":"80"}"""
            } else if (order) {
                preparations.incrementAndGet()
                orderError ?: """{"inputMint":"${sol.mint}","outputMint":"${usdc.mint}","inAmount":"100","outAmount":"80","transaction":"$validTxBase64","requestId":"test"}"""
            } else {
                calls.incrementAndGet()
                result
            }
            val bytes = response.toByteArray()
            call.responseHeaders.add("Content-Type", "application/json")
            call.sendResponseHeaders(if (order) 200 else status, bytes.size.toLong())
            call.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After fun stop() {
        server.stop(0)
        client.close()
    }

    @Test fun `a valid response produces one receipt from one submission`() = runBlocking {
        val executor = SeedVaultExecutor(api, walletA, signer)
        val receipt = executor.execute(executor.prepare(quote))
        assertEquals("fixture", receipt.signature)
        assertEquals(1, calls.get())
    }

    @Test fun `a transaction whose fee payer does not match the taker is rejected before signing`() = runBlocking {
        val signCalls = AtomicInteger()
        val tampered = Base64.encode(syntheticV0Tx(walletB))
        orderError = """{"inputMint":"${sol.mint}","outputMint":"${usdc.mint}","inAmount":"100","outAmount":"80","transaction":"$tampered","requestId":"test"}"""
        val executor = SeedVaultExecutor(api, walletA, TransactionSigner { signCalls.incrementAndGet(); it })
        val prepared = executor.prepare(quote)
        val failure = runCatching { executor.execute(prepared) }.exceptionOrNull()
        assertTrue(failure is SwapFailure && failure.problem == SwapProblem.CHECK_WALLET)
        assertEquals(0, signCalls.get())
        assertEquals(0, calls.get())
    }

    @Test fun `practice quotes and receipts never invoke a wallet even if callbacks are replayed`() = runBlocking {
        val signCalls = AtomicInteger()
        val directory = kotlin.io.path.createTempDirectory("scouter-practice").toFile()
        try {
            val store = PaperFillStore(directory.resolve("paper.json"))
            val paper = PaperExecutor(store)
            val tokens = trade.scouter.app.scanner.TokenExtractor.extract("\$USDC ${usdc.mint}")
            for (source in listOf("sandbox", "sandbox-history")) {
                val request = trade.scouter.app.sheet.SheetRequest.of(tokens, source).copy(token = tokens.last())
                val order = api.swapOrder(sol.mint, usdc.mint, 100.toBigInteger())
                val ticket = quote.copy(order = order, practice = request.practice)
                assertTrue(ticket.matchesOrder(100.toBigInteger()))
                assertTrue(paper.execute(paper.prepare(ticket)).paper)
                val live = SeedVaultExecutor(api, walletA, TransactionSigner { signCalls.incrementAndGet(); it })
                assertTrue(runCatching { live.prepare(ticket) }.exceptionOrNull() is SwapFailure)
                val replay = ticket.copy(preparedFor = walletA, order = order.copy(transaction = validTxBase64, requestId = "fixture"))
                assertTrue(runCatching { live.execute(replay) }.exceptionOrNull() is SwapFailure)
            }
            assertEquals(2, store.all().count { it.paper && it.signature == null })
            assertEquals(2, publicQuotes.get())
            assertEquals(0, preparations.get())
            assertEquals(0, signCalls.get())
            assertEquals(0, calls.get())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun `an account change before signing or a different prepared mint aborts the order`() = runBlocking {
        var active = walletA
        val live = SeedVaultExecutor(api, active, TransactionSigner { error("no signing") }, activeWallet = { active })
        val prepared = live.prepare(quote)
        active = walletB
        assertTrue(runCatching { live.execute(prepared) }.exceptionOrNull() is SwapFailure)
        active = walletA
        orderError = """{"inputMint":"${sol.mint}","outputMint":"wrong","inAmount":"100","outAmount":"80","transaction":"$validTxBase64","requestId":"test"}"""
        assertTrue(runCatching { live.prepare(quote) }.exceptionOrNull() is SwapFailure)
        assertEquals(0, calls.get())
    }

    @Test fun `wallet-specific order failures distinguish fees from route problems before any approval`() = runBlocking {
        val executor = SeedVaultExecutor(api, walletA, TransactionSigner { error("Signing must not start") })
        suspend fun rejection(router: String, code: Int): SwapProblem {
            orderError = """{"router":"$router","errorCode":$code,"transaction":""}"""
            val failure = runCatching { executor.prepare(quote) }.exceptionOrNull() as SwapFailure
            return failure.problem
        }
        val funds = rejection("metis", 1)
        val gas = rejection("metis", 2)
        assertTrue(gas != funds)
        assertTrue(gas.message.contains("SOL"))
        assertTrue(rejection("dflow", 3).message.contains("gasless"))
        assertTrue(rejection("jupiterz", 2).message.contains("token account"))
        assertEquals(SwapProblem.RETRY, rejection("jupiterz", 3))
        assertEquals(0, calls.get())
    }

    @Test fun `a request timeout must never replay signed bytes`() = runBlocking {
        status = 408
        result = "{}"
        val executor = SeedVaultExecutor(api, walletA, signer)
        val ticket = executor.prepare(quote)
        val failure = runCatching { executor.execute(ticket) }.exceptionOrNull()
        assertEquals(1, calls.get())
        assertTrue(failure is SwapFailure && failure.problem == SwapProblem.UNKNOWN_RESULT)
    }

    @Test fun `a wallet change during approval prevents submission`() = runBlocking {
        var active = walletA
        val signer = TransactionSigner { active = walletB; it }
        val executor = SeedVaultExecutor(api, walletA, signer, activeWallet = { active })
        val prepared = executor.prepare(quote)
        val failure = runCatching { executor.execute(prepared) }.exceptionOrNull()
        assertTrue(failure is SwapFailure && failure.problem == SwapProblem.CHECK_WALLET)
        assertEquals(0, calls.get())
    }

    @Test fun `a MAX amount from another account cannot be prepared`() = runBlocking {
        val executor = SeedVaultExecutor(api, walletB, signer)
        val failure = runCatching { executor.prepare(quote.copy(maxWallet = walletA)) }.exceptionOrNull()
        assertTrue(failure is SwapFailure && failure.problem == SwapProblem.CHECK_WALLET)
        assertEquals(0, calls.get())
    }

    @Test fun `a malformed reported amount cannot fall back to a quote`() = runBlocking {
        result = """{"status":"Success","code":0,"signature":"fixture","outputAmountResult":"??"}"""
        val executor = SeedVaultExecutor(api, walletA, signer)
        val ticket = executor.prepare(quote)
        val failure = runCatching { executor.execute(ticket) }.exceptionOrNull()
        assertTrue(failure is SwapFailure && failure.problem == SwapProblem.UNKNOWN_RESULT)
        assertEquals(1, calls.get())
    }

    @Test fun `a broken response is ambiguous and cannot produce a receipt`() = runBlocking {
        result = "invalid"
        val executor = SeedVaultExecutor(api, walletA, signer)
        val ticket = executor.prepare(quote)
        val failure = runCatching { executor.execute(ticket) }.exceptionOrNull()
        assertEquals(1, calls.get())
        assertTrue(failure is SwapFailure && failure.problem == SwapProblem.UNKNOWN_RESULT)
    }
}
