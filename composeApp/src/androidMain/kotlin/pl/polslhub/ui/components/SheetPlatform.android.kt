package pl.polslhub.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

internal actual fun sheetDialogProperties(): DialogProperties = DialogProperties(
    usePlatformDefaultWidth = false,
    decorFitsSystemWindows = false,
)

@Composable
internal actual fun SheetWindowSetup() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    window?.setDimAmount(0f)
}

internal actual val sheetDrawsOwnScrim: Boolean = true
