package trade.scouter.app.sheet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import trade.scouter.app.ui.theme.Hairline
import trade.scouter.app.ui.theme.Scrim
import trade.scouter.app.ui.theme.Surface
import kotlin.math.roundToInt

private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

/**
 * Bottom-anchored half-sheet drawn inside a translucent Activity's own window (no second
 * dialog window). Slides in on first composition; scrim tap, back, or a downward fling
 * slides it out and then calls [onDismissed].
 */
@Composable
fun HalfSheet(onDismissed: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val hidden = with(density) { maxHeight.toPx() }
        val dismissDistance = with(density) { 120.dp.toPx() }
        val offset = remember { Animatable(hidden) }
        var dismissing by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) { offset.animateTo(0f, tween(260, easing = FastOutSlowInEasing)) }

        fun dismiss() {
            if (dismissing) return
            dismissing = true
            scope.launch {
                offset.animateTo(hidden, tween(200, easing = FastOutSlowInEasing))
                onDismissed()
            }
        }
        BackHandler { dismiss() }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - (offset.value / hidden).coerceIn(0f, 1f) }
                .background(Scrim)
                .pointerInput(Unit) { detectTapGestures { dismiss() } },
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(min = maxHeight * 0.5f, max = maxHeight * 0.92f)
                .offset { IntOffset(0, offset.value.roundToInt()) }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceAtLeast(0f)) }
                    },
                    onDragStopped = { velocity ->
                        if (offset.value > dismissDistance || velocity > FLING_VELOCITY) dismiss() else offset.animateTo(0f)
                    },
                ),
            shape = SheetShape,
            color = Surface,
            border = BorderStroke(1.dp, Hairline),
        ) {
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 10.dp)
                        .size(width = 40.dp, height = 4.dp)
                        .background(Hairline, RoundedCornerShape(2.dp)),
                )
                content()
            }
        }
    }
}

private const val FLING_VELOCITY = 1_500f
