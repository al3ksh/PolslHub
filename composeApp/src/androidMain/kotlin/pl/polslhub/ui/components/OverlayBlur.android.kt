package pl.polslhub.ui.components

import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import java.util.function.Consumer

private val BlurRadius = 28.dp
private const val DimWithBlur = 0.2f

@Composable
actual fun rememberOverlayBlur(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val enabled = LocalOverlayBlurEnabled.current
    val view = LocalView.current
    val radiusPx = with(LocalDensity.current) { BlurRadius.roundToPx() }
    val windowManager = remember(view) { view.context.getSystemService(WindowManager::class.java) }
    var systemBlur by remember(windowManager) { mutableStateOf(windowManager.isCrossWindowBlurEnabled) }
    DisposableEffect(windowManager) {
        val listener = Consumer<Boolean> { systemBlur = it }
        windowManager.addCrossWindowBlurEnabledListener(listener)
        onDispose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
    }
    val active = enabled && systemBlur
    DisposableEffect(view, active, radiusPx) {
        applyBlur(view, windowManager, active, radiusPx)
        onDispose { }
    }
    return active
}

private fun findDialogWindow(view: View): Window? {
    var node: Any? = view
    while (node != null) {
        if (node is DialogWindowProvider) return node.window
        node = (node as? View)?.parent
    }
    return null
}

private fun applyBlur(view: View, windowManager: WindowManager, active: Boolean, radiusPx: Int) {
    runCatching {
        val window = findDialogWindow(view)
        if (window != null) {
            val attrs = window.attributes
            if (active) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attrs.blurBehindRadius = radiusPx
                attrs.dimAmount = DimWithBlur
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attrs.blurBehindRadius = 0
                attrs.dimAmount = 0.6f
            }
            window.attributes = attrs
        } else {
            // Popup / sheet window added straight to WindowManager: the root view carries its params.
            val root = view.rootView
            val params = root.layoutParams as? WindowManager.LayoutParams ?: return@runCatching
            if (active) {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                params.blurBehindRadius = radiusPx
            } else {
                params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                params.blurBehindRadius = 0
            }
            windowManager.updateViewLayout(root, params)
        }
    }
}
