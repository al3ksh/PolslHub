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
import pl.polslhub.app.OneUiThemePreset

@Immutable
data class PolslColors(
    val preset: OneUiThemePreset,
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
) {
    val gridQuarterLine: Color get() = gridHalfLine.copy(alpha = gridHalfLine.alpha * 0.55f)

    // Compatibility aliases so existing callers remain concise
    val glassTint: Color get() = surfaceGlass
    val glassStrongTint: Color get() = surfaceElevated
    val primaryText: Color get() = textPrimary
    val secondaryText: Color get() = textSecondary
    val mutedText: Color get() = textTertiary
}

typealias OneUiPalette = PolslColors

private fun lightPolslPalette(
    preset: OneUiThemePreset,
    surfaceTint: Color,
    elevatedTint: Color = Color.White.copy(alpha = 0.94f),
    dialogSurface: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    inkTertiary: Color,
    accent: Color,
    accentBlue: Color,
    accentCoral: Color = Color(0xFFEA580C),
    accentEmerald: Color = Color(0xFF059669),
    accentAmber: Color = Color(0xFFD97706),
    accentRose: Color = Color(0xFFE11D48),
): PolslColors {
    val borderTop = inkPrimary.copy(alpha = 0.09f)
    val borderBottom = inkPrimary.copy(alpha = 0.05f)
    return PolslColors(
        preset = preset,
        isLight = true,
        surfaceGlass = surfaceTint.copy(alpha = 0.78f),
        surfaceCard = surfaceTint.copy(alpha = 0.86f),
        surfaceElevated = elevatedTint,
        glassPillTint = surfaceTint.copy(alpha = 0.84f),
        glassActivePillTint = accent.copy(alpha = 0.14f),
        glassSubtleTint = inkPrimary.copy(alpha = 0.05f),
        hoverFill = inkPrimary.copy(alpha = 0.045f),
        inputFill = inkPrimary.copy(alpha = 0.04f),
        inputBorder = inkPrimary.copy(alpha = 0.14f),
        dialogSurface = dialogSurface,
        textPrimary = inkPrimary,
        textSecondary = inkSecondary,
        textTertiary = inkTertiary,
        onAccent = Color.White,
        textShadow = Shadow.None,
        borderTop = borderTop,
        borderBottom = borderBottom,
        divider = inkPrimary.copy(alpha = 0.08f),
        bevelBrush = Brush.linearGradient(listOf(borderTop, inkPrimary.copy(alpha = 0.06f), borderBottom)),
        strongBevelBrush = Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), inkPrimary.copy(alpha = 0.12f))),
        accent = accent,
        accentBlue = accentBlue,
        accentCoral = accentCoral,
        accentEmerald = accentEmerald,
        accentAmber = accentAmber,
        accentRose = accentRose,
        moodleTint = accentCoral.copy(alpha = 0.10f),
        urgentTint = accentRose.copy(alpha = 0.11f),
        gridLine = inkPrimary.copy(alpha = 0.08f),
        gridHalfLine = inkPrimary.copy(alpha = 0.035f),
    )
}

