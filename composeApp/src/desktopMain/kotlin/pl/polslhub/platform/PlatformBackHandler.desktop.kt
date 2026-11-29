package pl.polslhub.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * Desktop counterpart of Android's OnBackPressedDispatcher: a stack of registered handlers where the
 * most recently registered enabled one wins. Triggered from Main.kt (mouse Back button, Alt+Left).
 */
object DesktopBackDispatcher {
    class Entry internal constructor(var enabled: Boolean, var onBack: () -> Unit)

    private val entries = mutableListOf<Entry>()

    internal fun register(enabled: Boolean, onBack: () -> Unit): Entry =
        Entry(enabled, onBack).also { synchronized(entries) { entries.add(it) } }

    internal fun unregister(entry: Entry) {
        synchronized(entries) { entries.remove(entry) }
    }

    /** Invokes the topmost enabled handler. Returns true when one consumed the event. */
    fun dispatch(): Boolean {
        val handler = synchronized(entries) { entries.lastOrNull { it.enabled } } ?: return false
        handler.onBack()
        return true
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val currentOnBack by rememberUpdatedState(onBack)
    val entry = remember { DesktopBackDispatcher.register(enabled) { currentOnBack() } }
    SideEffect { entry.enabled = enabled }
    DisposableEffect(entry) {
        onDispose { DesktopBackDispatcher.unregister(entry) }
    }
}
