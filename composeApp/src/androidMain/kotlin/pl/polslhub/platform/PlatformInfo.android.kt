package pl.polslhub.platform

actual object PlatformInfo {
    actual val supportsTray: Boolean = false
    actual val hasOverlayBlurSetting: Boolean = true
    actual val supportsOverlayBlur: Boolean = android.os.Build.VERSION.SDK_INT >= 31
    actual val supportsProgressiveBlur: Boolean = android.os.Build.VERSION.SDK_INT >= 33
    actual val supportsAutostart: Boolean = false
    actual val supportsNotificationStyle: Boolean = false
}
