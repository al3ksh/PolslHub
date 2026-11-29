package pl.polslhub.usos

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.polslhub.model.Lesson
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import kotlin.test.Test
import kotlin.test.assertTrue

class IcsExporterTest {

    @Test
    fun exportsValidRfc5545CalendarWithUtcTimesEscapingFoldingAndCrlf() {
        val tz = UsosApiClient.WARSAW_TIME_ZONE
        // 2026-10-05 10:00 Europe/Warsaw is CEST (UTC+2) => 08:00:00Z
        val startMs = LocalDateTime.parse("2026-10-05T10:00:00").toInstant(tz).toEpochMilliseconds()
        val endMs = LocalDateTime.parse("2026-10-05T11:30:00").toInstant(tz).toEpochMilliseconds()
        val generatedMs = LocalDateTime.parse("2026-10-01T12:00:00").toInstant(TimeZone.UTC).toEpochMilliseconds()

        val plan = Plan(
            id = "me",
            name = "Mój plan; semestr zimowy, 2026",
            kind = PlanKind.ME,
            source = "me",
            isActive = true,
        )
        val lesson = Lesson(
            id = "me_123456",
            planId = "me",
            courseId = "RAU-1",
            courseName = "Algorytmy, struktury danych; grafy\\drzewa",
            classType = "Wykład",
            groupNo = 1,
            startEpochMs = startMs,
            endEpochMs = endMs,
            room = "123",
            building = "Wydział AEiI",
            lecturers = "dr hab. inż. Jan Kowalski, prof. PŚ - bardzo długi opis prowadzących zajęcia",
            unitId = "u1",
            fetchedAtEpochMs = generatedMs,
        )

        val ics = IcsExporter.export(plan, listOf(lesson), generatedAtEpochMs = generatedMs)

        assertTrue(ics.contains("\r\n"))
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"))
        assertTrue(ics.contains("VERSION:2.0\r\n"))
        assertTrue(ics.contains("X-WR-CALNAME:Mój plan\\; semestr zimowy\\, 2026\r\n"))
        assertTrue(ics.contains("BEGIN:VEVENT\r\n"))
        assertTrue(ics.contains("UID:me_123456@polslhub.local\r\n"))
        assertTrue(ics.contains("DTSTAMP:20261001T120000Z\r\n"))
        assertTrue(ics.contains("DTSTART:20261005T080000Z\r\n"))
        assertTrue(ics.contains("DTEND:20261005T093000Z\r\n"))
        assertTrue(ics.contains("SUMMARY:Algorytmy\\, struktury danych\\; grafy\\\\drzewa (Wykład)\r\n"))
        assertTrue(ics.contains("LOCATION:Sala 123\\, Wydział AEiI\r\n"))
        assertTrue(ics.contains("END:VEVENT\r\n"))

        // Verify every physical CRLF-delimited line respects RFC 5545 75-octet limit
        val physicalLines = ics.split("\r\n").filter { it.isNotEmpty() }
        for (line in physicalLines) {
            assertTrue(
                line.encodeToByteArray().size <= 75,
                "Line exceeded 75 bytes (${line.encodeToByteArray().size}): $line",
            )
        }
    }
}
