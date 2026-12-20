package pl.polslhub.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PerfFlags
import pl.polslhub.ui.theme.presetBackgroundColor

/** Screen edge where [ProgressiveEdgeBlur] fades content into the surrounding chrome. */
enum class ProgressiveBlurEdge {
    Top,
    Bottom,
}

/**
 * Blur ramp: zero slope at the inner edge (no seam), accelerating swiftly so content behind the
 * floating pill is already strongly softened, then plateauing cleanly behind the system bar.
 */
private val BlurFadeEasing: Easing = CubicBezierEasing(0.38f, 0.0f, 0.35f, 1.0f)

/**
 * Smooth S-curve (zero slope at both ends) for the background tint gradient and Android 12 mask.
 */
private val TintFadeEasing: Easing = CubicBezierEasing(0.42f, 0.0f, 0.58f, 1.0f)

/**
 * Full-width progressive blur + soft background-color gradient band for floating phone chrome
 * (such as the bottom navigation pill).
 *
 * When [hazeState] is non-null and live blur is allowed, a single `hazeEffect` layer applies a
 * vertical progressive blur (0 at the inner edge -> [blurRadius] at the outer screen edge). On
 * platforms without native variable-radius blur (Android 12 / API 31–32, where Haze uses a
 * uniform RenderEffect blur), a smooth [mask] fades the uniform blur so there is never a hard
 * seam. Over the blur, a vertical background-color gradient eases from transparent to
 * [maxTintAlphaLight] / [maxTintAlphaDark].
 *
 * When [hazeState] is null or live blur is disabled, renders a smooth gradient-only scrim with
 * slightly higher alpha so scrolled content fades cleanly without a hard rectangle.
 *
 * The band draws behind [systemInsets] so it always reaches the physical screen edge.
 */
@Composable
fun ProgressiveEdgeBlur(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    edge: ProgressiveBlurEdge = ProgressiveBlurEdge.Bottom,
    contentHeight: Dp = 116.dp,
    systemInsets: WindowInsets = WindowInsets.navigationBars,
    blurRadius: Dp = 26.dp,
    maxTintAlphaLight: Float = 0.70f,
    maxTintAlphaDark: Float = 0.66f,
    fallbackTintAlphaLight: Float = 0.92f,
    fallbackTintAlphaDark: Float = 0.90f,
    tintColor: Color? = null,
) {
    val colors = LocalPolslColors.current
    val baseColor = tintColor ?: presetBackgroundColor(colors.preset)
    val liveBlur = hazeState != null && !PerfFlags.noBlur
    val needsAlphaMaskFallback = liveBlur && !PlatformInfo.supportsProgressiveBlur

    val maxAlpha = if (liveBlur) {
        if (colors.isLight) maxTintAlphaLight else maxTintAlphaDark
    } else {
        if (colors.isLight) fallbackTintAlphaLight else fallbackTintAlphaDark
    }

    val tintBrush = remember(baseColor, maxAlpha, edge) {
        buildEdgeGradientBrush(
            color = baseColor,
            maxAlpha = maxAlpha,
            edge = edge,
        )
    }

    val progressiveModifier = if (liveBlur) {
        val style = remember(blurRadius) {
            HazeStyle(
                backgroundColor = Color.Transparent,
                tints = emptyList(),
                blurRadius = blurRadius,
                noiseFactor = 0f,
                fallbackTint = HazeTint.Unspecified,
            )
        }
        val progressive = remember(edge) {
            when (edge) {
                ProgressiveBlurEdge.Bottom -> HazeProgressive.verticalGradient(
                    easing = BlurFadeEasing,
                    startY = 0f,
                    startIntensity = 0f,
                    endY = Float.POSITIVE_INFINITY,
                    endIntensity = 1f,
                )
                ProgressiveBlurEdge.Top -> HazeProgressive.verticalGradient(
                    easing = BlurFadeEasing,
                    startY = 0f,
                    startIntensity = 1f,
                    endY = Float.POSITIVE_INFINITY,
                    endIntensity = 0f,
                )
            }
        }
        val alphaMask = if (needsAlphaMaskFallback) {
            remember(edge) {
                buildEdgeGradientBrush(
                    color = Color.Black,
                    maxAlpha = 1f,
                    edge = edge,
                )
            }
        } else {
            null
        }
        Modifier.hazeEffect(
            state = hazeState,
            style = style,
        ) {
            this.progressive = progressive
            this.mask = alphaMask
            this.inputScale = HazeInputScale.Auto
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(progressiveModifier)
            .background(tintBrush),
    ) {
        Spacer(
            modifier = Modifier
                .windowInsetsPadding(systemInsets)
                .height(contentHeight),
        )
    }
}

/**
 * Multi-stop eased vertical gradient so alpha accelerates smoothly from zero without banding or
 * a noticeable linear ramp knee at the inner edge of the band.
 */
internal fun buildEdgeGradientBrush(
    color: Color,
    maxAlpha: Float,
    edge: ProgressiveBlurEdge,
    easing: Easing = TintFadeEasing,
    stops: Int = 14,
): Brush {
    val colorStops = Array(stops + 1) { index ->
        val rawT = index.toFloat() / stops.toFloat()
        val intensity = when (edge) {
            ProgressiveBlurEdge.Bottom -> easing.transform(rawT)
            ProgressiveBlurEdge.Top -> easing.transform(1f - rawT)
        }
        rawT to color.copy(alpha = (maxAlpha * intensity).coerceIn(0f, 1f))
    }
    return Brush.verticalGradient(colorStops = colorStops)
}
