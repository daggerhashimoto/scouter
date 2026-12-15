package trade.scouter.app.scout

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import trade.scouter.app.BuildConfig

/** Home uses the system photo picker, which falls back to the document picker on older Android. */
@Composable
internal fun rememberScreenshotPicker(onPicked: () -> Unit = {}): () -> Unit {
    if (BuildConfig.HAS_SCANNER) return {}
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            val share = Intent(Intent.ACTION_SEND)
                .setPackage(context.packageName)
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
            val label = context.applicationInfo.loadLabel(context.packageManager)
            Toast.makeText(context, "In your gallery, select the screenshot and tap Share → $label.", Toast.LENGTH_LONG).show()
        }
    }
}