fun polslPalette(preset: OneUiThemePreset): PolslColors {
    return when (preset) {
        OneUiThemePreset.LIGHT -> lightPolslPalette(
            preset = preset,
            surfaceTint = Color.White,
            dialogSurface = Color(0xFAFFFFFF),
            inkPrimary = Color(0xFF0F172A),
            inkSecondary = Color(0xFF475569),
            inkTertiary = Color(0xFF64748B),
            accent = Color(0xFF2563EB),
            accentBlue = Color(0xFF2563EB),
        )

        OneUiThemePreset.LIGHT_PEACH -> lightPolslPalette(
            preset = preset,
            surfaceTint = Color(0xFFFFFBF7),
            dialogSurface = Color(0xFAFFFDFB),
            inkPrimary = Color(0xFF1C1917),
            inkSecondary = Color(0xFF57534E),
            inkTertiary = Color(0xFF78716C),
            accent = Color(0xFFEA580C),
            accentBlue = Color(0xFF2563EB),
        )

        OneUiThemePreset.LIGHT_MINT -> lightPolslPalette(
            preset = preset,
            surfaceTint = Color(0xFFF7FCFA),
            dialogSurface = Color(0xFAF8FCFA),
            inkPrimary = Color(0xFF0F172A),
            inkSecondary = Color(0xFF3F554E),
            inkTertiary = Color(0xFF5E756D),
            accent = Color(0xFF059669),
            accentBlue = Color(0xFF0284C7),
        )

        OneUiThemePreset.LIGHT_LAVENDER -> lightPolslPalette(
            preset = preset,
            surfaceTint = Color(0xFFFAF8FF),
            dialogSurface = Color(0xFAFBF9FF),
            inkPrimary = Color(0xFF0F172A),
            inkSecondary = Color(0xFF4C4766),
            inkTertiary = Color(0xFF6B6687),
            accent = Color(0xFF7C3AED),
            accentBlue = Color(0xFF4F46E5),
        )

        OneUiThemePreset.LIGHT_PAPER -> lightPolslPalette(
            preset = preset,
            surfaceTint = Color(0xFFFFFCF5),
            elevatedTint = Color(0xFFFFFEFA).copy(alpha = 0.95f),
            dialogSurface = Color(0xFAFCF9F2),
            inkPrimary = Color(0xFF1C1917),
            inkSecondary = Color(0xFF57534E),
            inkTertiary = Color(0xFF78716C),
            accent = Color(0xFFB45309),
            accentBlue = Color(0xFF2563EB),
            accentCoral = Color(0xFFC2410C),
            accentEmerald = Color(0xFF047857),
            accentAmber = Color(0xFFB45309),
            accentRose = Color(0xFFBE123C),
        )

        OneUiThemePreset.MIDNIGHT -> {
            val borderTop = Color.White.copy(alpha = 0.13f)
            val borderBottom = Color.White.copy(alpha = 0.04f)
            PolslColors(
                preset = preset,
                isLight = false,
                surfaceGlass = Color(0xFF0C1426).copy(alpha = 0.48f),
                surfaceCard = Color(0xFF101A32).copy(alpha = 0.56f),
                surfaceElevated = Color(0xFF162445).copy(alpha = 0.66f),
                glassPillTint = Color(0xFF0E172E).copy(alpha = 0.54f),
                glassActivePillTint = Color(0xFF3B82F6).copy(alpha = 0.38f),
                glassSubtleTint = Color.White.copy(alpha = 0.06f),
                hoverFill = Color.White.copy(alpha = 0.055f),
                inputFill = Color(0xFF070D1B).copy(alpha = 0.55f),
                inputBorder = Color.White.copy(alpha = 0.14f),
                dialogSurface = Color(0xF60B1222),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFCBD5E1),
                textTertiary = Color(0xFF94A3B8),
                onAccent = Color.White,
                textShadow = Shadow.None,
                borderTop = borderTop,
                borderBottom = borderBottom,
                divider = Color.White.copy(alpha = 0.08f),
                bevelBrush = Brush.linearGradient(listOf(borderTop, Color.White.copy(alpha = 0.07f), borderBottom)),
                strongBevelBrush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.10f), borderBottom)),
                accent = Color(0xFF60A5FA),
                accentBlue = Color(0xFF60A5FA),
                accentCoral = Color(0xFFFF8A5B),
                accentEmerald = Color(0xFF34D399),
                accentAmber = Color(0xFFFBBF24),
                accentRose = Color(0xFFFB7185),
                moodleTint = Color(0xFFEA580C).copy(alpha = 0.22f),
                urgentTint = Color(0xFFFB7185).copy(alpha = 0.24f),
                gridLine = Color.White.copy(alpha = 0.08f),
                gridHalfLine = Color.White.copy(alpha = 0.035f),
            )
        }

        OneUiThemePreset.OBSIDIAN -> {
            val borderTop = Color.White.copy(alpha = 0.09f)
            val borderBottom = Color.White.copy(alpha = 0.03f)
            PolslColors(
                preset = preset,
                isLight = false,
                surfaceGlass = Color(0xFF11141B).copy(alpha = 0.88f),
                surfaceCard = Color(0xFF141821).copy(alpha = 0.90f),
                surfaceElevated = Color(0xFF191E2A).copy(alpha = 0.94f),
                glassPillTint = Color(0xFF11141B).copy(alpha = 0.90f),
                glassActivePillTint = Color(0xFF60A5FA).copy(alpha = 0.22f),
                glassSubtleTint = Color.White.copy(alpha = 0.045f),
                hoverFill = Color.White.copy(alpha = 0.05f),
                inputFill = Color(0xFF090B10).copy(alpha = 0.90f),
                inputBorder = Color.White.copy(alpha = 0.11f),
                dialogSurface = Color(0xF80D1016),
                textPrimary = Color(0xFFF1F5F9),
                textSecondary = Color(0xFF94A3B8),
                textTertiary = Color(0xFF64748B),
                onAccent = Color(0xFF04121F),
                textShadow = Shadow.None,
                borderTop = borderTop,
                borderBottom = borderBottom,
                divider = Color.White.copy(alpha = 0.07f),
                bevelBrush = Brush.linearGradient(listOf(borderTop, Color.White.copy(alpha = 0.05f), borderBottom)),
                strongBevelBrush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.07f), borderBottom)),
                accent = Color(0xFF60A5FA),
                accentBlue = Color(0xFF60A5FA),
                accentCoral = Color(0xFFFB923C),
                accentEmerald = Color(0xFF34D399),
                accentAmber = Color(0xFFFBBF24),
                accentRose = Color(0xFFFB7185),
                moodleTint = Color(0xFFEA580C).copy(alpha = 0.20f),
                urgentTint = Color(0xFFFB7185).copy(alpha = 0.22f),
                gridLine = Color.White.copy(alpha = 0.075f),
                gridHalfLine = Color.White.copy(alpha = 0.03f),
            )
        }

        OneUiThemePreset.GRAPHITE -> {
            val borderTop = Color.White.copy(alpha = 0.10f)
            val borderBottom = Color.White.copy(alpha = 0.03f)
            PolslColors(
                preset = preset,
                isLight = false,
                surfaceGlass = Color(0xFF181818).copy(alpha = 0.86f),
                surfaceCard = Color(0xFF1F1F1F).copy(alpha = 0.90f),
                surfaceElevated = Color(0xFF282828).copy(alpha = 0.94f),
                glassPillTint = Color(0xFF242424).copy(alpha = 0.90f),
                glassActivePillTint = Color.White.copy(alpha = 0.14f),
                glassSubtleTint = Color.White.copy(alpha = 0.055f),
                hoverFill = Color.White.copy(alpha = 0.06f),
                inputFill = Color(0xFF121212).copy(alpha = 0.88f),
                inputBorder = Color.White.copy(alpha = 0.12f),
                dialogSurface = Color(0xFA1B1B1B),
                textPrimary = Color(0xFFF4F4F5),
                textSecondary = Color(0xFFA1A1AA),
                textTertiary = Color(0xFF71717A),
                onAccent = Color(0xFF111111),
                textShadow = Shadow.None,
                borderTop = borderTop,
                borderBottom = borderBottom,
                divider = Color.White.copy(alpha = 0.08f),
                bevelBrush = Brush.linearGradient(listOf(borderTop, Color.White.copy(alpha = 0.06f), borderBottom)),
                strongBevelBrush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.08f), borderBottom)),
                accent = Color(0xFFD4D4D8),
                accentBlue = Color(0xFF60A5FA),
                accentCoral = Color(0xFFFB923C),
                accentEmerald = Color(0xFF34D399),
                accentAmber = Color(0xFFFBBF24),
                accentRose = Color(0xFFFB7185),
                moodleTint = Color(0xFFEA580C).copy(alpha = 0.20f),
                urgentTint = Color(0xFFFB7185).copy(alpha = 0.22f),
                gridLine = Color.White.copy(alpha = 0.085f),
                gridHalfLine = Color.White.copy(alpha = 0.035f),
            )
        }

        OneUiThemePreset.EMERALD -> {
            val borderTop = Color(0xFF6EE7B7).copy(alpha = 0.14f)
            val borderBottom = Color.White.copy(alpha = 0.03f)
            PolslColors(
                preset = preset,
                isLight = false,
                surfaceGlass = Color(0xFF0E1E1B).copy(alpha = 0.84f),
                surfaceCard = Color(0xFF112521).copy(alpha = 0.88f),
                surfaceElevated = Color(0xFF16302B).copy(alpha = 0.92f),
                glassPillTint = Color(0xFF0E1E1B).copy(alpha = 0.86f),
                glassActivePillTint = Color(0xFF34D399).copy(alpha = 0.24f),
                glassSubtleTint = Color.White.copy(alpha = 0.05f),
                hoverFill = Color.White.copy(alpha = 0.06f),
                inputFill = Color(0xFF081412).copy(alpha = 0.86f),
                inputBorder = Color(0xFF34D399).copy(alpha = 0.22f),
                dialogSurface = Color(0xF80A1916),
                textPrimary = Color(0xFFECFDF5),
                textSecondary = Color(0xFFA7F3D0).copy(alpha = 0.80f),
                textTertiary = Color(0xFF6EE7B7).copy(alpha = 0.58f),
                onAccent = Color(0xFF031D15),
                textShadow = Shadow.None,
                borderTop = borderTop,
                borderBottom = borderBottom,
                divider = Color.White.copy(alpha = 0.08f),
                bevelBrush = Brush.linearGradient(listOf(borderTop, Color(0xFF34D399).copy(alpha = 0.06f), borderBottom)),
                strongBevelBrush = Brush.linearGradient(listOf(Color(0xFF6EE7B7).copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f), borderBottom)),
                accent = Color(0xFF34D399),
                accentBlue = Color(0xFF38BDF8),
                accentCoral = Color(0xFFFB923C),
                accentEmerald = Color(0xFF34D399),
                accentAmber = Color(0xFFFBBF24),
                accentRose = Color(0xFFFB7185),
                moodleTint = Color(0xFFEA580C).copy(alpha = 0.20f),
                urgentTint = Color(0xFFFB7185).copy(alpha = 0.22f),
                gridLine = Color.White.copy(alpha = 0.08f),
                gridHalfLine = Color.White.copy(alpha = 0.035f),
            )
        }

        OneUiThemePreset.AMETHYST -> {
            val borderTop = Color(0xFFC4B5FD).copy(alpha = 0.14f)
            val borderBottom = Color.White.copy(alpha = 0.03f)
            PolslColors(
                preset = preset,
                isLight = false,
                surfaceGlass = Color(0xFF171126).copy(alpha = 0.84f),
                surfaceCard = Color(0xFF1D1530).copy(alpha = 0.88f),
                surfaceElevated = Color(0xFF251B3D).copy(alpha = 0.92f),
                glassPillTint = Color(0xFF171126).copy(alpha = 0.86f),
                glassActivePillTint = Color(0xFFA78BFA).copy(alpha = 0.26f),
                glassSubtleTint = Color.White.copy(alpha = 0.055f),
                hoverFill = Color.White.copy(alpha = 0.06f),
                inputFill = Color(0xFF0E091A).copy(alpha = 0.86f),
                inputBorder = Color(0xFFA78BFA).copy(alpha = 0.22f),
                dialogSurface = Color(0xF8130D20),
                textPrimary = Color(0xFFF5F3FF),
                textSecondary = Color(0xFFC4B5FD).copy(alpha = 0.82f),
                textTertiary = Color(0xFFA78BFA).copy(alpha = 0.60f),
                onAccent = Color(0xFF130926),
                textShadow = Shadow.None,
                borderTop = borderTop,
                borderBottom = borderBottom,
                divider = Color.White.copy(alpha = 0.08f),
                bevelBrush = Brush.linearGradient(listOf(borderTop, Color(0xFFA78BFA).copy(alpha = 0.06f), borderBottom)),
                strongBevelBrush = Brush.linearGradient(listOf(Color(0xFFC4B5FD).copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f), borderBottom)),
                accent = Color(0xFFA78BFA),
                accentBlue = Color(0xFF818CF8),
                accentCoral = Color(0xFFFB923C),
                accentEmerald = Color(0xFF34D399),
                accentAmber = Color(0xFFFBBF24),
                accentRose = Color(0xFFFB7185),
                moodleTint = Color(0xFFEA580C).copy(alpha = 0.20f),
                urgentTint = Color(0xFFFB7185).copy(alpha = 0.22f),
                gridLine = Color.White.copy(alpha = 0.08f),
                gridHalfLine = Color.White.copy(alpha = 0.035f),
            )
        }
    }
}

