package trade.scouter.app.lab

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import trade.scouter.app.BuildConfig
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Debug-build diagnostics for the on-device spikes: logcat tag `ScouterLab` plus an
 * in-memory tail shown by the Lab screen. A no-op in release builds.
 * Never pass chat text here; log lengths, classes and matches only.
 */
object LabLog {
    private const val TAG = "ScouterLab"
    private const val MAX_LINES = 400
    private val time = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    fun log(message: String) {
        if (!BuildConfig.DEBUG) return
        Log.i(TAG, message)
        val line = "${LocalTime.now().format(time)}  $message"
        _lines.update { (it + line).takeLast(MAX_LINES) }
    }

    fun error(what: String, e: Throwable) {
        log("$what FAILED: ${e::class.qualifiedName}: ${e.message}")
    }

    fun clear() {
        _lines.value = emptyList()
    }
}
