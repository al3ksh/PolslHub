package pl.polslhub.platform

import kotlinx.coroutines.flow.Flow

enum class NotificationChannelKind(val channelId: String) {
    PLAN_CHANGES("plan_changes"),
    GRADES("grades"),
    DEADLINES("deadlines"),
    MAIL("mail"),
    LESSONS("lessons"),
}

data class InAppNotification(
    val id: Int,
    val title: String,
    val body: String,
    val channel: NotificationChannelKind,
    val timestampEpochMs: Long,
)

/**
 * Extended notification contract allowing callers to target a specific notification channel.
 */
interface NotificationBridge {
    fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
    )
}

/**
 * Stream of notifications emitted on Desktop so in-app UI can display alerts alongside tray popups.
 */
interface InAppNotificationSource {
    val notifications: Flow<InAppNotification>
}
