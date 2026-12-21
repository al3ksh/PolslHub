package pl.polslhub.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemePreset

@Immutable
data class PolslColors(
    val preset: ThemePreset,
    val isLight: Boolean,
    val surfaceGlass: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val glassPillTint: Color,
    val glassActivePillTint: Color,
    val glassSubtleTint: Color,
    val hoverFill: Color,
    val inputFill: Color,
    val inputBorder: Color,
    val dialogSurface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val onAccent: Color,
    val textShadow: Shadow,
    val borderTop: Color,
    val borderBottom: Color,
    val divider: Color,
    val bevelBrush: Brush,
    val strongBevelBrush: Brush,
    val accent: Color,
    val accentBlue: Color,
    val accentCoral: Color,
    val accentEmerald: Color,
    val accentAmber: Color,
    val accentRose: Color,
    val moodleTint: Color,
    val urgentTint: Color,
    val gridLine: Color,
    val gridHalfLine: Color,
    val accentToken: ThemeAccent = ThemeAccent.BLUE,
) {
    val gridQuarterLine: Color get() = gridHalfLine.copy(alpha = gridHalfLine.alpha * 0.55f)

    // Compatibility aliases so existing callers remain concise
    val glassTint: Color get() = surfaceGlass
    val glassStrongTint: Color get() = surfaceElevated
    val primaryText: Color get() = textPrimary
    val secondaryText: Color get() = textSecondary
    val mutedText: Color get() = textTertiary
}

fun polslPalette(preset: ThemePreset, accent: ThemeAccent = ThemeAccent.BLUE): PolslColors {
    val accentColor = Color(accent.hexFor(preset.isLight))
    val onAccent = readableOn(accentColor)
    return if (preset.isLight) {
        val surfaceTint = Color.White
        val inkPrimary = Color(0xFF0F172A)
        val borderTop = inkPrimary.copy(alpha = 0.09f)
        val borderBottom = inkPrimary.copy(alpha = 0.05f)
        val accentCoral = Color(0xFFEA580C)
        val accentRose = Color(0xFFE11D48)
        PolslColors(
            preset = preset,
            isLight = true,
            surfaceGlass = surfaceTint.copy(alpha = 0.78f),
            surfaceCard = surfaceTint.copy(alpha = 0.86f),
            surfaceElevated = Color.White.copy(alpha = 0.94f),
            glassPillTint = surfaceTint.copy(alpha = 0.84f),
            glassActivePillTint = accentColor.copy(alpha = 0.14f),
            glassSubtleTint = inkPrimary.copy(alpha = 0.05f),
            hoverFill = inkPrimary.copy(alpha = 0.045f),
            inputFill = inkPrimary.copy(alpha = 0.04f),
            inputBorder = inkPrimary.copy(alpha = 0.14f),
            dialogSurface = Color(0xFAFFFFFF),
            textPrimary = inkPrimary,
            textSecondary = Color(0xFF475569),
            textTertiary = Color(0xFF64748B),
            onAccent = onAccent,
            textShadow = Shadow.None,
            borderTop = borderTop,
            borderBottom = borderBottom,
            divider = inkPrimary.copy(alpha = 0.08f),
            bevelBrush = Brush.linearGradient(listOf(borderTop, inkPrimary.copy(alpha = 0.06f), borderBottom)),
            strongBevelBrush = Brush.linearGradient(listOf(accentColor.copy(alpha = 0.28f), inkPrimary.copy(alpha = 0.12f))),
            accent = accentColor,
            accentBlue = Color(0xFF2563EB),
            accentCoral = accentCoral,
            accentEmerald = Color(0xFF059669),
            accentAmber = Color(0xFFD97706),
            accentRose = accentRose,
            moodleTint = accentCoral.copy(alpha = 0.10f),
            urgentTint = accentRose.copy(alpha = 0.11f),
            gridLine = inkPrimary.copy(alpha = 0.08f),
            gridHalfLine = inkPrimary.copy(alpha = 0.035f),
            accentToken = accent,
        )
    } else {
        val borderTop = Color.White.copy(alpha = 0.09f)
        val borderBottom = Color.White.copy(alpha = 0.03f)
        PolslColors(
            preset = preset,
            isLight = false,
            surfaceGlass = Color(0xFF141414).copy(alpha = 0.88f),
            surfaceCard = Color(0xFF181818).copy(alpha = 0.90f),
            surfaceElevated = Color(0xFF1F1F1F).copy(alpha = 0.94f),
            glassPillTint = Color(0xFF141414).copy(alpha = 0.90f),
            glassActivePillTint = accentColor.copy(alpha = 0.22f),
            glassSubtleTint = Color.White.copy(alpha = 0.045f),
            hoverFill = Color.White.copy(alpha = 0.05f),
            inputFill = Color(0xFF0B0B0B).copy(alpha = 0.90f),
            inputBorder = Color.White.copy(alpha = 0.11f),
            dialogSurface = Color(0xF8101010),
            textPrimary = Color(0xFFF4F4F5),
            textSecondary = Color(0xFFA1A1A6),
            textTertiary = Color(0xFF7A7A80),
            onAccent = onAccent,
            textShadow = Shadow.None,
            borderTop = borderTop,
            borderBottom = borderBottom,
            divider = Color.White.copy(alpha = 0.07f),
            bevelBrush = Brush.linearGradient(listOf(borderTop, Color.White.copy(alpha = 0.05f), borderBottom)),
            strongBevelBrush = Brush.linearGradient(listOf(accentColor.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f), borderBottom)),
            accent = accentColor,
            accentBlue = Color(0xFF60A5FA),
            accentCoral = Color(0xFFFB923C),
            accentEmerald = Color(0xFF34D399),
            accentAmber = Color(0xFFFBBF24),
            accentRose = Color(0xFFFB7185),
            moodleTint = Color(0xFFEA580C).copy(alpha = 0.20f),
            urgentTint = Color(0xFFFB7185).copy(alpha = 0.22f),
            gridLine = Color.White.copy(alpha = 0.075f),
            gridHalfLine = Color.White.copy(alpha = 0.03f),
            accentToken = accent,
        )
    }
}

