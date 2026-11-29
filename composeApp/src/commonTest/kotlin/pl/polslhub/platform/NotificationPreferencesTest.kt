package pl.polslhub.platform

import pl.polslhub.model.Lesson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationPreferencesTest {

    @Test
    fun serializeRoundTripsAllFields() {
        val prefs = NotificationPreferences(
            planChangesEnabled = false,
            gradesEnabled = true,
            deadlinesEnabled = false,
            mailEnabled = false,
            deadlineLeadHours = 6,
            lessonReminderMinutes = 15,
            quietHoursEnabled = true,
            quietHoursStart = 23,
            quietHoursEnd = 7,
        )
        assertEquals(prefs, NotificationPreferences.parse(prefs.serialize()))
    }

    @Test
    fun parseFallsBackToDefaultsForMissingOrInvalidValues() {
        assertEquals(NotificationPreferences(), NotificationPreferences.parse(null))
        assertEquals(NotificationPreferences(), NotificationPreferences.parse(""))
        val parsed = NotificationPreferences.parse("deadlineLead=5;lessonMin=abc;mail=nope;grades=false")
        assertEquals(NotificationPreferences.DEFAULT_DEADLINE_LEAD_HOURS, parsed.deadlineLeadHours)
        assertEquals(0, parsed.lessonReminderMinutes)
        assertTrue(parsed.mailEnabled)
        assertFalse(parsed.gradesEnabled)
    }

    @Test
    fun quietHoursHandleWindowsThatWrapPastMidnight() {
        val overnight = NotificationPreferences(quietHoursEnabled = true, quietHoursStart = 22, quietHoursEnd = 7)
        assertTrue(overnight.isQuietAt(23))
        assertTrue(overnight.isQuietAt(0))
        assertTrue(overnight.isQuietAt(6))
        assertFalse(overnight.isQuietAt(7))
        assertFalse(overnight.isQuietAt(12))

        val sameDay = NotificationPreferences(quietHoursEnabled = true, quietHoursStart = 0, quietHoursEnd = 8)
        assertTrue(sameDay.isQuietAt(3))
        assertFalse(sameDay.isQuietAt(8))

        assertFalse(NotificationPreferences(quietHoursEnabled = false).isQuietAt(23))
    }

    @Test
    fun channelSwitchesMapToPreferences() {
        val prefs = NotificationPreferences(mailEnabled = false, lessonReminderMinutes = 0)
        assertFalse(prefs.isEnabled(NotificationChannelKind.MAIL))
        assertFalse(prefs.isEnabled(NotificationChannelKind.LESSONS))
        assertTrue(prefs.isEnabled(NotificationChannelKind.GRADES))
        assertTrue(prefs.copy(lessonReminderMinutes = 10).isEnabled(NotificationChannelKind.LESSONS))
    }

    @Test
    fun reminderPlannerSkipsPastRemindersAndOrdersByStart() {
        val now = 1_000_000_000L
        val minute = 60_000L
        fun lesson(id: String, startOffsetMin: Long) = Lesson(
            id = id,
            planId = "me",
            courseName = "Kurs $id",
            startEpochMs = now + startOffsetMin * minute,
            endEpochMs = now + (startOffsetMin + 90) * minute,
            room = "102",
            fetchedAtEpochMs = now,
        )
        val lessons = listOf(lesson("late", 120), lesson("tooSoon", 5), lesson("soon", 30))

        val reminders = LessonReminderPlanner.plan(lessons, leadMinutes = 10, nowMs = now)

        assertEquals(listOf("Za 10 min: Kurs soon", "Za 10 min: Kurs late"), reminders.map { it.title })
        assertEquals(now + 20 * minute, reminders.first().fireAtEpochMs)
        assertTrue(reminders.first().body.contains("Sala 102"))
        assertTrue(LessonReminderPlanner.plan(lessons, leadMinutes = 0, nowMs = now).isEmpty())
    }
}
