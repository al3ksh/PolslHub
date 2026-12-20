package pl.polslhub.demo

actual object DemoModeSupport {
    actual val isAvailable: Boolean
        get() = DemoModeFlags.isDesktopDemoEnabled(
            envValue = System.getenv("POLSLHUB_DEMO"),
            propertyValue = System.getProperty("POLSLHUB_DEMO"),
            jpackageAppPath = System.getProperty("jpackage.app-path"),
        )

    actual val autoStart: Boolean
        get() = isAvailable
}
