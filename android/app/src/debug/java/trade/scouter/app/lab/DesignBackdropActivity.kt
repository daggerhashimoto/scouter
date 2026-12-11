package trade.scouter.app.lab

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
import trade.scouter.app.scanner.ScreenTokensHub
import trade.scouter.app.scanner.TokenExtractor
import trade.scouter.app.scanner.query
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.overlay.PillService
import trade.scouter.app.sheet.HudActions
import trade.scouter.app.sheet.HudContent
import trade.scouter.app.sheet.IntelState
import trade.scouter.app.sheet.SheetHost
import trade.scouter.app.sheet.TokenListState
import trade.scouter.app.ui.theme.GlassTone
import trade.scouter.app.ui.theme.Inter
import trade.scouter.app.ui.theme.ScouterTheme

/**
 * Debug-only design backdrop: a neutral, generic group-chat screen (no real app's branding) to
 * judge the pill, HUD and sheet over dark and light content. Exported so adb can drive it:
 *
 * ```
 * adb shell am start -n trade.scouter.app/.lab.DesignBackdropActivity \
 *   --ez light false --es screen set --es hud 'DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263'
 * ```
 * - `light`: light variant.
 * - `screen`: `jup`, `set` or `copycat` (`$JUP` and the fake TSLAx CA) publishes a fake on-screen
 *   token set to [ScreenTokensHub] (the pill reacts in either flavor); `clear` empties it.
 * - `hud`: comma-separated queries to open in the HUD; with `--ez sheet true`, the trade sheet.
 * - `copy`: `ca` or `message` puts the test CA or test message on the clipboard.
 * - `source`: the source package the HUD is opened for, e.g. `org.telegram.messenger` for the footer.
 * - `pill`: start the edge pill service (needs the overlay permission).
 * - `fixture`: `loading` draws the real HUD card in its loading state, frozen, over the chat.
 */
class DesignBackdropActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        val light = intent.getBooleanExtra(EXTRA_LIGHT, false)
        enableEdgeToEdge(
            statusBarStyle = if (light) SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) else SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = if (light) SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) else SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val fixture = intent.getStringExtra(EXTRA_FIXTURE)
        setContent {
            ScouterTheme {
                FakeChat(if (light) LightPalette else DarkPalette)
                // A fixed HUD state rendered by the real host and card, for states too brief to capture live.
                if (fixture == "loading") {
                    SheetHost(
                        expanded = false,
                        anchorY = (resources.displayMetrics.heightPixels * 0.40f).toInt(),
                        tone = GlassTone.Neutral,
                        onDismissed = ::finish,
                        hud = { HudContent(SheetRequest(Detected.Cashtag("BONK"), SheetRequest.SOURCE_SANDBOX), IntelState(resolving = true), TokenListState(), HudActions()) },
                        sheet = {},
                    )
                }
            }
        }
        if (savedInstanceState == null) schedule(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        schedule(intent)
    }

    private fun schedule(intent: Intent) {
        // The pill service isn't exported; this lets the harness start it from adb.
        if (intent.getBooleanExtra(EXTRA_PILL, false)) PillService.start(this)
        when (intent.getStringExtra(EXTRA_COPY)) {
            "ca" -> copy(TEST_CA)
            "message" -> copy(TEST_MESSAGE)
        }
        val source = intent.getStringExtra(EXTRA_SOURCE) ?: SheetRequest.SOURCE_SANDBOX
        when (intent.getStringExtra(EXTRA_SCREEN)) {
            "jup" -> handler.postDelayed({ publish(listOf(Detected.Cashtag("JUP"))) }, 900)
            "set" -> handler.postDelayed({ publish(TokenExtractor.extract(TEST_MESSAGE)) }, 900)
            // $JUP above a fake TSLAx CA: the copycat should lead the pill and turn it red.
            "copycat" -> handler.postDelayed({ publish(listOf(Detected.Cashtag("JUP"), Detected.Mint(TEST_CA))) }, 900)
            "clear" -> ScreenTokensHub.clear()
        }
        val hud = intent.getStringExtra(EXTRA_HUD)?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
        if (!hud.isNullOrEmpty()) {
            val asSheet = intent.getBooleanExtra(EXTRA_SHEET, false)
            handler.postDelayed({
                val next = if (asSheet && hud.size == 1) {
                    SheetActivity.intent(this, hud.single(), source)
                } else {
                    SheetActivity.tokensIntent(this, hud, source, anchorY = (resources.displayMetrics.heightPixels * 0.40f).toInt())
                }
                startActivity(next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }, 450)
        }
    }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Scouter test", text))
    }

    private fun publish(tokens: List<Detected>) {
        val capped = tokens.take(ScreenTokens.MAX_TOKENS)
        // A sandbox source: the pill shows the set, and Spotted logs a pick as Sandbox, not Telegram.
        ScreenTokensHub.publish(ScreenTokens(SheetRequest.SOURCE_SANDBOX, capped, capped, SystemClock.elapsedRealtime()))
        LabLog.log("Design: published ${capped.size} fake on-screen token(s): ${capped.joinToString { it.query.take(12) }}")
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_LIGHT = "light"
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_PILL = "pill"
        const val EXTRA_COPY = "copy"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_HUD = "hud"
        const val EXTRA_SHEET = "sheet"
        const val EXTRA_FIXTURE = "fixture"

        const val TEST_CA = "CDEHLCi63JF6PeaJkqP5cafhhWDTfcVA2R6Likojpump"
        const val TEST_MESSAGE = "gm \$JUP and \$WIF. new \$TSLAx CA: $TEST_CA"

        fun intent(context: Context, light: Boolean = false, screen: String? = null, hud: String? = null, sheet: Boolean = false): Intent =
            Intent(context, DesignBackdropActivity::class.java)
                .putExtra(EXTRA_LIGHT, light)
                .putExtra(EXTRA_SHEET, sheet)
                .apply {
                    screen?.let { putExtra(EXTRA_SCREEN, it) }
                    hud?.let { putExtra(EXTRA_HUD, it) }
                }
    }
}

