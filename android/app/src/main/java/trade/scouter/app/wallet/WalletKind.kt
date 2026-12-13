package trade.scouter.app.wallet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solanamobile.seekerconnect.WalletAvailability
import trade.scouter.app.ScouterApp

/**
 * Which wallet answers Seeker Connect on this phone, and how the app names it. On a Seeker that's
 * Seed Vault Wallet (Seeker Connect reports it as CERTIFIED). On any other Android phone it's
 * whichever Mobile Wallet Adapter wallet is installed (Phantom, Solflare…), so the app says
 * "wallet" instead of promising Seed Vault.
 */
enum class WalletKind(
    /** Prefix on the swap button: "Seed Vault · Swap $5 USDC → JUP". */
    val action: String,
    /** Subject in running text: "Seed Vault swaps real funds from …". */
    val subject: String,
    /** The confirm dialog's button. */
    val signWith: String,
    /** Home's wallet card, before connecting. */
    val connectPrompt: String,
    /** Home's wallet card, under the connected address. */
    val connectedCaption: String,
    /** When the wallet can't be reached (MWA association failed). */
    val unreachable: String,
) {
    SEED_VAULT(
        action = "Seed Vault",
        subject = "Seed Vault",
        signWith = "Sign with Seed Vault",
        connectPrompt = "Connect your Seeker wallet to sign in and swap.",
        connectedCaption = "Seeker wallet",
        unreachable = WALLET_UNREACHABLE,
    ),
    OTHER(
        action = "Wallet",
        subject = "Your wallet",
        signWith = "Sign with wallet",
        connectPrompt = "Connect a Solana wallet to sign in and swap.",
        connectedCaption = "Solana wallet",
        unreachable = WALLET_UNREACHABLE_OTHER,
    );

    companion object {
        /** NONE reads as OTHER: Connect then says no wallet was found. */
        fun of(availability: WalletAvailability): WalletKind =
            if (availability == WalletAvailability.CERTIFIED) SEED_VAULT else OTHER
    }
}

/** The wallet kind for the screens below; ScouterTheme provides it through [ProvideWalletKind]. */
val LocalWalletKind = staticCompositionLocalOf { WalletKind.SEED_VAULT }

/**
 * Provides [LocalWalletKind] from the app's Seeker Connect check, read again on every resume: a
 * wallet installed or removed while Scouter was in the background changes the answer. Previews
 * (no [ScouterApp]) keep the Seed Vault default.
 */
@Composable
fun ProvideWalletKind(content: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext as? ScouterApp
    val kind = if (app != null) {
        val state by app.walletKindFlow.collectAsStateWithLifecycle()
        LifecycleResumeEffect(app) {
            app.refreshWalletKind()
            onPauseOrDispose {}
        }
        state
    } else {
        WalletKind.SEED_VAULT
    }
    CompositionLocalProvider(LocalWalletKind provides kind, content = content)
}
