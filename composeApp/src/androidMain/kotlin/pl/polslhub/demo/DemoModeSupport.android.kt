package pl.polslhub.demo

import pl.polslhub.BuildConfig

actual object DemoModeSupport {
    actual val isAvailable: Boolean = BuildConfig.DEBUG
    actual val autoStart: Boolean = false
}
