package trade.scouter.app.wallet

import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerConnectPresenter
import kotlinx.coroutines.CancellationException
import trade.scouter.app.lab.LabLog

/** What to show after a wallet call fails. [cancelled] is the user backing out: a note, not an error. */
data class WalletMessage(val text: String, val cancelled: Boolean = false)

const val WALLET_UNREACHABLE = "Couldn’t reach the wallet. Wait a moment and try again. If this is your first connection, open Seed Vault Wallet to finish setup."
const val WALLET_UNREACHABLE_OTHER = "Couldn't reach the wallet. Open your Solana wallet app once to finish setting it up, then try again."
const val WALLET_CANCELLED = "Cancelled in wallet."
const val WALLET_GENERIC = "Wallet error. Try again."
const val WALLET_NOT_FOUND = "No Solana wallet found on this phone."

/** Backing out, tapping Decline, or the session closing: all read as the user cancelling. */
val USER_CANCEL_CODES: Set<SeekerConnectException.Code> = setOf(
    SeekerConnectException.Code.SESSION_CLOSED,
    SeekerConnectException.Code.CANCELLED,
    SeekerConnectException.Code.AUTHORIZATION_DECLINED,
    SeekerConnectException.Code.REQUEST_DECLINED,
)

/**
 * Show cancellation and connection errors inline. Retrying a just-closed session can
 * report an association failure even when the wallet is already set up.
 */
class QuietCancelPresenter(private val inner: SeekerConnectPresenter) : SeekerConnectPresenter {
    override fun interactionStarted(cancel: () -> Unit): () -> Unit = inner.interactionStarted(cancel)

    override fun interactionFailed(error: SeekerConnectException) {
        if (error.code !in USER_CANCEL_CODES && error.code != SeekerConnectException.Code.ASSOCIATION_FAILED) {
            inner.interactionFailed(error)
        }
    }
}

/**
 * Plain message for a failed Seeker Connect call, keyed on [SeekerConnectException.code].
 *
 * Coroutine cancellation is rethrown, never mapped. `SESSION_CLOSED` (the user backing out of
 * the wallet's approve screen) is a [SeekerConnectException] that usually *wraps* a
 * [CancellationException]; it is not one itself, so it maps to [WALLET_CANCELLED].
 */
fun walletMessage(t: Throwable, kind: WalletKind = WalletKind.SEED_VAULT): WalletMessage {
    if (t is CancellationException) throw t
    return when ((t as? SeekerConnectException)?.code) {
        SeekerConnectException.Code.ASSOCIATION_FAILED -> WalletMessage(kind.unreachable)
        SeekerConnectException.Code.NO_WALLET_FOUND -> WalletMessage(WALLET_NOT_FOUND)
        in USER_CANCEL_CODES -> WalletMessage(WALLET_CANCELLED, cancelled = true)
        else -> WalletMessage(WALLET_GENERIC)
    }
}

/** Logs a wallet failure to logcat (tag `ScouterLab`, debug builds) with its Seeker Connect code. */
fun logWalletFailure(what: String, t: Throwable) {
    val code = (t as? SeekerConnectException)?.code?.name ?: t::class.qualifiedName
    LabLog.log("$what FAILED: code=$code (cause=${t.cause?.let { it::class.qualifiedName }})")
}
