package pl.polslhub.platform

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LightCheckScheduleTest {
    private val tz = TimeZone.of("Europe/Warsaw")
    private fun at(iso: String): Long = LocalDateTime.parse(iso).toInstant(tz).toEpochMilliseconds()
    private val minute = 60_000L
    private val hour = 60 * minute

    private fun next(now: String, jitter: Long = 0L, backoff: Long = 0L): Long =
        BackgroundSyncRegistry.millisUntilNextLightCheck(at(now), jitter, backoff)

    @Test
    fun hourlyIntervalIsTheSingleConstant() {
        assertEquals(1, LightCheckSchedule.INTERVAL_HOURS)
        assertEquals((6..23).toList(), LightCheckSchedule.slotHours(1))
    }

    @Test
    fun nextSlotIsTheNextFullHourDuringTheDay() {
        assertEquals(45 * minute, next("2026-12-01T10:15:00"))
        assertEquals(hour, next("2026-12-01T10:00:00"))
        assertEquals(30 * minute, next("2026-12-01T22:30:00"))
    }

    @Test
    fun quietHoursSkipToSixInTheMorning() {
        assertEquals(6 * hour + 30 * minute, next("2026-12-01T23:30:00"))
        assertEquals(6 * hour, next("2026-12-02T00:00:00"))
        assertEquals(hour, next("2026-12-02T05:00:00"))
        assertEquals(30 * minute, next("2026-12-02T05:30:00"))
    }

    @Test
    fun jitterShiftsEverySlot() {
        val jitter = 7 * minute
        assertEquals(52 * minute, next("2026-12-01T10:15:00", jitter))
        assertEquals(57 * minute, next("2026-12-01T10:10:00", jitter))
        assertEquals(2 * minute, next("2026-12-01T10:05:00", jitter))
    }

    @Test
    fun jitterIsBoundedByTheConfiguredWindow() {
        val limit = LightCheckSchedule.MAX_JITTER_MINUTES * minute
        for (random in listOf(0L, 1L, 12_345_678_901L, Long.MAX_VALUE, -5L)) {
            val jitter = LightCheckSchedule.jitterFromRandom(random)
            assertTrue(jitter in 0 until limit, "jitter $jitter for $random")
        }
    }

    @Test
    fun backoffSwitchesToSixHourSlots() {
        val now = at("2026-12-01T10:15:00")
        val backoffUntil = now + LightCheckSchedule.BACKOFF_DURATION_HOURS * hour
        // Slots in backoff: 06, 12, 18.
        assertEquals(105 * minute, next("2026-12-01T10:15:00", backoff = backoffUntil))
        assertEquals(11 * hour + 45 * minute, next("2026-12-01T18:15:00", backoff = backoffUntil + 24 * hour))
        // Not a backoff any more: hourly again.
        assertEquals(45 * minute, next("2026-12-01T10:15:00", backoff = now))
    }

    @Test
    fun gateSkipsQuietHoursAndTooRecentAttempts() {
        val tenAm = at("2026-12-01T10:00:00")
        assertFalse(LightCheckSchedule.shouldRunNow(at("2026-12-02T03:00:00"), null, 0L))
        assertFalse(LightCheckSchedule.shouldRunNow(at("2026-12-02T00:10:00"), null, 0L))
        assertTrue(LightCheckSchedule.shouldRunNow(at("2026-12-02T06:00:00"), null, 0L))
        assertTrue(LightCheckSchedule.shouldRunNow(tenAm + hour - 10 * minute, tenAm, 0L))
        assertFalse(LightCheckSchedule.shouldRunNow(tenAm + 20 * minute, tenAm, 0L))
    }

    @Test
    fun backoffStateLastsOneDayAndStretchesTheGate() {
        val now = at("2026-12-01T10:00:00")
        val until = LightCheckSchedule.backoffUntil(now)
        assertEquals(now + 24 * hour, until)
        assertTrue(LightCheckSchedule.isBackoffActive(now + 23 * hour, until))
        assertFalse(LightCheckSchedule.isBackoffActive(until, until))
        assertEquals(6, LightCheckSchedule.effectiveIntervalHours(now, until))
        assertEquals(1, LightCheckSchedule.effectiveIntervalHours(until, until))
        // During backoff an attempt 2 h ago is too recent, 6 h ago is fine.
        assertFalse(LightCheckSchedule.shouldRunNow(now + 2 * hour, now, until))
        assertTrue(LightCheckSchedule.shouldRunNow(now + 6 * hour, now, until))
    }
}
