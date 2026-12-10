package trade.scouter.app.sheet

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import trade.scouter.app.lab.LabLog
import trade.scouter.app.scouterApp
import trade.scouter.app.ui.theme.ScouterTheme

/**
 * Translucent half-sheet over whatever app is in front (Telegram, X, or Scouter itself).
 * Declared with its own `taskAffinity`, so a NEW_TASK launch from the pill or share sheet
 * doesn't pull Scouter's main task forward. `open` only for the debug-build
 * default-affinity variant used to compare task behavior on device.
 */
open class SheetActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val request = SheetRequest.from(intent)
        if (savedInstanceState == null) {
            scouterApp.overlay.onSheetOpened()
            LabLog.log(
                "Sheet opened: ${javaClass.simpleName} task=$taskId root=$isTaskRoot " +
                    "source=${request.source} token=${request.token?.key ?: "none"}",
            )
        }
        setContent {
            ScouterTheme {
                HalfSheet(onDismissed = ::finish) { SheetContent(request) }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            scouterApp.overlay.onSheetClosed()
            LabLog.log("Sheet closed: ${javaClass.simpleName} task=$taskId")
        }
    }

    companion object {
        fun intent(
            context: Context,
            query: String,
            source: String,
            activity: Class<out Activity> = SheetActivity::class.java,
        ): Intent = Intent(context, activity)
            .putExtra(SheetRequest.EXTRA_QUERY, query)
            .putExtra(SheetRequest.EXTRA_SOURCE, source)
    }
}
