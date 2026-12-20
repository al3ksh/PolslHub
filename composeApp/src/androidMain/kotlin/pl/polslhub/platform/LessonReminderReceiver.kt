package pl.polslhub.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import pl.polslhub.demo.DemoModeSession

/** Fires a lesson reminder scheduled by [AndroidLessonReminderScheduler]. */
class LessonReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        if (DemoModeSession.isDemoActive) return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val lessonId = intent.getStringExtra(EXTRA_LESSON_ID)
        AndroidPlatformBridge(context.applicationContext).showNotification(
            title = title,
            body = body,
            notificationId = id,
            channel = NotificationChannelKind.LESSONS,
            targetId = lessonId,
        )
    }

    companion object {
        const val ACTION = "pl.polslhub.LESSON_REMINDER"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_ID = "id"
        const val EXTRA_LESSON_ID = "lesson_id"
    }
}

/**
 * Schedules reminders with inexact-window alarms (no SCHEDULE_EXACT_ALARM permission needed;
 * Android may deliver them up to a minute late). Remembers the request codes it used so the
 * next call can cancel them.
 */
internal class AndroidLessonReminderScheduler(private val context: Context) {
    private val prefs by lazy { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    fun replace(reminders: List<LessonReminder>) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().forEach { raw ->
            raw.toIntOrNull()?.let { id -> alarmManager.cancel(pendingIntent(id, null)) }
        }
        val now = System.currentTimeMillis()
        val scheduled = mutableSetOf<String>()
        for (reminder in reminders) {
            if (reminder.fireAtEpochMs <= now) continue
            alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP,
                reminder.fireAtEpochMs,
                WINDOW_MS,
                pendingIntent(reminder.notificationId, reminder),
            )
            scheduled += reminder.notificationId.toString()
        }
        prefs.edit().putStringSet(KEY_IDS, scheduled).apply()
    }

    private fun pendingIntent(id: Int, reminder: LessonReminder?): PendingIntent {
        val intent = Intent(context, LessonReminderReceiver::class.java).apply {
            action = LessonReminderReceiver.ACTION
            if (reminder != null) {
                putExtra(LessonReminderReceiver.EXTRA_TITLE, reminder.title)
                putExtra(LessonReminderReceiver.EXTRA_BODY, reminder.body)
                putExtra(LessonReminderReceiver.EXTRA_ID, reminder.notificationId)
                reminder.lessonId?.let { putExtra(LessonReminderReceiver.EXTRA_LESSON_ID, it) }
            }
        }
        return PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val PREFS = "lesson_reminders"
        const val KEY_IDS = "scheduled_ids"
        const val WINDOW_MS = 60_000L
    }
}
