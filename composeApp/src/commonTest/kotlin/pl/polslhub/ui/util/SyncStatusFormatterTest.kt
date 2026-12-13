package pl.polslhub.ui.util

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncStatusFormatterTest {

    private val tz = DateTimeFormatters.WARSAW_TZ

    private fun at(iso: String): Long = LocalDateTime.parse(iso).toInstant(tz).toEpochMilliseconds()

    @Test
    fun formatsTodayCheckAndSameDayNextSlot() {
        val formatted = DateTimeFormatters.formatSyncStatus(
            lastLightSyncAtEpochMs = at("2026-12-01T14:02:00"),
            lastFullSyncAtEpochMs = at("2026-12-01T08:05:00"),
            lastBackgroundSyncFailed = false,
            nowEpochMs = at("2026-12-01T16:15:00"),
            jitterMs = 0L,
            backoffUntilMs = 0L,
        )
        assertEquals("Ostatnio sprawdzono: dziś 14:02 · następne ok. 17:00", formatted.lightCheckLine)
        assertEquals("Pełna synchronizacja semestru: dziś 08:05", formatted.fullSyncLine)
    }

    @Test
    fun formatsYesterdayOlderDateTomorrowNextSlotAndFailureNote() {
        val formatted = DateTimeFormatters.formatSyncStatus(
            lastLightSyncAtEpochMs = at("2026-11-30T20:01:00"),
            lastFullSyncAtEpochMs = at("2026-11-28T09:30:00"),
            lastBackgroundSyncFailed = true,
            nowEpochMs = at("2026-12-01T23:15:00"),
            jitterMs = 0L,
            backoffUntilMs = 0L,
        )
        assertEquals(
            "Ostatnio sprawdzono: wczoraj 20:01 · następne jutro ok. 06:00 · ostatnia próba nieudana",
            formatted.lightCheckLine,
        )
        assertEquals("Pełna synchronizacja semestru: 28.11 09:30", formatted.fullSyncLine)
    }

    @Test
    fun formatsNeverSyncedState() {
        val formatted = DateTimeFormatters.formatSyncStatus(
            lastLightSyncAtEpochMs = null,
            lastFullSyncAtEpochMs = null,
            lastBackgroundSyncFailed = false,
            nowEpochMs = at("2026-12-01T10:00:00"),
            jitterMs = 0L,
            backoffUntilMs = 0L,
        )
        assertEquals("Jeszcze nie sprawdzono · następne ok. 11:00", formatted.lightCheckLine)
        assertEquals("Pełna synchronizacja semestru: jeszcze nie wykonano", formatted.fullSyncLine)
    }

    @Test
    fun mentionsBackoffAndUsesSixHourSlots() {
        val now = at("2026-12-01T10:00:00")
        val formatted = DateTimeFormatters.formatSyncStatus(
            lastLightSyncAtEpochMs = null,
            lastFullSyncAtEpochMs = null,
            lastBackgroundSyncFailed = false,
            nowEpochMs = now,
            jitterMs = 0L,
            backoffUntilMs = now + 3_600_000L,
        )
        assertEquals(
            "Jeszcze nie sprawdzono · następne ok. 12:00 · USOS ograniczył zapytania, sprawdzam co 6 godz.",
            formatted.lightCheckLine,
        )
    }
}
