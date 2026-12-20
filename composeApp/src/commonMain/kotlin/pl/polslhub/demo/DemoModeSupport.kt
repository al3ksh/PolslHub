package pl.polslhub.demo

import kotlin.concurrent.Volatile

/**
 * Platform gating for developer demo mode.
 *
 * - Android: `true` only when `BuildConfig.DEBUG` is `true` (release builds always return `false`).
 * - Desktop: `true` only in dev runs launched with `POLSLHUB_DEMO=1` or `-Ppolslhub.demo=1`;
 *   packaged desktop distributions (`jpackage.app-path` set) always return `false`.
 */
expect object DemoModeSupport {
    val isAvailable: Boolean
    val autoStart: Boolean
}

/** Pure flag evaluation shared between runtime gating and unit tests. */
object DemoModeFlags {
    fun isDesktopDemoEnabled(
        envValue: String?,
        propertyValue: String?,
        jpackageAppPath: String?,
    ): Boolean {
        if (!jpackageAppPath.isNullOrBlank()) return false
        return envValue?.trim() == "1" || propertyValue?.trim() == "1"
    }
}

/** Process-wide marker indicating whether the UI is currently running on fake demo data. */
object DemoModeSession {
    @Volatile
    var isDemoActive: Boolean = false
}
