package pl.polslhub.ui.components

import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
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
