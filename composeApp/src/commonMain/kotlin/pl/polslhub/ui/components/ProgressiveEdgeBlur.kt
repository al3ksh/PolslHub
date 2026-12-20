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
import dev.chrisbanes.haze.HazeEffectScope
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
 * Smooth S-curve (zero slope at both ends) for the background tint gradient.
 */
private val TintFadeEasing: Easing = CubicBezierEasing(0.42f, 0.0f, 0.58f, 1.0f)

/**
 * Full-width progressive blur + soft background-color gradient band for floating phone chrome
 * (such as the bottom navigation pill).
 *
 * When [hazeState] is non-null and live blur is allowed (Android 12+ / Desktop, not suppressed
 * by [PerfFlags.noBlur]), a single `hazeEffect` layer applies a vertical progressive blur
 * (`0` at the inner edge -> [blurRadius] at the outer screen edge) with `preferPerformance = true`:
 *  - Android 13+ (API 33+) and Desktop run a single-pass variable-radius RuntimeShader blur,
 *    feathered over the leading 14% via [buildLeadingEdgeFeatherMask] so the 0.5x-scaled Haze
 *    layer blends into native 1.0x content without a resolution seam.
 *  - Android 12 (API 31–32) runs a single-pass uniform RenderEffect blur masked by Haze's
 *    20-stop eased gradient instead of allocating multiple per-frame GraphicsLayers.
 * Over the blur, a vertical background-color gradient eases from transparent to
 * [maxTintAlphaLight] / [maxTintAlphaDark].
 *
 * When [hazeState] is null, Android is below API 31, or live blur is disabled, renders a smooth
 * gradient-only scrim with higher alpha so scrolled content fades cleanly without a hard edge.
 *
 * The band draws behind [systemInsets] so it always reaches the physical screen edge.
 */
@Composable
fun ProgressiveEdgeBlur(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    edge: ProgressiveBlurEdge = ProgressiveBlurEdge.Bottom,
    contentHeight: Dp? = 116.dp,
    systemInsets: WindowInsets = WindowInsets.navigationBars,
    blurRadius: Dp = 26.dp,
    maxTintAlphaLight: Float = 0.70f,
    maxTintAlphaDark: Float = 0.66f,
    fallbackTintAlphaLight: Float = 0.92f,
    fallbackTintAlphaDark: Float = 0.90f,
    featherFraction: Float = 0.14f,
    tintColor: Color? = null,
) {
    val colors = LocalPolslColors.current
    val baseColor = tintColor ?: presetBackgroundColor(colors.preset)
    val liveBlur = hazeState != null && PlatformInfo.supportsOverlayBlur && !PerfFlags.noBlur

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
        // Fill the offscreen blur layer backdrop with baseColor so RenderEffect padding outside
        // the screen edge on Android 12 never samples transparent black into light themes.
        val style = remember(blurRadius, baseColor) {
            HazeStyle(
                backgroundColor = baseColor,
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
                    preferPerformance = true,
                )
                ProgressiveBlurEdge.Top -> HazeProgressive.verticalGradient(
                    easing = BlurFadeEasing,
                    startY = 0f,
                    startIntensity = 1f,
                    endY = Float.POSITIVE_INFINITY,
                    endIntensity = 0f,
                    preferPerformance = true,
                )
            }
        }
        val edgeFeatherMask = remember(edge, featherFraction) {
            buildLeadingEdgeFeatherMask(edge, featherFraction)
        }
        val hazeBlock = remember<HazeEffectScope.() -> Unit>(progressive, edgeFeatherMask) {
            {
                this.progressive = progressive
                this.mask = edgeFeatherMask
                this.inputScale = HazeInputScale.Auto
            }
        }
        Modifier.hazeEffect(
            state = hazeState,
            style = style,
            block = hazeBlock,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(progressiveModifier)
            .background(tintBrush),
    ) {
        if (contentHeight != null) {
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(systemInsets)
                    .height(contentHeight),
            )
        }
    }
}

/**
 * Short leading-edge alpha feather over the inner [featherFraction] of the band so the
 * 0.5x-downscaled Haze layer crossfades smoothly from native 1.0x content at the inner edge.
 */
internal fun buildLeadingEdgeFeatherMask(
    edge: ProgressiveBlurEdge,
    featherFraction: Float = 0.14f,
): Brush {
    val f = featherFraction.coerceIn(0.01f, 0.5f)
    val stops = when (edge) {
        ProgressiveBlurEdge.Bottom -> arrayOf(
            0.0f to Color.Transparent,
            f * 0.35f to Color.Black.copy(alpha = 0.25f),
            f * 0.70f to Color.Black.copy(alpha = 0.75f),
            f to Color.Black,
            1.0f to Color.Black,
        )
        ProgressiveBlurEdge.Top -> arrayOf(
            0.0f to Color.Black,
            1.0f - f to Color.Black,
            1.0f - f * 0.70f to Color.Black.copy(alpha = 0.75f),
            1.0f - f * 0.35f to Color.Black.copy(alpha = 0.25f),
            1.0f to Color.Transparent,
        )
    }
    return Brush.verticalGradient(colorStops = stops)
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
