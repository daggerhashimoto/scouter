package trade.scouter.app.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import trade.scouter.app.ui.theme.Hairline
import trade.scouter.app.ui.theme.Mint
import trade.scouter.app.ui.theme.ScouterTheme
import trade.scouter.app.ui.theme.Surface
import trade.scouter.app.ui.theme.TextPrimary

private val EdgeShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)

/**
 * The edge tab: flush with the right screen edge. Tucked ([label] null) it is a bare mint dot;
 * after a detection it widens to show the match.
 */
@Composable
internal fun Pill(label: String?) {
    ScouterTheme {
        Row(
            modifier = Modifier
                .padding(vertical = 4.dp)
                .background(Surface, EdgeShape)
                .border(1.dp, Hairline, EdgeShape)
                .padding(
                    start = 12.dp,
                    end = if (label == null) 10.dp else 14.dp,
                    top = if (label == null) 14.dp else 8.dp,
                    bottom = if (label == null) 14.dp else 8.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(Mint, CircleShape))
            if (label != null) Text(
                text = label,
                modifier = Modifier.widthIn(max = 120.dp),
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
        }
    }
}

@Preview
@Composable
private fun PillPreview() = Pill("\$BONK")

@Preview
@Composable
private fun PillTuckedPreview() = Pill(null)
