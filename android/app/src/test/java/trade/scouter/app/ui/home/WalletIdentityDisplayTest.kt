package trade.scouter.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class WalletIdentityDisplayTest {

    private val addr = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"

    @Test
    fun `display name prefers non-blank skr domain over shortened address`() {
        assertEquals("alice.skr", walletDisplayName(addr, "alice.skr"))
        assertEquals("alice.skr", walletDisplayName(addr, "  alice.skr  "))
        assertEquals("Ho5v…bjfU", walletDisplayName(addr, null))
        assertEquals("Ho5v…bjfU", walletDisplayName(addr, "   "))
    }

    @Test
    fun `monogram uses uppercased skr label prefix and falls back to address prefix`() {
        assertEquals("AL", walletMonogram(addr, "alice.skr"))
        assertEquals("X", walletMonogram(addr, "x.skr"))
        assertEquals("Ho", walletMonogram(addr, null))
        assertEquals("Ho", walletMonogram(addr, ".skr"))
        assertEquals("Ho", walletMonogram(addr, " "))
    }
}
