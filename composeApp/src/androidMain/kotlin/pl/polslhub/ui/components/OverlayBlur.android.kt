package pl.polslhub.ui.components

import android.graphics.Rect
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

actual val supportsMailOverlayBlur: Boolean = false

@OptIn(ExperimentalComposeUiApi::class)
actual fun platformOverlayDialogProperties(): DialogProperties = DialogProperties(
    usePlatformDefaultWidth = false,
    decorFitsSystemWindows = false,
)

private fun findDialogWindow(view: View): Window? {
    var node: Any? = view
    while (node != null) {
        if (node is DialogWindowProvider) {
            return node.window
        }
        node = (node as? View)?.parent
    }
    return null
}

@Composable
actual fun ConfigureOverlayDialogWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        findDialogWindow(view)?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val currentMode = window.attributes.softInputMode
            @Suppress("DEPRECATION")
            val desiredMode =
                (currentMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE) or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (currentMode != desiredMode) {
                window.setSoftInputMode(desiredMode)
            }
        }
        onDispose {}
    }
}

@Composable
actual fun OverlayWindowDim(amount: Float) {
    val view = LocalView.current
    SideEffect {
        findDialogWindow(view)?.setDimAmount(amount)
    }
}

@Composable
actual fun platformImeBottom(): Dp {
    val view = LocalView.current
    val density = LocalDensity.current
    var imePx by remember { mutableIntStateOf(0) }
    DisposableEffect(view) {
        val rect = Rect()
        val update = {
            val root = view.rootView
            root.getWindowVisibleDisplayFrame(rect)
            val covered = (root.height - rect.bottom).coerceAtLeast(0)
            // Ignore the navigation bar / small differences: only a real keyboard (> 18% of the window).
            imePx = if (root.height > 0 && covered > root.height * 0.18f) covered else 0
        }
        val observer = view.viewTreeObserver
        val listener = android.view.ViewTreeObserver.OnGlobalLayoutListener { update() }
        observer.addOnGlobalLayoutListener(listener)
        update()
        onDispose {
            val o = view.viewTreeObserver
            if (o.isAlive) o.removeOnGlobalLayoutListener(listener)
        }
    }
    return with(density) { imePx.toDp() }
}
