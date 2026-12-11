package trade.scouter.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Material 3 emphasized curves, shared by the sheet host and the sheet's own motion. */
val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * True when the user turned animations off (Settings → Accessibility → Remove animations sets the
 * animator duration scale to 0). Choreographed motion (enter, draw-ins, count-ups) is skipped then;
 * state and haptics are not. Read once per composition: the setting rarely changes mid-sheet.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
