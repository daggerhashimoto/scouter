package trade.scouter.app.swap

import com.funkatronics.encoders.Base58

/**
 * Lightweight client-side Solana wire transaction sanity check run before handing raw bytes
 * from the Worker/Jupiter to Seed Vault for signing.
 *
 * Parses both legacy and versioned (v0) transaction envelopes:
 *   [compact-u16 sigCount] [sigCount * 64-byte signature slots] [message]
 *   v0 message: [0x80 | version] [numRequiredSigs, numReadonlySigned, numReadonlyUnsigned]
 *               [compact-u16 accountKeyCount] [accountKeyCount * 32-byte pubkeys] ...
 *
 * Verifies:
 *   - Valid wire framing (lengths stay in bounds, <= 1232 bytes max Solana packet size)
 *   - At least 1 signature slot matching `numRequiredSignatures`
 *   - The user's `taker` public key is present in the required signers (specifically `accountKeys[0]`
 *     as fee payer on non-gasless swaps, or among `accountKeys[0 until numRequiredSigs]` on gasless swaps).
 */
object TxInspector {

    private const val MAX_TX_BYTES = 1_232
    private const val SIG_BYTES = 64
    private const val PUBKEY_BYTES = 32

    fun verifyUnsignedSwap(rawTx: ByteArray, takerAddress: String, gasless: Boolean = false): Boolean {
        if (rawTx.size < 100 || rawTx.size > MAX_TX_BYTES) return false
        val takerBytes = runCatching { Base58.decode(takerAddress) }.getOrNull() ?: return false
        if (takerBytes.size != PUBKEY_BYTES) return false

        var cursor = 0
        val (sigCount, nextAfterSigCount) = readShortVec(rawTx, cursor) ?: return false
        if (sigCount !in 1..16) return false
        cursor = nextAfterSigCount + sigCount * SIG_BYTES
        if (cursor >= rawTx.size) return false

        // Versioned transactions set high bit (0x80) on the first message byte.
        val firstMsgByte = rawTx[cursor].toInt() and 0xFF
        if ((firstMsgByte and 0x80) != 0) {
            val version = firstMsgByte and 0x7F
            if (version != 0) return false // only v0 is defined on Solana mainnet
            cursor++
        }
        // Message header: 3 bytes (numRequiredSignatures, numReadonlySigned, numReadonlyUnsigned).
        if (cursor + 3 >= rawTx.size) return false
        val numRequiredSigs = rawTx[cursor].toInt() and 0xFF
        if (numRequiredSigs !in 1..sigCount) return false
        cursor += 3

        // Static account keys: compact-u16 count followed by count * 32 bytes.
        val (keyCount, nextAfterKeyCount) = readShortVec(rawTx, cursor) ?: return false
        if (keyCount < numRequiredSigs || keyCount > 64) return false
        cursor = nextAfterKeyCount
        if (cursor + keyCount * PUBKEY_BYTES > rawTx.size) return false

        val feePayerMatches = sliceEquals(rawTx, cursor, takerBytes)
        if (!gasless) return feePayerMatches
        for (i in 0 until numRequiredSigs) {
            if (sliceEquals(rawTx, cursor + i * PUBKEY_BYTES, takerBytes)) return true
        }
        return false
    }

    private fun readShortVec(bytes: ByteArray, offset: Int): Pair<Int, Int>? {
        var value = 0
        var shift = 0
        var i = offset
        for (step in 0 until 3) {
            if (i >= bytes.size) return null
            val b = bytes[i++].toInt() and 0xFF
            value = value or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) return value to i
            shift += 7
        }
        return null
    }

    private fun sliceEquals(haystack: ByteArray, offset: Int, needle: ByteArray): Boolean {
        for (i in needle.indices) {
            if (haystack[offset + i] != needle[i]) return false
        }
        return true
    }
}
