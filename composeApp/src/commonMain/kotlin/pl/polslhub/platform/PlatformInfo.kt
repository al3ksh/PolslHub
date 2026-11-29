package pl.polslhub.platform

/** Static facts about the platform the app runs on. */
expect object PlatformInfo {
    /** Desktop has a notification-area icon the app can hide into; Android does not. */
    val supportsTray: Boolean
}
