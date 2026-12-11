package trade.scouter.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import trade.scouter.app.wallet.ProvideWalletKind

private val ObsidianGlass = darkColorScheme(
    primary = Mint,
    onPrimary = OnMint,
    secondary = Violet,
    onSecondary = TextPrimary,
    tertiary = Amber,
    onTertiary = Obsidian,
    error = Crimson,
    onError = TextPrimary,
    background = Obsidian,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceRaised,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = Surface,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceRaised,
    surfaceContainerHighest = SurfaceRaised,
    outline = Hairline,
    outlineVariant = Hairline,
    scrim = Scrim,
)

/** "Obsidian Glass": dark only, no dynamic color. */
@Composable
fun ScouterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ObsidianGlass, typography = Typography) { ProvideWalletKind(content) }
}
