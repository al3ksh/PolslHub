package pl.polslhub.platform

/** Static facts about the platform the app runs on. */
expect object PlatformInfo {
    /** Desktop has a notification-area icon the app can hide into; Android does not. */
    val supportsTray: Boolean

    /** Android only: the settings screen offers the background-blur toggle (may be disabled below Android 12). */
    val hasOverlayBlurSetting: Boolean

    /** Cross-window blur behind overlays can work on this OS version (Android 12+). */
    val supportsOverlayBlur: Boolean

    /** Variable-radius progressive RenderEffect blur is supported natively (Android 13+, Desktop). */
    val supportsProgressiveBlur: Boolean

    /** Windows desktop only: whether the autostart setting is shown. */
    val supportsAutostart: Boolean

    /** Windows desktop only: whether the notification style selector is shown. */
    val supportsNotificationStyle: Boolean
}
