package pl.polslhub.platform

/**
 * Platform-specific autostart registration (Windows Registry `HKCU\...\Run` with `--minimized`).
 */
expect object DesktopAutostart {
    val isSupported: Boolean
    val isAvailable: Boolean
    fun isEnabled(): Boolean
    fun setEnabled(enabled: Boolean): Boolean
}
