package pl.polslhub.usos

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.polslhub.model.Lesson
import pl.polslhub.model.Plan

/**
 * Pure-Kotlin RFC 5545 iCalendar (`.ics`) exporter for USOS timetable plans.
 */
object IcsExporter {

    private const val CRLF = "\r\n"
    private const val MAX_LINE_BYTES = 75

    /**
     * Generates a valid RFC 5545 `VCALENDAR` document containing all [lessons] for [plan]
     * with UTC `DTSTART`/`DTEND`, escaped text fields, 75-octet line folding, and CRLF endings.
     */
    fun export(
        plan: Plan,
        lessons: List<Lesson>,
        generatedAtEpochMs: Long = Clock.System.now().toEpochMilliseconds(),
    ): String {
        val dtStamp = formatUtcDateTime(generatedAtEpochMs)
        val lines = ArrayList<String>(lessons.size * 9 + 10)

        lines.add("BEGIN:VCALENDAR")
        lines.add("VERSION:2.0")
        lines.add("PRODID:-//PolslHub//USOS Timetable//PL")
        lines.add("CALSCALE:GREGORIAN")
        lines.add("METHOD:PUBLISH")
        lines.add("X-WR-CALNAME:${escapeText(plan.name)}")

        for (lesson in lessons.sortedBy { it.startEpochMs }) {
            lines.add("BEGIN:VEVENT")
            lines.add("UID:${sanitizeUid(lesson.id)}@polslhub.local")
            lines.add("DTSTAMP:$dtStamp")
            lines.add("DTSTART:${formatUtcDateTime(lesson.startEpochMs)}")
            lines.add("DTEND:${formatUtcDateTime(lesson.endEpochMs)}")

            val summary = buildString {
                append(lesson.courseName)
                lesson.classType?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    append(" (").append(it).append(')')
                }
            }
            lines.add("SUMMARY:${escapeText(summary)}")

            val location = listOfNotNull(
                lesson.room?.trim()?.takeIf { it.isNotEmpty() }?.let { "Sala $it" },
                lesson.building?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(", ")
            if (location.isNotEmpty()) {
                lines.add("LOCATION:${escapeText(location)}")
            }

            val descriptionParts = buildList {
                lesson.classType?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Typ: $it") }
                lesson.groupNo?.let { add("Grupa: $it") }
                lesson.lecturers?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Prowadzący: $it") }
                lesson.courseId?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Kod: $it") }
            }
            if (descriptionParts.isNotEmpty()) {
                lines.add("DESCRIPTION:${escapeText(descriptionParts.joinToString("\n"))}")
            }

            lines.add("END:VEVENT")
        }

        lines.add("END:VCALENDAR")

        return buildString {
            for (line in lines) {
                append(foldLine(line))
                append(CRLF)
            }
        }
    }

    internal fun formatUtcDateTime(epochMs: Long): String {
        val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.UTC)
        val year = ldt.year.toString().padStart(4, '0')
        val month = ldt.monthNumber.toString().padStart(2, '0')
        val day = ldt.dayOfMonth.toString().padStart(2, '0')
        val hour = ldt.hour.toString().padStart(2, '0')
        val minute = ldt.minute.toString().padStart(2, '0')
        val second = ldt.second.toString().padStart(2, '0')
        return "$year$month${day}T$hour$minute${second}Z"
    }

    internal fun escapeText(value: String): String = buildString(value.length) {
        var i = 0
        while (i < value.length) {
            when (val ch = value[i]) {
                '\\' -> append("\\\\")
                ';' -> append("\\;")
                ',' -> append("\\,")
                '\r' -> {
                    if (i + 1 < value.length && value[i + 1] == '\n') {
                        i++
                    }
                    append("\\n")
                }
                '\n' -> append("\\n")
                else -> append(ch)
            }
            i++
        }
    }

    /**
     * Folds a content line per RFC 5545 Section 3.1 (<= 75 UTF-8 octets per physical line,
     * continuation lines prefixed with a single SPACE).
     */
    internal fun foldLine(line: String): String {
        val rawBytes = line.encodeToByteArray()
        if (rawBytes.size <= MAX_LINE_BYTES) return line

        val sb = StringBuilder(line.length + 8)
        var currentLineBytes = 0
        var isFirstLine = true

        var i = 0
        while (i < line.length) {
            val ch = line[i]
            val charStr = if (ch.isHighSurrogate() && i + 1 < line.length && line[i + 1].isLowSurrogate()) {
                i++
                "$ch${line[i]}"
            } else {
                ch.toString()
            }
            val charBytes = charStr.encodeToByteArray().size
            val limit = if (isFirstLine) MAX_LINE_BYTES else MAX_LINE_BYTES - 1

            if (currentLineBytes + charBytes > limit && currentLineBytes > 0) {
                sb.append(CRLF).append(' ')
                currentLineBytes = 0
                isFirstLine = false
            }
            sb.append(charStr)
            currentLineBytes += charBytes
            i++
        }
        return sb.toString()
    }

    private fun sanitizeUid(id: String): String =
        id.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