fun polslColorsFor(preset: OneUiThemePreset): PolslColors = polslPalette(preset)

val LocalPolslColors = compositionLocalOf { polslPalette(OneUiThemePreset.OBSIDIAN) }
val LocalOneUiPalette = LocalPolslColors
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

object PolslShapes {
    val Card: Shape = RoundedCornerShape(22.dp)
    val InnerCard: Shape = RoundedCornerShape(16.dp)
    val Hero: Shape = RoundedCornerShape(24.dp)
    val Pill: Shape = CircleShape
    val Rail: Shape = RoundedCornerShape(24.dp)
    val Dialog: Shape = RoundedCornerShape(26.dp)
}

typealias OneUiShapes = PolslShapes

/** Base window/root background for a preset (used by the theme and by platform window/splash backgrounds). */
fun presetBackgroundColor(preset: OneUiThemePreset): Color = when (preset) {
    OneUiThemePreset.LIGHT -> Color(0xFFEEF3FA)
    OneUiThemePreset.LIGHT_PEACH -> Color(0xFFF7EFEA)
    OneUiThemePreset.LIGHT_MINT -> Color(0xFFECF8F4)
    OneUiThemePreset.LIGHT_LAVENDER -> Color(0xFFF4EFFD)
    OneUiThemePreset.LIGHT_PAPER -> Color(0xFFF7F4ED)
    OneUiThemePreset.OBSIDIAN -> Color(0xFF040507)
    OneUiThemePreset.GRAPHITE -> Color(0xFF101010)
    OneUiThemePreset.MIDNIGHT -> Color(0xFF070D1C)
    OneUiThemePreset.EMERALD -> Color(0xFF051210)
    OneUiThemePreset.AMETHYST -> Color(0xFF0B0714)
    else -> if (preset.isLight) Color(0xFFEEF3FA) else Color(0xFF040507)
}

