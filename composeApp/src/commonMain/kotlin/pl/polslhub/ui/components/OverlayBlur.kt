package pl.polslhub.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import pl.polslhub.ui.theme.LocalPolslColors

/**
 * Haze state of the app content that overlay cards (menus, sheets, dialogs, banners) blur through.
 * Provided at the app root; null means "no card blur" (setting off, API < 31, desktop, Mail tab with
 * its native WebView) and overlays fall back to the opaque surface. Haze 1.5 maps the effect's
 * on-screen position onto the source layer, so it works from separate Popup/Dialog windows too:
 * only the card's own bounds are blurred, the rest of the screen stays sharp.
 */
val LocalOverlayHazeState = compositionLocalOf<HazeState?> { null }

/** Translucent tint alpha used over the live blur; dark themes need a bit less to keep text readable. */
internal const val OVERLAY_BLUR_ALPHA_LIGHT = 0.72f
internal const val OVERLAY_BLUR_ALPHA_DARK = 0.6f

/** True when overlay cards should be frosted glass. */
@Composable
fun rememberOverlayBlur(): Boolean = LocalOverlayHazeState.current != null

/**
 * Overlay surface color: translucent when [blurActive], fully opaque otherwise so content behind
 * never shows through unblurred.
 */
fun overlaySurfaceColor(base: Color, blurActive: Boolean, isLightTheme: Boolean): Color {
    val alpha = when {
        !blurActive -> 1f
        isLightTheme -> OVERLAY_BLUR_ALPHA_LIGHT
        else -> OVERLAY_BLUR_ALPHA_DARK
    }
    return base.copy(alpha = alpha)
}

@Composable
fun overlaySurfaceColor(blurActive: Boolean): Color {
    val colors = LocalPolslColors.current
    return overlaySurfaceColor(colors.dialogSurface, blurActive, colors.isLight)
}

/**
 * Container color to hand to Material overlay containers (DropdownMenu, ModalBottomSheet): transparent
 * when [overlayCard] paints the frosted surface itself, the opaque dialog surface otherwise.
 */
@Composable
fun overlayContainerColor(): Color =
    if (rememberOverlayBlur()) Color.Transparent else LocalPolslColors.current.dialogSurface

/**
 * Paints the card background: blurred app content under the card's bounds plus a translucent tint,
 * clipped to [shape]; or the opaque surface when blur is unavailable. Apply to the card itself.
 */
@Composable
fun Modifier.overlayCard(shape: Shape): Modifier {
    val hazeState = LocalOverlayHazeState.current
    val colors = LocalPolslColors.current
    if (hazeState == null) return this.clip(shape).background(colors.dialogSurface, shape)
    val tint = overlaySurfaceColor(colors.dialogSurface, blurActive = true, isLightTheme = colors.isLight)
    return this.clip(shape).hazeEffect(
        state = hazeState,
        style = HazeStyle(
            backgroundColor = Color.Transparent,
            tint = HazeTint(tint),
            blurRadius = 28.dp,
            noiseFactor = 0.03f,
        ),
    )
}

/**
 * Body of a ModalBottomSheet (pass `containerColor = overlayContainerColor()` and `dragHandle = null`):
 * the frosted card is painted here, inside the sheet, so it follows the sheet's drag/offset animation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlaySheetBody(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().overlayCard(BottomSheetDefaults.ExpandedShape)) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BottomSheetDefaults.DragHandle()
        }
        content()
    }
}

/** Lightens the window dim of a Dialog window while the card itself is blurred. No-op on desktop. */
@Composable
expect fun OverlayWindowDim(amount: Float)
