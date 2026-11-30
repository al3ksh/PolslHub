package pl.polslhub.platform

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import java.util.prefs.Preferences

actual object AppIconPlatform {
    private const val KEY = "app_icon_variant"
    private val prefs: Preferences? = runCatching { Preferences.userRoot().node("pl/polslhub") }.getOrNull()
    private val selected = mutableStateOf(
        AppIconVariant.fromId(runCatching { prefs?.get(KEY, null) }.getOrNull()),
    )

    /** Observable by the desktop window / tray wiring in Main.kt. */
    val selectedState: State<AppIconVariant> get() = selected

    actual val isSupported: Boolean = true

    actual fun current(): AppIconVariant = selected.value

    actual fun apply(variant: AppIconVariant): Boolean {
        selected.value = variant
        runCatching {
            prefs?.put(KEY, variant.id)
            prefs?.flush()
        }
        return true
    }
}
