package trade.scouter.app.ui.theme

import androidx.compose.ui.graphics.Color

// "Obsidian Glass" palette (dark only).
val Obsidian = Color(0xFF090B0E) // window background
val Surface = Color(0xFF11151B) // cards, sheets, bars
val SurfaceRaised = Color(0xFF171C24) // pressed / nested surfaces
val Hairline = Color(0xFF242C37) // 1 dp borders and dividers

val TextPrimary = Color(0xFFE8ECF1)
val TextSecondary = Color(0xFFB4BCC8)
val TextMuted = Color(0xFF8A94A3)
val TextFaint = Color(0xFF5E6775)

val IrisMint = Color(0xFF86F6E3) // Scouter wordmark, app controls and exported receipts
val Mint = Color(0xFF14F195) // positive, verified, primary action
val Amber = Color(0xFFF59E0B) // caution, copycat
val Crimson = Color(0xFFEF4444) // danger
val Coral = Color(0xFFFF837D) // lifted red for small text and marks on dark surfaces
val Violet = Color(0xFF9945FF) // xStock, SGT
val VioletText = Color(0xFFB98AFF) // violet lifted for small text on glass

val OnMint = Color(0xFF04140C)
val Scrim = Color(0x99000000)

// Glass: no cross-window blur on the Seeker, so the glass is a near-opaque Surface with a lit top edge.
val GlassTop = Color(0xFA171C24) // Surface lifted, ~98 %: at 92–96 % busy chat text read through on device
val GlassBottom = Color(0xFA0F1318) // Surface sunk, ~98 %
val GlassInset = Color(0x0AFFFFFF) // nested wells (chart card, quote strip)
val GlassInsetBorder = Color(0x14FFFFFF)
val GlassHairline = Color(0x1AFFFFFF) // dividers on glass
