package trade.scouter.app.wallet

import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerConnectException.Code
import com.solanamobile.seekerconnect.WalletAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WalletKindTest {
    @Test
    fun `only the certified Seeker wallet is called Seed Vault`() {
        assertEquals(WalletKind.SEED_VAULT, WalletKind.of(WalletAvailability.CERTIFIED))
        assertEquals(WalletKind.OTHER, WalletKind.of(WalletAvailability.OTHER))
        assertEquals(WalletKind.OTHER, WalletKind.of(WalletAvailability.NONE))
    }

    @Test
    fun `labels off a Seeker never promise Seed Vault or a Seeker`() {
        val k = WalletKind.OTHER
        listOf(k.action, k.subject, k.signWith, k.connectPrompt, k.connectedCaption, k.unreachable).forEach {
            assertFalse(it, it.contains("Seed Vault") || it.contains("Seeker"))
        }
    }

    @Test
    fun `an unreachable wallet gets the message for its kind`() {
        val e = SeekerConnectException(Code.ASSOCIATION_FAILED, "no association", null)
        assertEquals(WALLET_UNREACHABLE, walletMessage(e).text)
        assertEquals(WALLET_UNREACHABLE, walletMessage(e, WalletKind.SEED_VAULT).text)
        assertEquals(WALLET_UNREACHABLE_OTHER, walletMessage(e, WalletKind.OTHER).text)
    }
}
