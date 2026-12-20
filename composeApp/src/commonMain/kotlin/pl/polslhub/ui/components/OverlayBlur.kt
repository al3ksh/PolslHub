package pl.polslhub.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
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

/**
 * Tracks active Compose overlays (dialogs, command palette, dropdown menus, context menus,
 * bottom sheets) so heavyweight native views (such as WebView2 on Windows) can temporarily hide
 * themselves while an overlay is visible.
 */
object OverlayVisibilityTracker {
    private var activeOverlayIds by mutableStateOf(emptySet<Int>())

    val hasActiveOverlay: Boolean
        get() = activeOverlayIds.isNotEmpty()

    fun setActive(id: Int, active: Boolean) {
        activeOverlayIds = if (active) activeOverlayIds + id else activeOverlayIds - id
    }

    internal fun clearForTests() {
        activeOverlayIds = emptySet()
    }
}

/** Test/override CompositionLocal to force heavyweight native views hidden regardless of [OverlayVisibilityTracker]. */
val LocalSuppressHeavyweightOverlays = compositionLocalOf { false }

/** True while any Compose overlay is active or suppressed via [LocalSuppressHeavyweightOverlays]. */
@Composable
fun rememberShouldHideHeavyweightWebView(): Boolean =
    LocalSuppressHeavyweightOverlays.current || OverlayVisibilityTracker.hasActiveOverlay

/**
 * Registers an active overlay for the lifetime of its composition (or while [active] is true).
 * Used centrally by [overlayCard], [rememberOverlayFade], and [GlassDialog].
 */
@Composable
fun TrackActiveOverlay(active: Boolean = true) {
    val overlayId = remember { Any().hashCode() }
    DisposableEffect(overlayId, active) {
        OverlayVisibilityTracker.setActive(overlayId, active)
        onDispose {
            OverlayVisibilityTracker.setActive(overlayId, false)
        }
    }
}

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
fun Modifier.overlayCard(shape: Shape, alpha: () -> Float = { 1f }): Modifier {
    val hazeState = LocalOverlayHazeState.current
    val colors = LocalPolslColors.current
    val faded = this.then(TrackActiveOverlayElement).graphicsLayer { this.alpha = alpha() }
    if (hazeState == null) {
        val opaque = overlaySurfaceColor(colors.dialogSurface, blurActive = false, isLightTheme = colors.isLight)
        return faded.clip(shape).background(opaque, shape)
    }
    val tint = overlaySurfaceColor(colors.dialogSurface, blurActive = true, isLightTheme = colors.isLight)
    val style = remember(tint) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tint = HazeTint(tint),
            blurRadius = 28.dp,
            noiseFactor = 0.03f,
        )
    }
    return faded.clip(shape).hazeEffect(
        state = hazeState,
        style = style,
    ) { this.alpha = alpha() }
}

/** Visibility of a dropdown plus the alpha of its fade-out; see [rememberOverlayFade]. */
class OverlayFade(val expanded: Boolean, val alpha: () -> Float)

/**
 * Keeps a dropdown open while its card fades out, so a frosted (Haze) card doesn't vanish abruptly:
 * the blur layer ignores the menu's own exit animation. Pass [OverlayFade.expanded] to DropdownMenu
 * and [OverlayFade.alpha] to [overlayCard]. Opening is instant here; the menu's enter animation runs.
 */
@Composable
fun rememberOverlayFade(expanded: Boolean, durationMillis: Int = 160): OverlayFade {
    val anim = remember { Animatable(if (expanded) 1f else 0f) }
    var shown by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (expanded) {
            anim.snapTo(1f)
            shown = true
        } else if (shown) {
            anim.animateTo(0f, tween(durationMillis))
            shown = false
        }
    }
    TrackActiveOverlay(active = shown)
    return OverlayFade(expanded = shown, alpha = { anim.value })
}

/**
 * System bar and soft keyboard (IME) insets used by dialogs, sheets, and IME-aware layouts.
 * Override via [LocalOverlayWindowInsets] in tests to simulate system bars and an open keyboard.
 */
@Immutable
data class OverlayWindowInsets(
    val statusTop: Dp = 0.dp,
    val navBottom: Dp = 0.dp,
    val imeBottom: Dp = 0.dp,
) {
    val bottomClearance: Dp get() = maxOf(navBottom, imeBottom)
    val isImeVisible: Boolean get() = imeBottom > 0.dp
}

