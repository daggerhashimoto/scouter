package trade.scouter.app.scout

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        review.open(singleSharedImage(intent))
        setContent {
            ScouterTheme {
                ScreenshotReview(
                    state = review.state,
                    onToggle = review::toggle,
                    onScout = {
                        val queries = review.queries()
                        if (queries.isNotEmpty() && !isFinishing) {
                            startActivity(SheetActivity.tokensIntent(this, queries, SheetRequest.SOURCE_SCREENSHOT))
                            finish()
                        }
                    },
                    onPick = rememberScreenshotPicker { finish() },
                    onClose = ::finish,
                )
            }
        }
    }
}

internal sealed interface CaptureState {
    data object Reading : CaptureState
    data object Unreadable : CaptureState
    data class Review(
        val bitmap: Bitmap,
        val tokens: List<Detected>,
        val focusY: Float,
        val unreadableAddress: Boolean = false,
        val limited: Boolean = false,
        val checked: Set<String> = initialSelection(tokens),
    ) : CaptureState
}

/** Retain results through rotation, never in saved state, files or the network. */
internal class ScreenshotViewModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf<CaptureState>(CaptureState.Reading)
        private set
    private var started = false

    fun open(uri: Uri?) {
        if (started) return
        started = true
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

    fun toggle(key: String) {
        val ready = state as? CaptureState.Review ?: return
        val checked = ready.checked
        state = ready.copy(checked = if (key in checked) checked - key else checked + key)
    }

    fun queries(): List<String> {
        val ready = state as? CaptureState.Review ?: return emptyList()
        return approvedQueries(ready.tokens, ready.checked)
    }
}
