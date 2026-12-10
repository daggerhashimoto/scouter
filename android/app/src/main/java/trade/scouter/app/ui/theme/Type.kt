package trade.scouter.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import trade.scouter.app.R

/** Inter 4.1 (SIL OFL 1.1, `assets/licenses/Inter-OFL.txt`), bundled as four static weights. */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Tight line boxes: Inter's ascent is tall, and the default padding misaligns text against icons. */
private val Trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

private fun inter(size: Float, line: Float, weight: FontWeight = FontWeight.Normal, tracking: Float = 0f) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = Trim,
)

val Typography = Typography(
    headlineSmall = inter(24f, 30f, FontWeight.SemiBold, -0.2f),
    titleLarge = inter(20f, 26f, FontWeight.SemiBold, -0.1f),
    titleMedium = inter(16f, 22f, FontWeight.SemiBold),
    titleSmall = inter(14f, 20f, FontWeight.SemiBold),
    bodyLarge = inter(16f, 24f),
    bodyMedium = inter(14f, 20f),
    bodySmall = inter(12f, 16f),
    labelLarge = inter(14f, 20f, FontWeight.Medium),
    labelMedium = inter(12f, 16f, FontWeight.Medium, 0.2f),
    labelSmall = inter(11f, 14f, FontWeight.Medium, 0.4f),
)

/** Every price, percent and amount uses tabular numerals so columns don't jitter as values tick. */
val Numeric = inter(16f, 22f, FontWeight.Medium).copy(fontFeatureSettings = "tnum")

/** Addresses, logs and other machine strings. */
val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)

/** The overlay's type scale: few sizes, tight, every figure tabular. */
object HudType {
    /** The hero price. */
    val Price = inter(34f, 38f, FontWeight.SemiBold, -0.6f).copy(fontFeatureSettings = "tnum")

    /** Pair title on the trade sheet ("BONK / SOL"). */
    val Title = inter(20f, 24f, FontWeight.SemiBold, -0.2f)

    /** Symbol in the HUD header. */
    val Symbol = inter(15f, 20f, FontWeight.SemiBold, 0f)

    val Body = inter(14f, 18f, FontWeight.Normal)
    val BodyStrong = inter(14f, 18f, FontWeight.Medium)
    val Change = inter(15f, 20f, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum")

    /** Metric values and chip labels. */
    val Value = inter(13f, 16f, FontWeight.Medium).copy(fontFeatureSettings = "tnum")
    val ValueStrong = inter(13f, 16f, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum")

    /** Muted labels: metric names, tabs, footers. */
    val Label = inter(12f, 16f, FontWeight.Medium, 0.15f).copy(fontFeatureSettings = "tnum")
    val Caption = inter(11f, 14f, FontWeight.Medium, 0.3f)

    /** Badge text: uppercase, tracked. */
    val Badge = inter(10f, 12f, FontWeight.Bold, 0.8f)

    val Cta = inter(15f, 20f, FontWeight.SemiBold, 0f).copy(fontFeatureSettings = "tnum")
}

/** The in-app tabs: the same Inter scale as [HudType], with a few larger steps. Every style is tabular. */
object AppType {
    /** "Scouter" on Home. */
    val Wordmark = inter(38f, 42f, FontWeight.SemiBold, -1.2f).copy(fontFeatureSettings = "tnum")

    /** Tab titles: Sandbox, Spotted, Settings. */
    val ScreenTitle = inter(30f, 36f, FontWeight.SemiBold, -0.8f).copy(fontFeatureSettings = "tnum")

    /** The one line under a title. */
    val Lede = inter(15f, 21f, FontWeight.Normal, -0.05f).copy(fontFeatureSettings = "tnum")

    val CardTitle = inter(16f, 21f, FontWeight.SemiBold, -0.15f).copy(fontFeatureSettings = "tnum")
    val Body = inter(14f, 19f, FontWeight.Normal).copy(fontFeatureSettings = "tnum")
    val BodyStrong = inter(14f, 19f, FontWeight.Medium).copy(fontFeatureSettings = "tnum")

    /** Small uppercase group labels above glass groups. */
    val Group = inter(11f, 14f, FontWeight.SemiBold, 1.1f).copy(fontFeatureSettings = "tnum")

    /** Token symbols in rows. */
    val Symbol = inter(16f, 20f, FontWeight.SemiBold, -0.1f).copy(fontFeatureSettings = "tnum")

    /** The big "% since spotted". */
    val BigChange = inter(20f, 24f, FontWeight.SemiBold, -0.4f).copy(fontFeatureSettings = "tnum")

    val Caption = inter(11f, 14f, FontWeight.Medium, 0.3f).copy(fontFeatureSettings = "tnum")

    /** Tab bar labels. */
    val Nav = inter(11f, 14f, FontWeight.Medium, 0.2f).copy(fontFeatureSettings = "tnum")
}
