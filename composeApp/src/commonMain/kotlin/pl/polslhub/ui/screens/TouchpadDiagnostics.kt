package pl.polslhub.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Opt-in diagnostics for the touchpad pager (enabled on desktop with env var / system property
 * `POLSLHUB_TOUCHPAD_LOG=1`; output goes to `%TEMP%/polslhub-touchpad.log`). Off by default:
 * [sink] is null and every call is a single null check.
 */
internal object TouchpadLog {
    @Volatile
    var sink: ((String) -> Unit)? = null

    val enabled: Boolean get() = sink != null

    inline fun log(message: () -> String) {
        val s = sink ?: return
        s(message())
    }

    fun describe(event: PointerEvent): String {
        val c = event.changes.firstOrNull()
        return "type=${typeName(event.type)} n=${event.changes.size} " +
            "pos=${c?.position?.x?.toInt()},${c?.position?.y?.toInt()} " +
            "scroll=${c?.scrollDelta?.x},${c?.scrollDelta?.y} consumed=${c?.isConsumed} " +
            "mods=${event.keyboardModifiers}"
    }

    private fun typeName(type: PointerEventType): String = when (type) {
        PointerEventType.Scroll -> "Scroll"
        PointerEventType.Move -> "Move"
        PointerEventType.Press -> "Press"
        PointerEventType.Release -> "Release"
        PointerEventType.Enter -> "Enter"
        PointerEventType.Exit -> "Exit"
        else -> type.toString()
    }
}

/** Logs every pointer event at [pass] on this node and never consumes anything. */
internal fun Modifier.touchpadDiagPointerLog(label: String, pass: PointerEventPass): Modifier =
    if (!TouchpadLog.enabled) this else pointerInput(label, pass) {
        awaitPointerEventScope {
            var lastMoveLogged = 0L
            while (true) {
                val event = awaitPointerEvent(pass)
                if (event.type == PointerEventType.Move) {
                    val now = touchpadClockMsSource()
                    if (now - lastMoveLogged < 250L) continue
                    lastMoveLogged = now
                }
                TouchpadLog.log { "[$label/$pass] ${TouchpadLog.describe(event)}" }
            }
        }
    }
