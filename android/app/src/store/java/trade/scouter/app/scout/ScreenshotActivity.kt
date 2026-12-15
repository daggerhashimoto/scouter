package trade.scouter.app.scout

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.components.obsidianBackdrop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import trade.scouter.app.scanner.Detected
import trade.scouter.app.sheet.SheetActivity
import trade.scouter.app.sheet.SheetRequest
import trade.scouter.app.ui.theme.ScouterTheme

/** The public image endpoint only opens a local review. A tap sends checked queries to the private sheet. */
class ScreenshotActivity : ComponentActivity() {
    private val review: ScreenshotViewModel by viewModels()

    private val result = registerForActivityResult(StartActivityForResult()) {
        if (it.resultCode != SheetActivity.EDIT_SCREENSHOT) finish() else review.showingResults = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        review.open(singleSharedImage(intent), restored = savedInstanceState != null)
        setContent {
            ScouterTheme {
                Box(Modifier.fillMaxSize().obsidianBackdrop()) {
                    val backdrop = if (review.showingResults) Modifier.alpha(.32f).blur(18.dp) else Modifier
                    Box(backdrop) {
                        ScreenshotReview(
                            state = review.state,
                            onToggle = review::toggle,
                            onSwapReading = review::swapReading,
                            onFocus = review::focus,
                            onSwitchMode = review::switchMode,
                            onManual = { text ->
                                review.showingResults = true
                                result.launch(SheetActivity.textIntent(this@ScreenshotActivity, text, SheetRequest.SOURCE_SEARCH))
                            },
                            onScout = {
                                val queries = review.queries()
                                if (queries.isNotEmpty() && !isFinishing && !review.showingResults) {
                                    review.showingResults = true
                                    result.launch(SheetActivity.tokensIntent(this@ScreenshotActivity, queries, SheetRequest.SOURCE_SCREENSHOT))
                                }
                            },
                            onPick = rememberScreenshotPicker { finish() },
                            onClose = ::finish,
                        )
                    }
                }
            }
        }
    }
}

internal sealed interface CaptureState {
    data object Reading : CaptureState
    data object Unreadable : CaptureState
    data object Expired : CaptureState
    data class Review(
        val bitmap: Bitmap,
        val tokens: List<Detected>,
        val bounds: Map<String, Rect> = emptyMap(),
        val unreadableAddress: Boolean = false,
        val limited: Boolean = false,
        val checked: Set<String> = initialSelection(tokens),
        val focused: String? = checked.firstOrNull() ?: tokens.firstOrNull()?.key,
        val batch: Boolean = false,
        val otherReadings: Map<String, Detected.Cashtag> = emptyMap(),
    ) : CaptureState {
        /** Keep the highlight and selection attached to the word when its reading changes. */
        fun swapReading(key: String): Review {
            val replacement = otherReadings[key] ?: return this
            val current = tokens.firstOrNull { it.key == key } as? Detected.Cashtag ?: return this
            if (tokens.any { it.key == replacement.key }) return this
            return copy(
                tokens = tokens.map { if (it.key == key) replacement else it },
                otherReadings = otherReadings - key + (replacement.key to current),
                bounds = bounds[key]?.let { bounds - key + (replacement.key to it) } ?: bounds,
                checked = if (key in checked) checked - key + replacement.key else checked,
                focused = if (focused == key) replacement.key else focused,
            )
        }

        /** Looking at the source in batch mode never changes what will be sent. */
        fun focus(key: String): Review {
            val token = tokens.firstOrNull { it.key == key } ?: return this
            val picks = when {
                batch -> checked
                token is Detected.Cashtag || key in checked -> setOf(key)
                else -> emptySet()
            }
            return copy(focused = key, checked = picks)
        }

        fun toggle(key: String): Review {
            val token = tokens.firstOrNull { it.key == key } ?: return this
            if (!batch && token is Detected.Cashtag) return focus(key)
            return copy(
                focused = key,
                checked = when {
                    key in checked -> checked - key
                    batch -> checked + key
                    else -> setOf(key)
                },
            )
        }

        fun switchMode(): Review {
            val next = copy(batch = !batch)
            return focused?.let(next::focus) ?: next
        }
    }
}

/** Retain results through rotation, never in saved state, files or the network. */
internal class ScreenshotViewModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf<CaptureState>(CaptureState.Reading)
        private set
    private var started = false
    var showingResults by mutableStateOf(false)

    fun open(uri: Uri?, restored: Boolean = false) {
        if (started) return
        started = true
        if (restored) {
            // A new process must not reopen a previous screenshot from the activity intent.
            state = CaptureState.Expired
            return
        }
        val context = getApplication<Application>()
        viewModelScope.launch {
            state = try {
                withTimeoutOrNull(30_000) {
                    runInterruptible(Dispatchers.IO) {
                        require(uri != null && hasImageGrant(context, uri))
                        recognizeTokens(readBitmap(context, uri))
                    }
                } ?: CaptureState.Unreadable
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Missing/revoked grant, corrupt or oversized image, unavailable model.
                CaptureState.Unreadable
            }
        }
    }

    private fun readBitmap(context: Context, uri: Uri): Bitmap {
        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readImageBytes() }
        return decodeScreenshot(bytes)
    }

    fun swapReading(key: String) {
        val ready = state as? CaptureState.Review ?: return
        val replacement = ready.otherReadings[key] ?: return
        state = ready.swapReading(key).focus(replacement.key)
    }
    fun toggle(key: String) { (state as? CaptureState.Review)?.let { state = it.toggle(key) } }
    fun focus(key: String) { (state as? CaptureState.Review)?.let { state = it.focus(key) } }
    fun switchMode() { (state as? CaptureState.Review)?.let { state = it.switchMode() } }

    fun queries(): List<String> {
        val ready = state as? CaptureState.Review ?: return emptyList()
        return approvedQueries(ready.tokens, ready.checked)
    }
}