fun polslColorsFor(preset: ThemePreset, accent: ThemeAccent = ThemeAccent.BLUE): PolslColors =
    polslPalette(preset, accent)

val LocalPolslColors = compositionLocalOf { polslPalette(ThemePreset.OBSIDIAN) }
/** Runtime perf switches; set once at startup by the platform entry point (desktop: POLSLHUB_NO_BLUR=1). */
object PerfFlags {
    @kotlin.concurrent.Volatile
    var noBlur: Boolean = false

    /** Rasterise the static backdrop once instead of per frame. Enabled on desktop (CPU/GPU re-raster per frame was costly). */
    @kotlin.concurrent.Volatile
    var cacheBackdrop: Boolean = false
}

val LocalBackdropHazeState = compositionLocalOf<HazeState?> { null }
val LocalChromeHazeState = compositionLocalOf<HazeState?> { null }
val LocalCompactTopEndReserve = compositionLocalOf { 0.dp }
/** Start inset reserved for the floating back button on phone sub-screens. */
val LocalCompactTopStartReserve = compositionLocalOf { 0.dp }
/** Bottom inset occupied by floating phone chrome (pill + gap + system nav bar) for scroll contentPadding. */
val LocalBottomChromePadding = compositionLocalOf { 0.dp }

object PolslShapes {
    val Card: Shape = RoundedCornerShape(22.dp)
    /** Hover, press and selection highlight of every list row. */
    val Row: Shape = RoundedCornerShape(12.dp)
    /** Distance from the edge of a row highlight to the row content. */
    val RowInset = 10.dp
    val InnerCard: Shape = RoundedCornerShape(16.dp)
    val Hero: Shape = RoundedCornerShape(24.dp)
    val Pill: Shape = CircleShape
    val Rail: Shape = RoundedCornerShape(24.dp)
    val Dialog: Shape = RoundedCornerShape(26.dp)
}

/** Base window/root background for a polarity (used by the theme and by platform window/splash backgrounds). */
fun presetBackgroundColor(preset: ThemePreset): Color = when (preset) {
    ThemePreset.LIGHT -> Color(0xFFF6F7F9)
    ThemePreset.OBSIDIAN -> Color(0xFF0B0B0B)
}

@Composable
fun PolslHubTheme(
    preset: ThemePreset,
    backdropHazeState: HazeState?,
    chromeHazeState: HazeState?,
    accent: ThemeAccent = ThemeAccent.BLUE,
    content: @Composable () -> Unit,
) {
    val palette = polslPalette(preset, accent)
    val colorScheme = if (palette.isLight) {
        val bg = presetBackgroundColor(preset)
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accentCoral,
            onSecondary = palette.onAccent,
            background = bg,
            onBackground = palette.textPrimary,
            surface = palette.dialogSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceCard,
            onSurfaceVariant = palette.textSecondary,
            error = palette.accentRose,
            onError = Color.White,
        )
    } else {
        val bg = presetBackgroundColor(preset)
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accentCoral,
            onSecondary = palette.onAccent,
            background = bg,
            onBackground = palette.textPrimary,
            surface = palette.dialogSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceCard,
            onSurfaceVariant = palette.textSecondary,
            error = palette.accentRose,
            onError = Color.White,
        )
    }

    val shadow = palette.textShadow
    val typography = Typography(
        displayMedium = TextStyle(
            fontSize = 36.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = palette.textPrimary,
            shadow = shadow,
        ),
        headlineLarge = TextStyle(
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            color = palette.textPrimary,
            shadow = shadow,
        ),
        headlineMedium = TextStyle(
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            color = palette.textPrimary,
            shadow = shadow,
        ),
        titleLarge = TextStyle(
            fontSize = 17.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            shadow = shadow,
        ),
        titleMedium = TextStyle(
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            shadow = shadow,
        ),
        bodyLarge = TextStyle(
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
            color = palette.textPrimary,
            shadow = shadow,
        ),
        bodyMedium = TextStyle(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Normal,
            color = palette.textSecondary,
            shadow = shadow,
        ),
        labelLarge = TextStyle(
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            shadow = shadow,
        ),
        labelMedium = TextStyle(
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textSecondary,
            shadow = shadow,
        ),
        labelSmall = TextStyle(
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textTertiary,
        ),
    )

    CompositionLocalProvider(
        LocalPolslColors provides palette,
        LocalBackdropHazeState provides backdropHazeState,
        LocalChromeHazeState provides chromeHazeState,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}