@Composable
fun PolslHubTheme(
    preset: OneUiThemePreset,
    backdropHazeState: HazeState?,
    chromeHazeState: HazeState?,
    content: @Composable () -> Unit,
) {
    val palette = polslPalette(preset)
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
): Modifier {
    val clipped = this.clip(shape)
    val surface = if (enableLiveBlur && hazeState != null && !PerfFlags.noBlur) {
        clipped.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = Color.Transparent,
                tint = HazeTint(tint),
                blurRadius = blurRadius,
                noiseFactor = 0.03f,
            ),
        )
    } else {
        val isBrightSurface = (tint.red + tint.green + tint.blue) > 1.8f
        val topSheen = Color.White.copy(alpha = if (isBrightSurface) 0.22f else 0.065f)
        clipped
            .background(tint, shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(topSheen, Color.Transparent),
                ),
                shape = shape,
            )
    }
    return surface.border(width = borderWidth, brush = bevelBrush, shape = shape)
}

fun Modifier.oneUiGlass(
    hazeState: HazeState?,
    shape: Shape = PolslShapes.Card,
    tint: Color,
    bevelBrush: Brush,
    blurRadius: Dp = 24.dp,
    borderWidth: Dp = 1.dp,
    enableLiveBlur: Boolean = false,
): Modifier = frostedGlass(hazeState, shape, tint, bevelBrush, blurRadius, borderWidth, enableLiveBlur)

