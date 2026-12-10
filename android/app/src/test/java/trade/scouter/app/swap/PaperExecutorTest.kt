package trade.scouter.app.swap

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import trade.scouter.app.data.ScouterJson
import trade.scouter.app.data.SwapOrder
import java.io.File
import java.math.BigDecimal

class PaperExecutorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val usdc = QuoteAsset.USDC.asset
    private val sol = QuoteAsset.SOL.asset

    /** The live SOL→USDC quote fixture, as a $1 "sell SOL" ticket (SOL is the token here). */
    private fun ticket(order: SwapOrder = fixtureOrder()) =
        SwapTicket(Side.SELL, token = sol, input = sol, output = usdc, usd = BigDecimal.ONE, tokenPriceUsd = 59.17, order = order)

    private fun fixtureOrder(): SwapOrder =
        ScouterJson.decodeFromString(checkNotNull(javaClass.getResource("/fixtures/order_quote.json")).readText())

    @Test
    fun `records the quote as a simulated fill and persists it`() = runTest {
        val file = File(tmp.root, "paper_fills.json")
        val io = StandardTestDispatcher(testScheduler)
        val executor = PaperExecutor(PaperFillStore(file, io), clock = { 1_765_400_000_000 }, newId = { "fill-1" })
        val t = ticket()

        assertSame(t, executor.prepare(t)) // paper fills exactly what was quoted
        val receipt = executor.execute(t)

        assertTrue(receipt.paper)
        assertNull(receipt.signature)
        assertEquals("fill-1", receipt.id)
        assertEquals(Side.SELL, receipt.side)
        assertEquals("12000000", receipt.inAmount)
        assertEquals("711624", receipt.outAmount)
        assertEquals(1_765_400_000_000, receipt.timeMillis)
        assertEquals("metis", receipt.router)
        // inUsdValue 0.71148… for 0.012 SOL → about $59.29 per SOL.
        assertEquals(59.29, checkNotNull(receipt.fillPriceUsd), 0.01)

        val reloaded = PaperFillStore(file, io).all()
        assertEquals(listOf(receipt), reloaded)
    }

    @Test
    fun `appends in order and keeps only the newest fills`() = runTest {
        val io = StandardTestDispatcher(testScheduler)
        val store = PaperFillStore(File(tmp.root, "fills.json"), io, maxFills = 2)
        var n = 0
        val executor = PaperExecutor(store, clock = { 0 }, newId = { "f${++n}" })
        repeat(3) { executor.execute(ticket()) }
        assertEquals(listOf("f2", "f3"), store.all().map { it.id })
    }

    @Test
    fun `a corrupt file reads as empty and is replaced on the next fill`() = runTest {
        val file = File(tmp.root, "fills.json").apply { writeText("{not json") }
        val store = PaperFillStore(file, StandardTestDispatcher(testScheduler))
        assertEquals(emptyList<SwapReceipt>(), store.all())
        PaperExecutor(store).execute(ticket())
        assertEquals(1, store.all().size)
    }

    @Test
    fun `a quote without amounts is refused`() = runTest {
        val store = PaperFillStore(File(tmp.root, "fills.json"), StandardTestDispatcher(testScheduler))
        try {
            PaperExecutor(store).execute(ticket(SwapOrder()))
            fail("expected SwapFailure")
        } catch (e: SwapFailure) {
            assertEquals(SwapProblem.RETRY, e.problem)
        }
        assertEquals(0, store.all().size)
    }
}
