package trade.scouter.app.scout

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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

/** Home uses the system photo picker, which falls back to the document picker on older Android. */
@Composable
internal fun rememberScreenshotPicker(onPicked: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            val share = Intent(context, ScreenshotActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("image/*")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            share.clipData = ClipData.newRawUri("Screenshot", uri)
            context.startActivity(share)
            onPicked()
        }
    }
    return {
        try {
            picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Share a screenshot to Scouter from your gallery.", Toast.LENGTH_LONG).show()
        }
    }
}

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
