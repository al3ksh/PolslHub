package pl.polslhub.usos

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.Lesson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimetableDiffEngineTest {

    private val tz = UsosApiClient.WARSAW_TIME_ZONE

    private fun ms(iso: String): Long =
        LocalDateTime.parse(iso).toInstant(tz).toEpochMilliseconds()

    private fun makeLesson(
        courseId: String = "INF-101",
        courseName: String = "Algorytmy",
        classType: String = "Wykład",
        groupNo: Int = 1,
        startIso: String = "2026-10-05T10:00:00",
        endIso: String = "2026-10-05T11:30:00",
        room: String? = "123",
        building: String? = "AEiI",
        unitId: String? = "u-1",
    ): Lesson {
        val startMs = ms(startIso)
        return Lesson(
            id = TimetableDiffEngine.lessonId("me", courseId, courseName, classType, startMs, groupNo),
            planId = "me",
            courseId = courseId,
            courseName = courseName,
            classType = classType,
            groupNo = groupNo,
            startEpochMs = startMs,
            endEpochMs = ms(endIso),
            room = room,
            building = building,
            lecturers = "dr Jan Kowalski",
            unitId = unitId,
            fetchedAtEpochMs = 1_700_000_000_000L,
        )
    }

    @Test
    fun detectsRoomChangeMovedAddedAndRemovedWithPolishSummaries() {
        val lRoomOld = makeLesson(courseId = "ALG", courseName = "Algorytmy", startIso = "2026-10-05T10:00:00", endIso = "2026-10-05T11:30:00", room = "123")
        val lRoomNew = makeLesson(courseId = "ALG", courseName = "Algorytmy", startIso = "2026-10-05T10:00:00", endIso = "2026-10-05T11:30:00", room = "204")

        val lMovedOld = makeLesson(courseId = "BD", courseName = "Bazy danych", classType = "Laboratorium", startIso = "2026-10-06T08:00:00", endIso = "2026-10-06T09:30:00", unitId = "u-bd")
        val lMovedNew = makeLesson(courseId = "BD", courseName = "Bazy danych", classType = "Laboratorium", startIso = "2026-10-07T12:00:00", endIso = "2026-10-07T13:30:00", unitId = "u-bd")

        val lRemovedOld = makeLesson(courseId = "SK", courseName = "Sieci", startIso = "2026-10-08T14:00:00", endIso = "2026-10-08T15:30:00", unitId = "u-sk")
        val lAddedNew = makeLesson(courseId = "AI", courseName = "Sztuczna inteligencja", startIso = "2026-10-09T10:00:00", endIso = "2026-10-09T11:30:00", unitId = "u-ai")

        val changes = TimetableDiffEngine.diff(
            planId = "me",
            oldLessons = listOf(lRoomOld, lMovedOld, lRemovedOld),
            newLessons = listOf(lRoomNew, lMovedNew, lAddedNew),
            detectedAtEpochMs = 1_700_000_500_000L,
            timeZone = tz,
        )

        assertEquals(4, changes.size)

        val roomChange = changes.first { it.kind == ChangeKind.ROOM }
        assertEquals("Zmiana sali: Algorytmy (10:00) 123 → 204", roomChange.summary)
        assertNotNull(roomChange.beforeJson)
        assertNotNull(roomChange.afterJson)
        assertEquals("123", Json.decodeFromString<Lesson>(roomChange.beforeJson!!).room)
        assertEquals("204", Json.decodeFromString<Lesson>(roomChange.afterJson!!).room)

        val movedChange = changes.first { it.kind == ChangeKind.MOVED }
        assertTrue(movedChange.summary.startsWith("Przeniesiono: Bazy danych"))
        assertTrue(movedChange.summary.contains("06.10 08:00"))
        assertTrue(movedChange.summary.contains("07.10 12:00"))

        val addedChange = changes.first { it.kind == ChangeKind.ADDED }
        assertTrue(addedChange.summary.startsWith("Dodano: Sztuczna inteligencja"))
        assertNull(addedChange.beforeJson)
        assertNotNull(addedChange.afterJson)

        val removedChange = changes.first { it.kind == ChangeKind.REMOVED }
        assertTrue(removedChange.summary.startsWith("Odwołano: Sieci"))
        assertNotNull(removedChange.beforeJson)
        assertNull(removedChange.afterJson)
    }

    @Test
    fun doesNotPairUnmatchedLessonsAcrossDifferentIsoWeeksAsMoved() {
        // Week 1 Monday vs Week 2 Monday for same course should be REMOVED + ADDED, not MOVED
        val week1 = makeLesson(courseId = "ALG", courseName = "Algorytmy", startIso = "2026-10-05T10:00:00", endIso = "2026-10-05T11:30:00")
        val week2 = makeLesson(courseId = "ALG", courseName = "Algorytmy", startIso = "2026-10-12T10:00:00", endIso = "2026-10-12T11:30:00")

        val changes = TimetableDiffEngine.diff(
            planId = "me",
            oldLessons = listOf(week1),
            newLessons = listOf(week2),
            detectedAtEpochMs = 1_700_000_500_000L,
            timeZone = tz,
        )

        assertEquals(2, changes.size)
        assertTrue(changes.any { it.kind == ChangeKind.ADDED })
        assertTrue(changes.any { it.kind == ChangeKind.REMOVED })
        assertNotEquals(ChangeKind.MOVED, changes[0].kind)
    }
}
