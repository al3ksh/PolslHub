package pl.polslhub.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Lets a top-anchored floating banner be flicked away upwards (touch or mouse drag).
 * Dragging down only stretches a little and springs back. [key] resets the offset for a new banner.
 */
@Composable
fun Modifier.swipeUpToDismiss(key: Any?, onDismiss: () -> Unit): Modifier {
    val offset = remember(key) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val threshold = with(density) { 36.dp.toPx() }
    val maxPull = with(density) { 10.dp.toPx() }
    val fadeDistance = threshold * 2.5f

    return this
        .graphicsLayer {
            translationY = offset.value
            alpha = (1f + offset.value / fadeDistance).coerceIn(0f, 1f)
        }
        .draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta ->
                scope.launch {
                    val current = offset.value
                    // Resist downward drags so the banner can't be pulled into the content.
                    val step = if (delta > 0f && current >= 0f) delta * 0.25f else delta
                    offset.snapTo((current + step).coerceAtMost(maxPull))
                }
            },
            onDragStopped = { velocity ->
                if (offset.value < -threshold || velocity < -900f) {
                    onDismiss()
                    offset.animateTo(-fadeDistance, tween(160))
                } else {
                    offset.animateTo(0f, tween(220))
                }
            },
        )
}
