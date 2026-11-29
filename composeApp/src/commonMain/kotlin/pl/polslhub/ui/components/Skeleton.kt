package pl.polslhub.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.polslhub.ui.theme.LocalPolslColors

/**
 * One UI–style loading shimmer: a soft highlight sweeping diagonally over a muted base.
 * Reads the animation only in the draw phase, so it never recomposes the content.
 */
@Composable
fun Modifier.shimmer(): Modifier {
    val colors = LocalPolslColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerProgress",
    )
    val base = if (colors.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.07f)
    val highlight = if (colors.isLight) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f)
    return this
        .background(base)
        .drawWithContent {
            drawContent()
            val w = size.width
            val start = w * progress
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, highlight, Color.Transparent),
                    start = Offset(start - w * 0.5f, 0f),
                    end = Offset(start + w * 0.5f, size.height),
                ),
            )
        }
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
) {
    Box(modifier = modifier.clip(shape).shimmer())
}

@Composable
fun SkeletonLine(width: Dp? = null, height: Dp = 12.dp, modifier: Modifier = Modifier) {
    SkeletonBlock(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(height),
        shape = CircleShape,
    )
}

/** Placeholder for a list row: leading dot/avatar + two text lines. */
@Composable
fun SkeletonListRow(modifier: Modifier = Modifier, lineFraction: Float = 0.7f) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBlock(modifier = Modifier.size(34.dp), shape = CircleShape)
        Column(
            modifier = Modifier.padding(start = 12.dp).fillMaxWidth(lineFraction),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            SkeletonLine(height = 12.dp)
            SkeletonLine(height = 10.dp, modifier = Modifier.fillMaxWidth(0.6f))
        }
    }
}

/** Placeholder for a stack of cards (courses, mails, deadlines) while the first sync runs. */
@Composable
fun SkeletonCardList(
    count: Int = 5,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) { idx ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(LocalPolslColors.current.surfaceCard)
                    .padding(vertical = 4.dp),
            ) {
                SkeletonListRow(lineFraction = if (idx % 2 == 0) 0.75f else 0.55f)
            }
        }
    }
}
