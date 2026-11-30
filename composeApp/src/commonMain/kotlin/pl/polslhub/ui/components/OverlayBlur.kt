package pl.polslhub.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import pl.polslhub.ui.theme.LocalPolslColors

/** User setting "Rozmycie tła". Provided once at the app root; overlays read it through [rememberOverlayBlur]. */
val LocalOverlayBlurEnabled = compositionLocalOf { true }

/**
 * Call inside overlay content (Dialog, ModalBottomSheet, DropdownMenu). Applies a real
 * background blur to the overlay's own window when the platform and the user setting allow it and
 * returns whether blur is active. Desktop and Android below 12 always return false. Reacts live to
 * the system turning blur off (battery saver) and back on.
 */
@Composable
expect fun rememberOverlayBlur(): Boolean

/** Translucent tint alpha used over a live blur; dark themes need a bit less to keep text readable. */
internal const val OVERLAY_BLUR_ALPHA_LIGHT = 0.72f
internal const val OVERLAY_BLUR_ALPHA_DARK = 0.6f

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
 * For overlays whose container color is a parameter evaluated outside the overlay window
 * (ModalBottomSheet, DropdownMenu): hoist the flag, feed it to the color, and call [TrackOverlayBlur]
 * from the content.
 */
@Composable
fun rememberOverlayBlurHolder(): MutableState<Boolean> = remember { mutableStateOf(false) }

@Composable
fun TrackOverlayBlur(holder: MutableState<Boolean>) {
    val active = rememberOverlayBlur()
    SideEffect { holder.value = active }
}
