package trade.scouter.app.ui.sandbox

import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.TokenExtractor
import trade.scouter.app.scanner.query

/** A made-up chat message or post. */
data class MockMessage(val author: String, val handle: String, val time: String, val text: String)

/** A highlighted token in a message: `[start, end)` in the text, and what the sheet resolves. */
data class TokenSpan(val start: Int, val end: Int, val detected: Detected) {
    val query: String get() = detected.query
}

/** Where to highlight [text]: every cashtag and mint [TokenExtractor] finds, in order. */
fun tokenSpans(text: String): List<TokenSpan> =
    TokenExtractor.find(text).map { TokenSpan(it.range.first, it.range.last + 1, it.detected) }

/** A Solana microcap trading at the time of writing (checked via the Worker on 2026-12-10). */
const val MICROCAP_MINT = "A8C3xuqscfmyLrte3VmTqrAq8kgMASius9AFNANwpump" // FWOG

/**
 * The planted fake: an unverified pump.fun token with the exact symbol `TSLAx` and name
 * "Tesla xStock". The Worker marks it COPYCAT and its Scouter check DANGER (about $16 liquidity).
 */
const val FAKE_TSLAX_MINT = "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump"

/** Fictional message. Identity, liquidity, ownership and prices are always checked live. */
internal const val SAMPLE_ADDRESS = "3a59bom116KYcvHZgRgNWfa67PhbeH1gr82YvUfX8gEZ"
internal const val SAMPLE_MESSAGE = "Is this the right address for \$SKR?\n$SAMPLE_ADDRESS"

/**
 * Mints for the live price chips under each message, keyed by [Detected.key]. Cashtags map to
 * the canonical mints on the Worker's built-in list; the sheet still resolves them live.
 */
val SANDBOX_MINTS: Map<String, String> = mapOf(
    "\$NVDAX" to "Xsc9qvGR1efVDFGLrVsmkzv3qi45LTBjeUKSPmx9qEh",
    "\$TSLAX" to "XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB",
    "\$BONK" to "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
    "\$JUP" to "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN",
    "\$WIF" to "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm",
    "\$FWOG" to MICROCAP_MINT,
    MICROCAP_MINT to MICROCAP_MINT,
    FAKE_TSLAX_MINT to FAKE_TSLAX_MINT,
)

/** The mint a detection's price chip shows, if any. */
fun Detected.sandboxMint(): String? = SANDBOX_MINTS[key]

val MOCK_CHAT: List<MockMessage> = listOf(
    MockMessage("Kai", "kai", "09:12", "gm. \$BONK holding up better than expected"),
    MockMessage("Mara", "mara", "09:14", "rotating a bit into \$NVDAx before earnings. stocks on Solana at 3am, what a time"),
    MockMessage("Dev", "dev0x", "09:15", "\$JUP and \$WIF both look heavy today"),
    MockMessage("Lena", "lena", "09:21", "small one I'm watching: \$FWOG\nCA $MICROCAP_MINT"),
    MockMessage(
        "Listing Bot",
        "fastlistings",
        "09:23",
        "NEW: \$TSLAx pool just opened, get in before it runs\nCA: $FAKE_TSLAX_MINT",
    ),
    MockMessage("Kai", "kai", "09:24", "that CA doesn't look like the real one. checking"),
)

val MOCK_FEED: List<MockMessage> = listOf(
    MockMessage("Chart Wizard", "chartwizard", "2m", "\$TSLAx tracking the stock nicely over the weekend. 24/7 markets hit different"),
    MockMessage("Sol Signals", "solsignals", "8m", "\$WIF \$BONK \$JUP: memes or infra, pick one"),
    MockMessage("Onchain Owl", "onchainowl", "21m", "Reminder: anyone can mint a token called \$TSLAx. Check the mint, not the ticker."),
    MockMessage("Airdrop Alpha", "airdropalpha_", "34m", "Official Tesla token is live. Grab it early:\n$FAKE_TSLAX_MINT"),
    MockMessage("Degen Diary", "degendiary", "1h", "\$NVDAx and \$FWOG in the same bag. balance."),
)

/** How the Sandbox groups its tokens. */
enum class SandboxGroup { VERIFIED, COPYCAT, XSTOCKS }

/**
 * A Sandbox tile. [query] is what a tap sends to the HUD, exactly like a tap on a highlighted token
 * in the mock chat: cashtags for the real tokens, the address for the planted fake. [icon] is the
 * logo the Worker's `/v1/resolve` returned for the mint (Jupiter's token CDN, checked 2026-12-11);
 * the HUD still resolves everything live.
 */
data class SandboxToken(
    val symbol: String,
    val name: String,
    val mint: String,
    val query: String,
    val group: SandboxGroup,
    val icon: String? = null,
)

private const val ICONS = "https://static.datapi.jup.ag/token-icons/"

val SANDBOX_TOKENS: List<SandboxToken> = listOf(
    SandboxToken("BONK", "Bonk", SANDBOX_MINTS.getValue("\$BONK"), "\$BONK", SandboxGroup.VERIFIED, ICONS + "7461f749f396872bdba0559323970190e22056d87f08792ce597c00f3c23a6d0.webp"),
    SandboxToken("JUP", "Jupiter", SANDBOX_MINTS.getValue("\$JUP"), "\$JUP", SandboxGroup.VERIFIED, ICONS + "12254fdd34fa9a0ad62075bd3872df61e28584f9519fe00c744b71b514d4c3d7.webp"),
    SandboxToken("WIF", "dogwifhat", SANDBOX_MINTS.getValue("\$WIF"), "\$WIF", SandboxGroup.VERIFIED, ICONS + "485a5bf35f136e6a00400c38e1f9a40dd1289c98bbe52eed6da47378f065c4bc.webp"),
    SandboxToken("FWOG", "FWOG", MICROCAP_MINT, MICROCAP_MINT, SandboxGroup.VERIFIED, ICONS + "66fb772dd7852fda741938eba4d0c3c697eb378a4869edb29f63c410e2a7893c.webp"),
    SandboxToken("TSLAx", "Tesla xStock", FAKE_TSLAX_MINT, FAKE_TSLAX_MINT, SandboxGroup.COPYCAT, ICONS + "7b0f8452b02078cbcf64cda7768cf208a4292ee6034c5d6b4fc3aced1709a0f1.webp"),
    SandboxToken("NVDAx", "NVIDIA xStock", SANDBOX_MINTS.getValue("\$NVDAX"), "\$NVDAx", SandboxGroup.XSTOCKS, ICONS + "5550a81a36c9cce2af5d8b738bcf665c7b4da250a4652dd025107a5d6f0b9458.webp"),
    SandboxToken("TSLAx", "Tesla xStock", SANDBOX_MINTS.getValue("\$TSLAX"), "\$TSLAx", SandboxGroup.XSTOCKS, ICONS + "e1d90902b191d70826c331e81dee1c19bf7d8884e436626153ff09397c36d278.webp"),
)
