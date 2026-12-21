package pl.polslhub.platform

import java.awt.GraphicsEnvironment
import java.awt.SystemTray

internal object DesktopOs {
    private val osName: String = System.getProperty("os.name", "").lowercase()

    val isWindows: Boolean = osName.contains("win")
    val isLinux: Boolean = osName.contains("linux")
    val isMac: Boolean = osName.contains("mac")

    fun isLinuxWayland(
        linux: Boolean = isLinux,
        waylandDisplay: String? = System.getenv("WAYLAND_DISPLAY"),
        xdgSessionType: String? = System.getenv("XDG_SESSION_TYPE"),
    ): Boolean {
        if (!linux) return false
        return !waylandDisplay.isNullOrBlank() || xdgSessionType.equals("wayland", ignoreCase = true)
    }
}

actual object PlatformInfo {
    actual val hasOverlayBlurSetting: Boolean = true
    actual val supportsOverlayBlur: Boolean = true
    actual val supportsAutostart: Boolean = DesktopOs.isWindows
    actual val supportsNotificationStyle: Boolean = DesktopOs.isWindows
    actual val systemThemeModeLabel: String = "Jak system"
    actual val systemThemeSubject: String = "systemem"
    actual val supportsTray: Boolean by lazy {
        if (GraphicsEnvironment.isHeadless()) return@lazy false
        // AWT SystemTray relies on legacy XEmbed, which is absent on pure Wayland compositors
        // such as Hyprland/Omarchy; hiding the close-to-tray option prevents invisible windows.
        if (DesktopOs.isLinuxWayland()) return@lazy false
        runCatching { SystemTray.isSupported() }.getOrDefault(false)
    }
}