val LocalOverlayWindowInsets = compositionLocalOf<OverlayWindowInsets?> { null }

@Composable
fun rememberOverlayWindowInsets(): OverlayWindowInsets {
    LocalOverlayWindowInsets.current?.let { return it }
    // Compose's ime inset can stay 0 inside Dialog windows on some devices/keyboards; the platform
    // fallback measures the keyboard from the window's visible frame so dialogs still shrink above it.
    val composeIme = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val platformIme = platformImeBottom()
    return OverlayWindowInsets(
        statusTop = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding(),
        navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        imeBottom = maxOf(composeIme, platformIme),
    )
}

/**
 * Body of a ModalBottomSheet (pass `containerColor = overlayContainerColor()`, `dragHandle = null` and
 * `windowInsets = overlaySheetWindowInsets()`; or just use [OverlayModalBottomSheet]):
 * the frosted card is painted here, inside the sheet, so it follows the sheet's drag/offset animation.
 * The card background extends to the physical bottom edge (behind the navigation bar); only the content
 * is padded by the navigation bar / IME inset.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlaySheetBody(
    bottomInsets: WindowInsets? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedBottomInsets = bottomInsets ?: overlaySheetBottomWindowInsets()
    Column(modifier = Modifier.fillMaxWidth().overlayCard(BottomSheetDefaults.ExpandedShape)) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BottomSheetDefaults.DragHandle()
        }
        Column(modifier = Modifier.fillMaxWidth().windowInsetsPadding(resolvedBottomInsets), content = content)
    }
}

/** Window insets for sheets: only the status bar / display cutout (keeps the top clear); the bottom inset is applied by [OverlaySheetBody]. */
@Composable
fun overlaySheetWindowInsets(): WindowInsets {
    val override = LocalOverlayWindowInsets.current
    return if (override != null) {
        WindowInsets(top = override.statusTop)
    } else {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    }
}

/** Bottom window insets for sheets: navigation bar + soft keyboard (IME) so content stays above the keyboard. */
@Composable
fun overlaySheetBottomWindowInsets(): WindowInsets {
    val override = LocalOverlayWindowInsets.current
    return if (override != null) {
        WindowInsets(bottom = override.bottomClearance)
    } else {
        WindowInsets.navigationBars.union(WindowInsets.ime)
    }
}

/** Shared bottom sheet: frosted/opaque card reaching the screen bottom, content above the navigation bar and IME. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlayModalBottomSheet(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        containerColor = overlayContainerColor(),
        dragHandle = null,
        contentWindowInsets = { overlaySheetWindowInsets() },
    ) {
        OverlaySheetBody(content = content)
    }
}

/** True when overlays over the Mail destination can blur through [LocalOverlayHazeState]. */
expect val supportsMailOverlayBlur: Boolean

/** Platform-specific [DialogProperties] so Android dialogs opt out of decor fitting and receive IME insets. */
expect fun platformOverlayDialogProperties(): DialogProperties

/**
 * Soft keyboard height measured from the host window's visible frame (Android); 0.dp on desktop.
 * Fallback for when [WindowInsets.ime] is not delivered to the current (Dialog) window.
 */
@Composable
expect fun platformImeBottom(): Dp

/** Ensures the host Dialog window supports edge-to-edge and resize-on-IME on Android. No-op on desktop. */
@Composable
expect fun ConfigureOverlayDialogWindow()

/** Lightens the window dim of a Dialog window while the card itself is blurred. No-op on desktop. */
@Composable
expect fun OverlayWindowDim(amount: Float)

private data object TrackActiveOverlayElement : ModifierNodeElement<TrackActiveOverlayNode>() {
    override fun create(): TrackActiveOverlayNode = TrackActiveOverlayNode()
    override fun update(node: TrackActiveOverlayNode) = Unit
    override fun InspectorInfo.inspectableProperties() {
        name = "trackActiveOverlay"
    }
}

private class TrackActiveOverlayNode : Modifier.Node() {
    private val overlayId = Any().hashCode()

    override fun onAttach() {
        OverlayVisibilityTracker.setActive(overlayId, true)
    }

    override fun onDetach() {
        OverlayVisibilityTracker.setActive(overlayId, false)
    }
}
