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
        )
        assertEquals("Ostatnio sprawdzono: dziś 14:02 · następne ok. 20:00", formatted.lightCheckLine)
        assertEquals("Pełna synchronizacja semestru: dziś 08:05", formatted.fullSyncLine)
    }

    @Test
    fun formatsYesterdayOlderDateTomorrowNextSlotAndFailureNote() {
        val formatted = DateTimeFormatters.formatSyncStatus(
            lastLightSyncAtEpochMs = at("2026-11-30T20:01:00"),
            lastFullSyncAtEpochMs = at("2026-11-28T09:30:00"),
            lastBackgroundSyncFailed = true,
            nowEpochMs = at("2026-12-01T21:15:00"),
        )
        assertEquals(
            "Ostatnio sprawdzono: wczoraj 20:01 · następne jutro ok. 02:00 · ostatnia próba nieudana",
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
        )
        assertEquals("Jeszcze nie sprawdzono · następne ok. 14:00", formatted.lightCheckLine)
        assertEquals("Pełna synchronizacja semestru: jeszcze nie wykonano", formatted.fullSyncLine)
    }
}
