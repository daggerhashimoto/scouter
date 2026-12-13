package trade.scouter.app.swap

import com.funkatronics.encoders.Base58
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class TxInspectorTest {

    private val taker = Base58.encodeToString(ByteArray(32) { (it + 11).toByte() })
    private val relayer = Base58.encodeToString(ByteArray(32) { (it + 77).toByte() })
    private val other = Base58.encodeToString(ByteArray(32) { (it + 99).toByte() })

    private fun buildTx(
        versioned: Boolean,
        versionByte: Int = 0x80,
        sigCount: Int = 1,
        numRequiredSigs: Int = 1,
        keys: List<String>,
        trailingPad: Int = 36,
    ): ByteArray = ByteArrayOutputStream().apply {
        write(sigCount)
        write(ByteArray(sigCount * 64))
        if (versioned) write(versionByte)
        write(numRequiredSigs)
        write(0) // numReadonlySigned
        write(0) // numReadonlyUnsigned
        write(keys.size)
        keys.forEach { write(Base58.decode(it)) }
        write(ByteArray(trailingPad))
    }.toByteArray()

    @Test
    fun `accepts valid v0 transaction with taker as fee payer`() {
        val tx = buildTx(versioned = true, keys = listOf(taker, other))
        assertTrue(TxInspector.verifyUnsignedSwap(tx, taker, gasless = false))
    }

    @Test
    fun `accepts valid legacy transaction with taker as fee payer`() {
        val tx = buildTx(versioned = false, keys = listOf(taker, other))
        assertTrue(TxInspector.verifyUnsignedSwap(tx, taker, gasless = false))
    }

    @Test
    fun `accepts gasless swap where relayer pays fee and taker is second required signer`() {
        val tx = buildTx(versioned = true, sigCount = 2, numRequiredSigs = 2, keys = listOf(relayer, taker, other))
        assertFalse(TxInspector.verifyUnsignedSwap(tx, taker, gasless = false))
        assertTrue(TxInspector.verifyUnsignedSwap(tx, taker, gasless = true))
    }

    @Test
    fun `rejects tampered fee payer and non-signer taker`() {
        val wrongPayer = buildTx(versioned = true, sigCount = 1, numRequiredSigs = 1, keys = listOf(relayer, taker))
        assertFalse(TxInspector.verifyUnsignedSwap(wrongPayer, taker, gasless = false))
        assertFalse(TxInspector.verifyUnsignedSwap(wrongPayer, taker, gasless = true))
    }

    @Test
    fun `rejects unsupported version, malformed lengths, and invalid taker`() {
        val badVersion = buildTx(versioned = true, versionByte = 0x81, keys = listOf(taker))
        assertFalse(TxInspector.verifyUnsignedSwap(badVersion, taker))
        assertFalse(TxInspector.verifyUnsignedSwap(ByteArray(10), taker))
        assertFalse(TxInspector.verifyUnsignedSwap(ByteArray(1_300), taker))
        val valid = buildTx(versioned = true, keys = listOf(taker))
        assertFalse(TxInspector.verifyUnsignedSwap(valid, "not-a-valid-base58-0OIl"))
    }
}
