package pl.polslhub.platform

import pl.polslhub.model.Lesson
import pl.polslhub.ui.util.DateTimeFormatters

/** One "your class starts soon" notification, planned ahead of time. */
data class LessonReminder(
    val notificationId: Int,
    val fireAtEpochMs: Long,
    val title: String,
    val body: String,
    val lessonId: String? = null,
)

/**
 * Implemented by platforms that can fire notifications at a set time. Each call replaces
 * every previously scheduled reminder (an empty list cancels them all).
 */
interface LessonReminderScheduler {
    fun replaceLessonReminders(reminders: List<LessonReminder>)
}

object LessonReminderPlanner {
    const val MAX_REMINDERS = 40
    private const val NOTIFICATION_ID_BASE = 20_000

    /**
     * Builds reminders for lessons starting after [nowMs], [leadMinutes] before each start.
     * Reminders whose fire time already passed are skipped.
     */
    fun plan(lessons: List<Lesson>, leadMinutes: Int, nowMs: Long): List<LessonReminder> {
        if (leadMinutes <= 0) return emptyList()
        val leadMs = leadMinutes * 60_000L
        return lessons
            .asSequence()
            .filter { it.startEpochMs - leadMs > nowMs }
            .sortedBy { it.startEpochMs }
            .take(MAX_REMINDERS)
            .mapIndexed { index, lesson ->
                val time = DateTimeFormatters.formatTime(lesson.startEpochMs)
                val where = listOfNotNull(
                    lesson.room?.takeIf { it.isNotBlank() }?.let { "Sala $it" },
                    lesson.building?.takeIf { it.isNotBlank() },
                ).joinToString(", ")
                LessonReminder(
                    notificationId = NOTIFICATION_ID_BASE + index,
                    fireAtEpochMs = lesson.startEpochMs - leadMs,
                    title = "Za $leadMinutes min: ${lesson.courseName}",
                    body = buildString {
                        append("Start o $time")
                        if (where.isNotEmpty()) append(" · $where")
                        lesson.classType?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                    },
                    lessonId = lesson.id,
                )
            }
            .toList()
    }
}