private data class ChatPalette(
    val background: Color,
    val bar: Color,
    val incoming: Color,
    val outgoing: Color,
    val text: Color,
    val muted: Color,
    val placeholder: Color,
)

private val DarkPalette = ChatPalette(
    background = Color(0xFF0E1116),
    bar = Color(0xFF151A21),
    incoming = Color(0xFF1C222B),
    outgoing = Color(0xFF233041),
    text = Color(0xFFE6E9EE),
    muted = Color(0xFF8B94A1),
    placeholder = Color(0xFF2A313B),
)

private val LightPalette = ChatPalette(
    background = Color(0xFFECEFF3),
    bar = Color(0xFFFFFFFF),
    incoming = Color(0xFFFFFFFF),
    outgoing = Color(0xFFD9E8FF),
    text = Color(0xFF14171C),
    muted = Color(0xFF6B7380),
    placeholder = Color(0xFFDCE1E8),
)

@Composable
private fun FakeChat(c: ChatPalette) {
    Column(Modifier.fillMaxSize().background(c.background)) {
        Row(
            Modifier.fillMaxWidth().background(c.bar).windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(38.dp).background(c.placeholder, CircleShape), contentAlignment = Alignment.Center) {
                Text("MC", color = c.muted, fontFamily = Inter, fontSize = 13.sp)
            }
            Spacer(Modifier.size(12.dp))
            Column {
                Text("Market Chat", color = c.text, fontFamily = Inter, fontSize = 17.sp)
                Text("214 members", color = c.muted, fontFamily = Inter, fontSize = 13.sp)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
        ) {
            Placeholder(c, incoming = true, lines = listOf(0.7f, 0.45f))
            Placeholder(c, incoming = false, lines = listOf(0.5f))
            TextBubble(c, "anyone watching \$BONK today?", incoming = true)
            Placeholder(c, incoming = true, lines = listOf(0.62f, 0.38f))
            TextBubble(c, DesignBackdropActivity.TEST_MESSAGE, incoming = true)
            Placeholder(c, incoming = false, lines = listOf(0.55f, 0.3f))
            Placeholder(c, incoming = true, lines = listOf(0.66f))
            Placeholder(c, incoming = true, lines = listOf(0.4f, 0.58f, 0.3f))
            Placeholder(c, incoming = false, lines = listOf(0.35f))
        }
        Row(
            Modifier.fillMaxWidth().background(c.bar).windowInsetsPadding(WindowInsets.navigationBars).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).height(40.dp).background(c.placeholder.copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                Text("Message", color = c.muted, fontFamily = Inter, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun Placeholder(c: ChatPalette, incoming: Boolean, lines: List<Float>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (incoming) Arrangement.Start else Arrangement.End) {
        Column(
            Modifier.widthIn(max = 280.dp).fillMaxWidth(0.72f).background(if (incoming) c.incoming else c.outgoing, RoundedCornerShape(16.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            lines.forEach { Box(Modifier.fillMaxWidth((it / 0.72f).coerceAtMost(1f)).height(9.dp).background(c.placeholder, CircleShape)) }
        }
    }
}

@Composable
private fun TextBubble(c: ChatPalette, text: String, incoming: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (incoming) Arrangement.Start else Arrangement.End) {
        Text(
            text,
            Modifier.widthIn(max = 300.dp).background(if (incoming) c.incoming else c.outgoing, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            color = c.text,
            fontFamily = Inter,
            fontSize = 15.sp,
            lineHeight = 20.sp,
        )
    }
}