/**
 * Full-bleed static organic multi-stop mesh backdrop.
 */
@Composable
fun PolslFrostedBackdrop(
    preset: OneUiThemePreset,
    modifier: Modifier = Modifier,
) {
    if (PerfFlags.cacheBackdrop) {
        // Desktop: the three full-screen radial gradients were being re-recorded and re-rasterised on every
        // frame of every transition. Rasterise once per (size, preset) and just blit the bitmap afterwards.
        androidx.compose.runtime.key(preset) {
            Spacer(
                modifier = modifier.fillMaxSize().drawWithCache {
                    val bmp = ImageBitmap(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                    CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(bmp), size) {
                        drawPolslBackdrop(preset)
                    }
                    onDrawBehind { drawImage(bmp) }
                },
            )
        }
    } else {
        Canvas(modifier = modifier.fillMaxSize()) { drawPolslBackdrop(preset) }
    }
}

private fun DrawScope.drawPolslBackdrop(preset: OneUiThemePreset) {
    run {
        val w = size.width
        val h = size.height
        val radiusMax = maxOf(w, h)
        val dx = 0f
        val dy = 0f

        when (preset) {
            OneUiThemePreset.LIGHT -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFEEF3FA),
                            0.50f to Color(0xFFE9F0FA),
                            1.00f to Color(0xFFE4ECF8),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFBFDBFE).copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF93C5FD).copy(alpha = 0.34f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.82f - dx, h * 0.26f - dy),
                        radius = radiusMax * 0.52f,
                    ),
                    radius = radiusMax * 0.52f,
                    center = Offset(w * 0.82f - dx, h * 0.26f - dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFDBEAFE).copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.78f + dx * 0.4f, h * 0.88f - dy),
                        radius = radiusMax * 0.56f,
                    ),
                    radius = radiusMax * 0.56f,
                    center = Offset(w * 0.78f + dx * 0.4f, h * 0.88f - dy),
                )
            }

            OneUiThemePreset.LIGHT_PEACH -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFEAF2FF),
                            0.52f to Color(0xFFF5EFF6),
                            1.00f to Color(0xFFFCE6D8),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFBAE6FD).copy(alpha = 0.52f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFECDD3).copy(alpha = 0.34f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.82f - dx, h * 0.28f - dy),
                        radius = radiusMax * 0.52f,
                    ),
                    radius = radiusMax * 0.52f,
                    center = Offset(w * 0.82f - dx, h * 0.28f - dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFDBA74).copy(alpha = 0.36f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.78f + dx * 0.4f, h * 0.88f - dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.78f + dx * 0.4f, h * 0.88f - dy),
                )
            }

            OneUiThemePreset.LIGHT_MINT -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFECF8F4),
                            0.52f to Color(0xFFE1F2EC),
                            1.00f to Color(0xFFE8F3F7),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFA7F3D0).copy(alpha = 0.48f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFBAE6FD).copy(alpha = 0.34f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.84f - dx, h * 0.26f - dy),
                        radius = radiusMax * 0.52f,
                    ),
                    radius = radiusMax * 0.52f,
                    center = Offset(w * 0.84f - dx, h * 0.26f - dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF99F6E4).copy(alpha = 0.36f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.76f + dx * 0.4f, h * 0.86f - dy),
                        radius = radiusMax * 0.56f,
                    ),
                    radius = radiusMax * 0.56f,
                    center = Offset(w * 0.76f + dx * 0.4f, h * 0.86f - dy),
                )
            }

            OneUiThemePreset.LIGHT_LAVENDER -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFF4EFFD),
                            0.52f to Color(0xFFEAE3FA),
                            1.00f to Color(0xFFEFF2FA),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFDDD6FE).copy(alpha = 0.58f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFC7D2FE).copy(alpha = 0.38f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.82f - dx, h * 0.24f - dy),
                        radius = radiusMax * 0.52f,
                    ),
                    radius = radiusMax * 0.52f,
                    center = Offset(w * 0.82f - dx, h * 0.24f - dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE9D5FF).copy(alpha = 0.42f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.78f + dx * 0.4f, h * 0.88f - dy),
                        radius = radiusMax * 0.56f,
                    ),
                    radius = radiusMax * 0.56f,
                    center = Offset(w * 0.78f + dx * 0.4f, h * 0.88f - dy),
                )
            }

            OneUiThemePreset.LIGHT_PAPER -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFF7F4ED),
                            0.52f to Color(0xFFF3EEE4),
                            1.00f to Color(0xFFEEE9DE),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFDE68A).copy(alpha = 0.24f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                        radius = radiusMax * 0.56f,
                    ),
                    radius = radiusMax * 0.56f,
                    center = Offset(w * 0.18f + dx, h * 0.16f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFED7AA).copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.80f - dx, h * 0.82f - dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.80f - dx, h * 0.82f - dy),
                )
            }

            OneUiThemePreset.MIDNIGHT -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF070D1C),
                            0.48f to Color(0xFF0E2046),
                            1.00f to Color(0xFF162040),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1D4ED8).copy(alpha = 0.30f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.20f + dx, h * 0.18f + dy),
                        radius = radiusMax * 0.60f,
                    ),
                    radius = radiusMax * 0.60f,
                    center = Offset(w * 0.20f + dx, h * 0.18f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF4338CA).copy(alpha = 0.26f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.84f - dx, h * 0.72f - dy),
                        radius = radiusMax * 0.62f,
                    ),
                    radius = radiusMax * 0.62f,
                    center = Offset(w * 0.84f - dx, h * 0.72f - dy),
                )
            }

            OneUiThemePreset.OBSIDIAN -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF040507),
                            0.50f to Color(0xFF090B10),
                            1.00f to Color(0xFF050609),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF60A5FA).copy(alpha = 0.055f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.20f + dx, h * 0.18f + dy),
                        radius = radiusMax * 0.55f,
                    ),
                    radius = radiusMax * 0.55f,
                    center = Offset(w * 0.20f + dx, h * 0.18f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1E293B).copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.82f - dx, h * 0.78f - dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.82f - dx, h * 0.78f - dy),
                )
            }

            OneUiThemePreset.GRAPHITE -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF101010),
                            0.50f to Color(0xFF161616),
                            1.00f to Color(0xFF121212),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF262626).copy(alpha = 0.20f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.22f + dx, h * 0.16f + dy),
                        radius = radiusMax * 0.56f,
                    ),
                    radius = radiusMax * 0.56f,
                    center = Offset(w * 0.22f + dx, h * 0.16f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1E1E1E).copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.80f - dx, h * 0.80f - dy),
                        radius = radiusMax * 0.60f,
                    ),
                    radius = radiusMax * 0.60f,
                    center = Offset(w * 0.80f - dx, h * 0.80f - dy),
                )
            }

            OneUiThemePreset.EMERALD -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF051210),
                            0.52f to Color(0xFF0B221D),
                            1.00f to Color(0xFF08171C),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF10B981).copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.20f + dx, h * 0.20f + dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.20f + dx, h * 0.20f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0D9488).copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.84f - dx, h * 0.74f - dy),
                        radius = radiusMax * 0.60f,
                    ),
                    radius = radiusMax * 0.60f,
                    center = Offset(w * 0.84f - dx, h * 0.74f - dy),
                )
            }

            OneUiThemePreset.AMETHYST -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF0B0714),
                            0.52f to Color(0xFF180F2D),
                            1.00f to Color(0xFF0E1224),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8B5CF6).copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.22f + dx, h * 0.18f + dy),
                        radius = radiusMax * 0.58f,
                    ),
                    radius = radiusMax * 0.58f,
                    center = Offset(w * 0.22f + dx, h * 0.18f + dy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF6366F1).copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.82f - dx, h * 0.76f - dy),
                        radius = radiusMax * 0.60f,
                    ),
                    radius = radiusMax * 0.60f,
                    center = Offset(w * 0.82f - dx, h * 0.76f - dy),
                )
            }
        }
    }
}

@Composable
fun OneUiFrostedBackdrop(
    preset: OneUiThemePreset,
    modifier: Modifier = Modifier,
) = PolslFrostedBackdrop(preset = preset, modifier = modifier)
