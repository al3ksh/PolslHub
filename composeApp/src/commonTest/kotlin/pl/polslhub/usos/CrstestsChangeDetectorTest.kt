package pl.polslhub.usos

import pl.polslhub.model.UsosTestNode
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CrstestsChangeDetectorTest {
    private fun node(
        id: String,
        name: String,
        course: String = "Bazy Danych",
        root: String = "r1",
        type: String = "task",
        points: Double? = null,
        max: Double? = null,
        grade: String? = null,
    ) = UsosTestNode(
        id = id, rootId = root, termId = "2025/SZ", termName = "2025/26 zimowy", courseId = "c",
        courseName = course, parentId = root, nodeOrder = 0, name = name, nodeType = type,
        points = points, maxPoints = max, gradeSymbol = grade, comment = null, lastChanged = null,
        fetchedAtEpochMs = 0L,
    )

    private fun point(id: String, points: Double?) =
        UsosTestPointDto(nodeId = JsonPrimitive(id), points = points)

    @Test
    fun noChangesGiveNoNotification() {
        val nodes = listOf(node("1", "Kolokwium 1", points = 18.0, max = 20.0))
        assertTrue(CrstestsChangeDetector.diff(nodes, nodes).isEmpty())
        assertNull(CrstestsChangeDetector.buildNotification(emptyList()))
    }

    @Test
    fun newPointsAreDescribedWithMaximum() {
        val before = listOf(node("1", "Kolokwium 1", max = 20.0))
        val after = listOf(node("1", "Kolokwium 1", points = 18.0, max = 20.0))
        val text = CrstestsChangeDetector.buildNotification(CrstestsChangeDetector.diff(before, after))!!
        assertEquals("Sprawdziany: nowy wpis", text.title)
        assertEquals("Bazy Danych — Kolokwium 1: 18/20 pkt", text.body)
    }

    @Test
    fun changedPointsUseDecimalComma() {
        val before = listOf(node("1", "Kartkówka", points = 3.0, max = 5.0))
        val after = listOf(node("1", "Kartkówka", points = 4.5, max = 5.0))
        val changes = CrstestsChangeDetector.diff(before, after)
        assertEquals("Bazy Danych — Kartkówka: 4,5/5 pkt", changes.single().line)
    }

    @Test
    fun plusMinusAndGradeTexts() {
        val before = emptyList<UsosTestNode>()
        val after = listOf(
            node("1", "Plus za aktywność", course = "Systemy Operacyjne", points = 1.0),
            node("2", "Minus 1", course = "Systemy Operacyjne", points = -1.0),
            node("3", "Ocena końcowa", course = "Analiza", type = "grade", grade = "4.5"),
        )
        val lines = CrstestsChangeDetector.diff(before, after).map { it.line }
        assertEquals(
            listOf("Systemy Operacyjne — nowy plus", "Systemy Operacyjne — nowy minus", "Analiza — nowa ocena: 4,5"),
            lines,
        )
    }

    @Test
    fun entriesWithoutValuesAndUnchangedGradesAreIgnored() {
        val before = listOf(node("3", "Ocena", type = "grade", grade = "4.0"), node("f", "Folder", type = "folder"))
        val after = listOf(
            node("3", "Ocena", type = "grade", grade = "4.0"),
            node("f", "Folder", type = "folder", points = 2.0),
            node("4", "Pusty", points = null),
        )
        assertTrue(CrstestsChangeDetector.diff(before, after).isEmpty())
    }

    @Test
    fun manyChangesAreGroupedIntoOneNotification() {
        val after = (1..5).map { node("$it", "Zadanie $it", points = it.toDouble(), max = 10.0) }
        val text = CrstestsChangeDetector.buildNotification(CrstestsChangeDetector.diff(emptyList(), after))!!
        assertEquals("Sprawdziany: 5 zmian", text.title)
        assertEquals(
            "Bazy Danych — Zadanie 1: 1/10 pkt • Bazy Danych — Zadanie 2: 2/10 pkt • " +
                "Bazy Danych — Zadanie 3: 3/10 pkt • …i 2 więcej",
            text.body,
        )
        val two = CrstestsChangeDetector.buildNotification(CrstestsChangeDetector.diff(emptyList(), after.take(2)))!!
        assertEquals("Sprawdziany: 2 zmiany", two.title)
    }

    @Test
    fun changedRootsComparePointsAndGradesOnlyForQueriedRoots() {
        val stored = listOf(
            node("1", "K1", root = "r1", points = 10.0),
            node("2", "K2", root = "r2", points = 5.0),
            node("3", "Ocena", root = "r3", type = "grade", grade = "4.0"),
            node("4", "K4", root = "r4", points = 1.0),
        )
        val points = mapOf("1" to point("1", 10.0), "2" to point("2", 6.0), "4" to point("4", 2.0))
        val grades = mapOf("3" to UsosTestPointDto(nodeId = JsonPrimitive("3"), gradeSymbol = "4.0"))
        val changed = CrstestsChangeDetector.changedRootIds(stored, points, grades, setOf("r1", "r2", "r3"))
        assertEquals(setOf("r2"), changed)
        val gradeChanged = CrstestsChangeDetector.changedRootIds(
            stored,
            points,
            mapOf("3" to UsosTestPointDto(nodeId = JsonPrimitive("3"), gradeSymbol = "5.0")),
            setOf("r3"),
        )
        assertEquals(setOf("r3"), gradeChanged)
    }

    @Test
    fun throttlingResponsesAreRecognised() {
        assertTrue(isThrottlingResponse(429, ""))
        assertTrue(isThrottlingResponse(400, "{\"message\":\"Too many requests, throttled\"}"))
        assertEquals(false, isThrottlingResponse(400, "{\"error\":\"invalid_parameter\"}"))
    }
}
