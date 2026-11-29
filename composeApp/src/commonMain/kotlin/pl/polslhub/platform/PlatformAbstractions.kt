package pl.polslhub.platform

/**
 * Secure platform storage for OAuth tokens and Moodle access tokens.
 */
interface SecretStore {
    suspend fun get(key: String): String?
    suspend fun put(key: String, value: String)
    suspend fun delete(key: String)
    suspend fun clearAll()
}

/**
 * Platform integration bridge for browser launch, ICS export, notifications, and background sync.
 */
interface PlatformBridge {
    fun openBrowser(url: String)
    suspend fun exportIcs(filename: String, icsContent: String): Boolean
    fun showNotification(title: String, body: String, notificationId: Int)
    fun scheduleBackgroundSync(intervalHours: Long)
    fun cancelBackgroundSync()
}
