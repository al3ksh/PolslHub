package pl.polslhub.platform

actual object DesktopAutostart {
    actual val isSupported: Boolean = false
    actual fun isEnabled(): Boolean = false
    actual fun setEnabled(enabled: Boolean): Boolean = false
}