/**
 * Applies frosted glass surface tint + subtle vertical top sheen + light-refracting border.
 * Live Skia blur (`hazeEffect`) is opt-in via [enableLiveBlur] for floating overlays that sit
 * over scrolled content; content cards over the static mesh backdrop skip per-frame Gaussian blur.
 */
fun Modifier.frostedGlass(
    hazeState: HazeState?,
    shape: Shape = PolslShapes.Card,
    tint: Color,
    bevelBrush: Brush,
    blurRadius: Dp = 24.dp,
    borderWidth: Dp = 1.dp,
    enableLiveBlur: Boolean = false,
    backgroundColor: Color = Color.Transparent,
    noiseFactor: Float = 0.03f,
    /** Non-live fallback only: false = clean flat fill (no gradient sheen), for chips/buttons inside sheets and cards. */
    sheen: Boolean = true,
): Modifier {
    val clipped = this.clip(shape)
    val surface = if (enableLiveBlur && hazeState != null && !PerfFlags.noBlur) {
        clipped.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = backgroundColor,
                tint = HazeTint(tint),
                blurRadius = blurRadius,
                noiseFactor = noiseFactor,
            ),
        )
    } else {
        val isBrightSurface = (tint.red + tint.green + tint.blue) > 1.8f
        val topSheen = Color.White.copy(alpha = if (isBrightSurface) 0.22f else 0.065f)
        if (sheen) {
            clipped
                .background(tint, shape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(topSheen, Color.Transparent),
                    ),
                    shape = shape,
                )
        } else {
            clipped.background(tint, shape)
        }
    }
    return surface.border(width = borderWidth, brush = bevelBrush, shape = shape)
}

/**
 * Light-catching vertical bevel brush shared by floating frosted-glass chrome
 * (bottom nav pill, top floating action buttons, selected glass pills).
 */
fun floatingGlassBevel(colors: PolslColors): Brush = if (colors.isLight) {
    Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.72f),
            colors.textPrimary.copy(alpha = 0.09f),
            colors.textPrimary.copy(alpha = 0.14f),
        ),
    )
} else {
    Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.14f),
        ),
    )
}

/**
 * Applies the floating live-blur frosted glass treatment (matching the phone bottom nav pill)
 * when [enableLiveBlur] is true and [hazeState] is available; otherwise falls back to the
 * translucent [frostedGlass] surface.
 */
fun Modifier.floatingGlassSurface(
    colors: PolslColors,
    hazeState: HazeState?,
    shape: Shape,
    enableLiveBlur: Boolean,
    fallbackTint: Color = colors.glassPillTint,
    liveBlurTintAlpha: Float = if (colors.isLight) 0.48f else 0.40f,
    blurRadius: Dp = 28.dp,
): Modifier {
    val liveBlur = enableLiveBlur && hazeState != null && !PerfFlags.noBlur
    return if (liveBlur) {
        this.frostedGlass(
            hazeState = hazeState,
            shape = shape,
            tint = fallbackTint.copy(alpha = liveBlurTintAlpha),
            bevelBrush = floatingGlassBevel(colors),
            blurRadius = blurRadius,
            borderWidth = 0.85.dp,
            enableLiveBlur = true,
            backgroundColor = presetBackgroundColor(colors.preset),
            noiseFactor = 0.02f,
        )
    } else {
        this.frostedGlass(
            hazeState = null,
            shape = shape,
            tint = fallbackTint,
            bevelBrush = SolidColor(colors.textPrimary.copy(alpha = 0.12f)),
            blurRadius = 20.dp,
            enableLiveBlur = false,
            sheen = false,
        )
    }
}

fun Modifier.glassSurface(
    hazeState: HazeState?,
    shape: Shape = PolslShapes.Card,
    tint: Color,
    bevelBrush: Brush,
    blurRadius: Dp = 24.dp,
    borderWidth: Dp = 1.dp,
    enableLiveBlur: Boolean = false,
): Modifier = frostedGlass(hazeState, shape, tint, bevelBrush, blurRadius, borderWidth, enableLiveBlur)

/**
 * Full-bleed flat theme background.
 */
@Composable
fun PolslFrostedBackdrop(
    preset: ThemePreset,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") solid: Boolean = false,
) {
    Spacer(modifier = modifier.fillMaxSize().background(presetBackgroundColor(preset)))
}

@Composable
fun FrostedBackdrop(
    preset: ThemePreset,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
) = PolslFrostedBackdrop(preset = preset, modifier = modifier, solid = solid)
