package pl.polslhub.ui.components

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

actual val supportsMailOverlayBlur: Boolean = false

@Composable
actual fun OverlayWindowDim(amount: Float) {
    val view = LocalView.current
    SideEffect {
        var node: Any? = view
        while (node != null) {
            if (node is DialogWindowProvider) {
                node.window.setDimAmount(amount)
                return@SideEffect
            }
            node = (node as? View)?.parent
        }
    }
}
