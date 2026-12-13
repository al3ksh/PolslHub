package pl.polslhub.platform

enum class DesktopNotificationStyle(val id: String, val label: String) {
    SYSTEM("system", "Systemowe"),
    IN_APP("in_app", "W aplikacji"),
    ;

    companion object {
        fun fromId(id: String?): DesktopNotificationStyle =
            // Legacy "auto" (and anything unknown) now means the system toast.
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/**
 * User-configurable notification rules, stored in the settings table as a single
 * `key=value;...` string so new fields can be added without a schema migration.
 */
data class NotificationPreferences(
    val planChangesEnabled: Boolean = true,
    val gradesEnabled: Boolean = true,
    val deadlinesEnabled: Boolean = true,
    val mailEnabled: Boolean = true,
    val testsEnabled: Boolean = true,
    /** How far ahead of a deadline the reminder fires. */
    val deadlineLeadHours: Int = DEFAULT_DEADLINE_LEAD_HOURS,
    /** Reminder before a lesson starts; 0 disables it. */
    val lessonReminderMinutes: Int = 0,
    /** Suppress notifications overnight (inclusive start, exclusive end). */
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: Int = 22,
    val quietHoursEnd: Int = 7,
    /** Windows desktop notification style (system/in-app). */
    val desktopStyle: DesktopNotificationStyle = DesktopNotificationStyle.SYSTEM,
) {
    fun isEnabled(channel: NotificationChannelKind): Boolean = when (channel) {
        NotificationChannelKind.PLAN_CHANGES -> planChangesEnabled
        NotificationChannelKind.GRADES -> gradesEnabled
        NotificationChannelKind.DEADLINES -> deadlinesEnabled
        NotificationChannelKind.MAIL -> mailEnabled
        NotificationChannelKind.TESTS -> testsEnabled
        NotificationChannelKind.LESSONS -> lessonReminderMinutes > 0
    }

    /** True when [hour] (0..23, local time) falls inside the configured quiet window. */
    fun isQuietAt(hour: Int): Boolean {
        if (!quietHoursEnabled) return false
        if (quietHoursStart == quietHoursEnd) return false
        return if (quietHoursStart < quietHoursEnd) {
            hour >= quietHoursStart && hour < quietHoursEnd
        } else {
            // Window wraps past midnight, e.g. 22 -> 7.
            hour >= quietHoursStart || hour < quietHoursEnd
        }
    }

    fun serialize(): String = listOf(
        "plan" to planChangesEnabled.toString(),
        "grades" to gradesEnabled.toString(),
        "deadlines" to deadlinesEnabled.toString(),
        "mail" to mailEnabled.toString(),
        "tests" to testsEnabled.toString(),
        "deadlineLead" to deadlineLeadHours.toString(),
        "lessonMin" to lessonReminderMinutes.toString(),
        "quiet" to quietHoursEnabled.toString(),
        "quietStart" to quietHoursStart.toString(),
        "quietEnd" to quietHoursEnd.toString(),
        "style" to desktopStyle.id,
    ).joinToString(";") { (k, v) -> "$k=$v" }

    companion object {
        const val DEFAULT_DEADLINE_LEAD_HOURS = 24
        val ALLOWED_DEADLINE_LEAD_HOURS: List<Int> = listOf(3, 6, 12, 24, 48, 72)
        val ALLOWED_LESSON_REMINDER_MINUTES: List<Int> = listOf(0, 5, 10, 15, 30, 60)

        fun parse(raw: String?): NotificationPreferences {
            if (raw.isNullOrBlank()) return NotificationPreferences()
            val map = raw.split(';').mapNotNull { entry ->
                val idx = entry.indexOf('=')
                if (idx <= 0) null else entry.substring(0, idx) to entry.substring(idx + 1)
            }.toMap()
            fun bool(key: String, default: Boolean) = map[key]?.toBooleanStrictOrNull() ?: default
            fun int(key: String, default: Int, allowed: List<Int>? = null): Int {
                val value = map[key]?.toIntOrNull() ?: return default
                return if (allowed == null || value in allowed) value else default
            }
            return NotificationPreferences(
                planChangesEnabled = bool("plan", true),
                gradesEnabled = bool("grades", true),
                deadlinesEnabled = bool("deadlines", true),
                mailEnabled = bool("mail", true),
                testsEnabled = bool("tests", true),
                deadlineLeadHours = int("deadlineLead", DEFAULT_DEADLINE_LEAD_HOURS, ALLOWED_DEADLINE_LEAD_HOURS),
                lessonReminderMinutes = int("lessonMin", 0, ALLOWED_LESSON_REMINDER_MINUTES),
                quietHoursEnabled = bool("quiet", false),
                quietHoursStart = int("quietStart", 22).coerceIn(0, 23),
                quietHoursEnd = int("quietEnd", 7).coerceIn(0, 23),
                desktopStyle = DesktopNotificationStyle.fromId(map["style"]),
            )
        }
    }
}
