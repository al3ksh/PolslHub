package pl.polslhub.ui.components

import pl.polslhub.model.Lesson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommandPaletteDialogTest {

    private fun lesson(
        id: String,
        courseName: String,
        classType: String? = "ćwiczenia",
        room: String? = "208",
        startEpochMs: Long,
        lecturers: String? = "Dr Jan Kowalski",
    ): Lesson = Lesson(
        id = id,
        planId = "me",
        courseId = "C-$id",
        courseName = courseName,
        classType = classType,
        groupNo = 1,
        startEpochMs = startEpochMs,
        endEpochMs = startEpochMs + 5_400_000L,
        room = room,
        building = "AEiI",
        lecturers = lecturers,
        unitId = null,
        fetchedAtEpochMs = 0L,
    )

    @Test
    fun deduplicatesRecurringLessonsPickingSoonestUpcomingFirst() {
        val nowMs = 1_000_000L
        val lessons = listOf(
            // Oct 1st (old past occurrence)
            lesson("oct1", "Algorytmy i struktury danych", "ćwiczenia", "208", startEpochMs = 100_000L),
            // Next week occurrence (further upcoming)
            lesson("next", "Algorytmy i struktury danych", "ćwiczenia", "208", startEpochMs = 2_000_000L),
            // Soonest upcoming occurrence
            lesson("soonest", "Algorytmy i struktury danych", "ćwiczenia", "208", startEpochMs = 1_100_000L),
            // Different class type for same course -> kept separately
            lesson("lab_old", "Algorytmy i struktury danych", "laboratorium", "305", startEpochMs = 200_000L),
            lesson("lab_soon", "Algorytmy i struktury danych", "laboratorium", "305", startEpochMs = 1_050_000L),
            // Ended course (only past occurrences) -> picks most recent past, placed AFTER upcoming
            lesson("ended_early", "Bazy danych", "wykład", "4001", startEpochMs = 300_000L),
            lesson("ended_latest", "Bazy danych", "wykład", "4001", startEpochMs = 900_000L),
        )

        val picked = selectPaletteLessons(lessons, query = "d", nowMs = nowMs, limit = 5)
        assertEquals(
            listOf("lab_soon", "soonest", "ended_latest"),
            picked.map { it.id },
        )
    }

    @Test
    fun returnsEmptyForBlankQueryAndRespectsLimit() {
        val lessons = (1..8).map { idx ->
            lesson("l$idx", "Kurs $idx", startEpochMs = 10_000L * idx)
        }
        assertTrue(selectPaletteLessons(lessons, query = "   ", nowMs = 0L).isEmpty())
        val limited = selectPaletteLessons(lessons, query = "kurs", nowMs = 0L, limit = 5)
        assertEquals(5, limited.size)
        assertEquals(listOf("l1", "l2", "l3", "l4", "l5"), limited.map { it.id })
    }
}
