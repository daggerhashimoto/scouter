package trade.scouter.app.lab

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.net.toUri
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import trade.scouter.app.BuildConfig
import trade.scouter.app.scouterApp
import trade.scouter.app.ui.theme.ScouterTheme

/** Debug-only spike console for the on-phone go/no-go tests (PLAN.md Slice 1). */
class LabActivity : ComponentActivity() {
    private val viewModel: LabViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            ScouterTheme {
                LabScreen(
                    viewModel = viewModel,
                    actions = LabActions(
                        connect = { viewModel.connect(this) },
                        signIn = { viewModel.signIn(this) },
                        signMessage = { viewModel.signMessage(this) },
                        swap = { execute -> viewModel.swap(this, execute) },
                        openOverlaySettings = {
                            if (BuildConfig.HAS_SCANNER) open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
                        },
                        openAccessibilitySettings = { if (BuildConfig.HAS_SCANNER) open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        openAppInfo = {
                            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                        },
                        backdrop = { light, screen, hud -> open(DesignBackdropActivity.intent(this, light, screen, hud)) },
                        copy = { text ->
                            getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Scouter test", text))
                            LabLog.log("Copied test text (${text.length} chars)")
                        },
                    ),
                )
                SeekerConnectDialogs(scouterApp.walletDialogs, darkTheme = true)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDeviceFacts()
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: RuntimeException) {
            LabLog.error("Open ${intent.action}", e)
        }
    }
}
