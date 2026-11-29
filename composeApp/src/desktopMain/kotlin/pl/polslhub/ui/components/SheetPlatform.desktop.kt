package pl.polslhub.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

internal actual fun sheetDialogProperties(): DialogProperties = DialogProperties(usePlatformDefaultWidth = false)

@Composable
internal actual fun SheetWindowSetup() {}

internal actual val sheetDrawsOwnScrim: Boolean = false
