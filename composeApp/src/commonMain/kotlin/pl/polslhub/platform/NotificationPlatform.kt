package pl.polslhub.platform

import kotlinx.coroutines.flow.Flow
import pl.polslhub.AppDestination

enum class NotificationChannelKind(val channelId: String) {
    PLAN_CHANGES("plan_changes"),
    GRADES("grades"),
    DEADLINES("deadlines"),
    MAIL("mail"),
    LESSONS("lessons"),
    TESTS("tests"),
}

data class NotificationNavTarget(
    val destination: AppDestination,
    val itemId: String? = null,
    val channel: NotificationChannelKind? = null,
    val markSeen: Boolean = true,
)

/**
 * Pure mapping between notification channels / platform intent extras and in-app navigation targets.
 */
object NotificationTargetMapper {
    const val ACTION_OPEN_NOTIFICATION = "pl.polslhub.ACTION_OPEN_NOTIFICATION"
    const val EXTRA_DESTINATION = "polslhub_notif_destination"
    const val EXTRA_CHANNEL = "polslhub_notif_channel"
    const val EXTRA_ITEM_ID = "polslhub_notif_item_id"
    const val EXTRA_MARK_SEEN = "polslhub_notif_mark_seen"
    const val TEST_NOTIFICATION_ID = 1999

    fun destinationForChannel(channel: NotificationChannelKind): AppDestination = when (channel) {
        NotificationChannelKind.PLAN_CHANGES, NotificationChannelKind.LESSONS -> AppDestination.TIMETABLE
        NotificationChannelKind.GRADES, NotificationChannelKind.TESTS -> AppDestination.GRADES
        NotificationChannelKind.DEADLINES -> AppDestination.DEADLINES
        NotificationChannelKind.MAIL -> AppDestination.MAIL
    }

    fun defaultItemIdForChannel(channel: NotificationChannelKind, explicitTargetId: String?): String? {
        val clean = explicitTargetId?.trim()?.takeIf { it.isNotEmpty() }
        return when (channel) {
            NotificationChannelKind.TESTS -> clean?.takeUnless { it.equals("grades", ignoreCase = true) } ?: "tests"
            NotificationChannelKind.GRADES -> clean ?: "usos"
            else -> clean
        }
    }

    fun targetForNotification(
        channel: NotificationChannelKind,
        explicitTargetId: String? = null,
    ): NotificationNavTarget = NotificationNavTarget(
        destination = destinationForChannel(channel),
        itemId = defaultItemIdForChannel(channel, explicitTargetId),
        channel = channel,
        markSeen = true,
    )

    /**
     * Parses platform notification extras (e.g. Android Intent extras) into a [NotificationNavTarget].
     * Returns null when neither a valid destination nor a valid channel was provided.
     */
    fun fromExtras(
        destinationName: String?,
        channelName: String?,
        itemId: String?,
        markSeen: Boolean = true,
    ): NotificationNavTarget? {
        val channel = channelName
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { raw -> NotificationChannelKind.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
        val destination = destinationName
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { raw -> AppDestination.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
            ?: channel?.let(::destinationForChannel)
            ?: return null
        val resolvedItemId = if (channel != null) {
            defaultItemIdForChannel(channel, itemId)
        } else {
            itemId?.trim()?.takeIf { it.isNotEmpty() }
        }
        return NotificationNavTarget(
            destination = destination,
            itemId = resolvedItemId,
            channel = channel,
            markSeen = markSeen,
        )
    }

    /**
     * Computes a deterministic, collision-resistant PendingIntent requestCode per notification + target,
     * avoiding small low integers reserved by app widgets (0..10).
     */
    fun requestCodeFor(
        notificationId: Int,
        channel: NotificationChannelKind,
        targetId: String?,
    ): Int {
        var h = notificationId
        h = 31 * h + channel.ordinal
        h = 31 * h + (targetId?.hashCode() ?: 0)
        return if (h in 0..10) h + 10_000 else h
    }
}

data class InAppNotification(
    val id: Int,
    val title: String,
    val body: String,
    val channel: NotificationChannelKind,
    val timestampEpochMs: Long,
    val targetId: String? = null,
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

    fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
        targetId: String?,
    ) {
        showNotification(title, body, notificationId, channel)
    }
}

/**
 * Stream of notifications emitted on Desktop so in-app UI can display alerts alongside tray popups.
 */
interface InAppNotificationSource {
    val notifications: Flow<InAppNotification>
}
