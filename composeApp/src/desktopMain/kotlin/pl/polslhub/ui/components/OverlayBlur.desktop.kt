package pl.polslhub.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

actual val supportsMailOverlayBlur: Boolean = true

actual fun platformOverlayDialogProperties(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false)

@Composable
actual fun ConfigureOverlayDialogWindow() = Unit

@Composable
actual fun OverlayWindowDim(amount: Float) = Unit

@androidx.compose.runtime.Composable
actual fun platformImeBottom(): androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp(0f)
