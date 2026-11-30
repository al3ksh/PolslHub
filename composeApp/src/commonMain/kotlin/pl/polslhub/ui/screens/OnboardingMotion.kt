package pl.polslhub.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.polslhub.ui.components.PolslHubGeometricEmblem
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.theme.LocalPolslColors
import kotlin.math.PI
import kotlin.math.sin

// Motion + hero illustrations of the onboarding. Every animation is driven by an Animatable that is
// only read inside graphicsLayer / Canvas lambdas (layout/draw phase), so nothing recomposes per frame.

/** Fade + small upward slide-in, started 40 + 50 * [index] ms after the step content appears. */
@Composable
internal fun Modifier.reveal(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(40L + 50L * index.coerceAtMost(9))
        progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 14.dp.toPx()
    }
}

/** An Animatable 0..1 that starts after [delayMs]. Read `.value` only in draw/layer lambdas. */
@Composable
private fun rememberEntrance(delayMs: Long = 120L, durationMs: Int = 900): Animatable<Float, *> {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
    return p
}

@Composable
private fun HeroPanel(height: Dp, content: @Composable () -> Unit) {
    ProminentCard(modifier = Modifier.fillMaxWidth().height(height)) {
        Box(modifier = Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
internal fun WelcomeHero() {
    val colors = LocalPolslColors.current
    val scale = remember { Animatable(0.55f) }
    val rotation = remember { Animatable(-24f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(100)
        alpha.animateTo(1f, tween(300))
    }
    LaunchedEffect(Unit) {
        delay(100)
        scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(Unit) {
        delay(100)
        rotation.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessVeryLow))
    }
    HeroPanel(132.dp) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .graphicsLayer {
                    scaleX = 0.7f + 0.3f * alpha.value
                    scaleY = 0.7f + 0.3f * alpha.value
                    this.alpha = alpha.value
                }
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.10f)),
        )
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = rotation.value
                this.alpha = alpha.value
            },
        ) { PolslHubGeometricEmblem(size = 76.dp) }
    }
}

/** Mini week strip with load bars + a stack of grade chips (USOS step). */
@Composable
internal fun PlanHero() {
    val colors = LocalPolslColors.current
    val loads = remember { floatArrayOf(0.55f, 0.85f, 0.4f, 0.7f, 0.3f) }
    val days = remember { listOf("PN", "WT", "ŚR", "CZ", "PT") }
    val grow = rememberEntrance(150, 1000)
    val pop = rememberEntrance(500, 700)
    HeroPanel(112.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { i, d ->
                    val today = i == 1
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.width(18.dp).height(56.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height((56 * loads[i]).dp)
                                    .graphicsLayer {
                                        val p = ((grow.value * 1.6f) - i * 0.14f).coerceIn(0f, 1f)
                                        scaleY = p
                                        transformOrigin = TransformOrigin(0.5f, 1f)
                                    }
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (today) colors.accent else colors.textTertiary.copy(alpha = 0.35f)),
                            )
                        }
                        Text(
                            d,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (today) colors.accent else colors.textTertiary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            ),
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                listOf("5.0", "4.5", "5.0").forEachIndexed { i, g ->
                    Text(
                        g,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.accentEmerald,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier
                            .graphicsLayer {
                                val p = ((pop.value * 1.8f) - i * 0.3f).coerceIn(0f, 1f)
                                alpha = p
                                scaleX = 0.6f + 0.4f * p
                                scaleY = 0.6f + 0.4f * p
                            }
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.accentEmerald.copy(alpha = 0.14f))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/** Progress ring that sweeps around (Moodle step). */
@Composable
internal fun RingHero() {
    val colors = LocalPolslColors.current
    val sweep = rememberEntrance(150, 1100)
    HeroPanel(96.dp) {
        Canvas(modifier = Modifier.size(60.dp)) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawCircle(colors.accent.copy(alpha = 0.16f), radius = arcSize.width / 2, style = Stroke(stroke))
            drawArc(
                color = colors.accent,
                startAngle = -90f,
                sweepAngle = 250f * sweep.value,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
internal fun MailHero() {
    val colors = LocalPolslColors.current
    val p = rememberEntrance(150, 700)
    HeroPanel(96.dp) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Outlined.Mail,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier
                    .size(46.dp)
                    .graphicsLayer {
                        val s = 0.7f + 0.3f * p.value
                        scaleX = s
                        scaleY = s
                        alpha = p.value
                        translationY = (1f - p.value) * 10.dp.toPx()
                    },
            )
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .graphicsLayer {
                        val b = ((p.value - 0.55f) / 0.45f).coerceIn(0f, 1f)
                        scaleX = b
                        scaleY = b
                        translationX = 20.dp.toPx()
                        translationY = (-16).dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(colors.accentCoral),
            )
        }
    }
}

/** Bell that swings with a decaying oscillation once (Notifications step). */
@Composable
internal fun BellHero() {
    val colors = LocalPolslColors.current
    val p = rememberEntrance(250, 1300)
    HeroPanel(88.dp) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Outlined.Notifications,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0.1f)
                        rotationZ = 20f * sin(p.value * 3f * 2f * PI.toFloat()) * (1f - p.value)
                    },
            )
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .graphicsLayer {
                        val b = ((p.value - 0.1f) / 0.3f).coerceIn(0f, 1f)
                        scaleX = b
                        scaleY = b
                        translationX = 14.dp.toPx()
                        translationY = (-14).dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(colors.accentCoral),
            )
        }
    }
}

/** Ring + check mark that draw in, with a small spring pop (final step). */
@Composable
internal fun DoneHero() {
    val colors = LocalPolslColors.current
    val ring = rememberEntrance(150, 700)
    val check = remember { Animatable(0f) }
    val pop = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) {
        delay(750)
        check.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(750)
        pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
    }
    val tint = colors.accentEmerald
    val path = remember { Path() }
    val measure = remember { PathMeasure() }
    val seg = remember { Path() }
    HeroPanel(112.dp) {
        Canvas(
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
        ) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2
            drawArc(
                color = tint,
                startAngle = -90f,
                sweepAngle = 360f * ring.value,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            path.reset()
            path.moveTo(size.width * 0.29f, size.height * 0.52f)
            path.lineTo(size.width * 0.44f, size.height * 0.67f)
            path.lineTo(size.width * 0.72f, size.height * 0.36f)
            measure.setPath(path, false)
            seg.reset()
            measure.getSegment(0f, measure.length * check.value, seg, true)
            drawPath(seg, tint, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
