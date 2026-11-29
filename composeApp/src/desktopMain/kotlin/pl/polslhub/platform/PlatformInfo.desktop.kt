package pl.polslhub.platform

import java.awt.GraphicsEnvironment
import java.awt.SystemTray

actual object PlatformInfo {
    actual val supportsTray: Boolean by lazy {
        !GraphicsEnvironment.isHeadless() && runCatching { SystemTray.isSupported() }.getOrDefault(false)
    }
}
