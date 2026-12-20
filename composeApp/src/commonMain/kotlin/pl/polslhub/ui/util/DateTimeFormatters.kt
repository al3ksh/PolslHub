package pl.polslhub.ui.util

import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import pl.polslhub.platform.BackgroundSyncRegistry
import pl.polslhub.platform.LightCheckSchedule

object DateTimeFormatters {

    val WARSAW_TZ: TimeZone = TimeZone.of("Europe/Warsaw")

    /** Test-only fixed clock for deterministic screenshot renders; null = system clock. */
    internal var fixedNowMsForTests: Long? = null

    fun nowMs(): Long = fixedNowMsForTests ?: Clock.System.now().toEpochMilliseconds()

    fun today(nowEpochMs: Long = nowMs()): LocalDate =
        Instant.fromEpochMilliseconds(nowEpochMs).toLocalDateTime(WARSAW_TZ).date

    fun toLocalDateTime(epochMs: Long): LocalDateTime =
        Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(WARSAW_TZ)

    fun toLocalDate(epochMs: Long): LocalDate =
        toLocalDateTime(epochMs).date

    fun dayBounds(date: LocalDate): Pair<Long, Long> {
        val start = date.atTime(0, 0, 0).toInstant(WARSAW_TZ).toEpochMilliseconds()
        val end = date.plus(1, DateTimeUnit.DAY).atTime(0, 0, 0).toInstant(WARSAW_TZ).toEpochMilliseconds()
        return start to end
    }

    fun weekMonday(date: LocalDate): LocalDate =
        date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

    fun formatTime(epochMs: Long): String {
        val dt = toLocalDateTime(epochMs)
        return "${dt.hour.pad2()}:${dt.minute.pad2()}"
    }

    fun formatTimeRange(startEpochMs: Long, endEpochMs: Long): String =
        "${formatTime(startEpochMs)}–${formatTime(endEpochMs)}"

    /**
     * Compact header date anchor, e.g. `"28 LIS · SOB"`.
     */
    fun formatHeaderDate(date: LocalDate): String =
        "${date.dayOfMonth} ${shortMonthUpper(date.month)} · ${shortWeekdayUpper(date.dayOfWeek)}"

    fun formatDuration(startEpochMs: Long, endEpochMs: Long): String {
        val totalMins = ((endEpochMs - startEpochMs) / 60_000L).coerceAtLeast(0L)
        val hours = totalMins / 60L
        val mins = totalMins % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            else -> "${mins} min"
        }
    }

    fun formatShortDayLabel(date: LocalDate): String =
        "${shortWeekdayTitle(date.dayOfWeek)}, ${date.dayOfMonth} ${genitiveMonthShort(date.month)}"

    fun formatShortWeekRange(monday: LocalDate, daysCount: Int = 7): String {
        val endDate = monday.plus((daysCount - 1).coerceAtLeast(0), DateTimeUnit.DAY)
        return if (monday.month == endDate.month) {
            "${monday.dayOfMonth}–${endDate.dayOfMonth} ${genitiveMonthShort(endDate.month)} ${endDate.year}"
        } else {
            "${monday.dayOfMonth} ${genitiveMonthShort(monday.month)} – ${endDate.dayOfMonth} ${genitiveMonthShort(endDate.month)} ${endDate.year}"
        }
    }

    fun formatFullDate(date: LocalDate): String =
        "${fullWeekdayLower(date.dayOfWeek)}, ${date.dayOfMonth} ${genitiveMonthLower(date.month)}"

    fun formatShortDate(date: LocalDate): String =
        "${date.dayOfMonth.pad2()}.${date.monthNumber.pad2()}"

    fun formatShortDateTime(epochMs: Long): String {
        val dt = toLocalDateTime(epochMs)
        return "${dt.dayOfMonth.pad2()}.${dt.monthNumber.pad2()}, ${dt.hour.pad2()}:${dt.minute.pad2()}"
    }

    fun formatMonthYear(date: LocalDate): String =
        "${nominativeMonthTitle(date.month)} ${date.year}"

    fun formatWeekRange(monday: LocalDate): String {
        val sunday = monday.plus(6, DateTimeUnit.DAY)
        return "${formatShortDate(monday)} – ${formatShortDate(sunday)}"
    }

    fun formatRelativeDayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Dziś"
        today.plus(1, DateTimeUnit.DAY) -> "Jutro"
        today.minus(1, DateTimeUnit.DAY) -> "Wczoraj"
        else -> "${shortWeekdayTitle(date.dayOfWeek)}, ${formatShortDate(date)}"
    }

    /** Muted date line for empty-day states, keeping relative day ("dziś"/"wczoraj"/"jutro") out of the title. */
    fun formatEmptyDayDateLine(date: LocalDate, today: LocalDate): String {
        val full = formatFullDate(date)
        return when (date) {
            today -> "dziś · $full"
            today.plus(1, DateTimeUnit.DAY) -> "jutro · $full"
            today.minus(1, DateTimeUnit.DAY) -> "wczoraj · $full"
            else -> full
        }
    }

    data class SyncStatusLines(
        val lightCheckLine: String,
        val fullSyncLine: String,
    )

    fun formatSyncStatus(
        lastLightSyncAtEpochMs: Long?,
        lastFullSyncAtEpochMs: Long?,
        lastBackgroundSyncFailed: Boolean,
        nowEpochMs: Long = nowMs(),
        jitterMs: Long = BackgroundSyncRegistry.deviceJitterMs,
        backoffUntilMs: Long = BackgroundSyncRegistry.throttleBackoffUntilMs,
    ): SyncStatusLines {
        val todayDate = today(nowEpochMs)
        val nextLightMs = nowEpochMs +
            BackgroundSyncRegistry.millisUntilNextLightCheck(nowEpochMs, jitterMs, backoffUntilMs)
        val nextLabel = formatNextSyncSlot(nextLightMs, todayDate)
        val lastLabel = if (lastLightSyncAtEpochMs != null) {
            "Ostatnio sprawdzono: ${formatSyncMoment(lastLightSyncAtEpochMs, todayDate)}"
        } else {
            "Jeszcze nie sprawdzono"
        }
        val lightCheckLine = buildString {
            append(lastLabel)
            append(" · następne ")
            append(nextLabel)
            if (lastBackgroundSyncFailed) {
                append(" · ostatnia próba nieudana")
            }
            if (LightCheckSchedule.isBackoffActive(nowEpochMs, backoffUntilMs)) {
                append(" · USOS ograniczył zapytania, sprawdzam co ${LightCheckSchedule.BACKOFF_INTERVAL_HOURS} godz.")
            }
        }
        val fullSyncLine = if (lastFullSyncAtEpochMs != null) {
            "Pełna synchronizacja semestru: ${formatSyncMoment(lastFullSyncAtEpochMs, todayDate)}"
        } else {
            "Pełna synchronizacja semestru: jeszcze nie wykonano"
        }
        return SyncStatusLines(
            lightCheckLine = lightCheckLine,
            fullSyncLine = fullSyncLine,
        )
    }

    private fun formatSyncMoment(epochMs: Long, todayDate: LocalDate): String {
        val date = toLocalDate(epochMs)
        val time = formatTime(epochMs)
        return when (date) {
            todayDate -> "dziś $time"
            todayDate.minus(1, DateTimeUnit.DAY) -> "wczoraj $time"
            else -> "${formatShortDate(date)} $time"
        }
    }

    private fun formatNextSyncSlot(nextEpochMs: Long, todayDate: LocalDate): String {
        val date = toLocalDate(nextEpochMs)
        val time = formatTime(nextEpochMs)
        return if (date == todayDate) {
            "ok. $time"
        } else {
            "jutro ok. $time"
        }
    }

    fun formatRelativeSync(epochMs: Long?, nowEpochMs: Long = nowMs()): String {
        if (epochMs == null) return "Nigdy nie synchronizowano"
        val diffMs = (nowEpochMs - epochMs).coerceAtLeast(0L)
        val mins = diffMs / 60_000L
        val hours = diffMs / 3_600_000L
        return when {
            mins < 1 -> "Przed chwilą"
            mins < 60 -> "$mins min temu"
            hours < 24 -> "$hours godz. temu"
            else -> formatShortDateTime(epochMs)
        }
    }

    fun shortWeekdayTitle(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Pon"
        DayOfWeek.TUESDAY -> "Wt"
        DayOfWeek.WEDNESDAY -> "Śr"
        DayOfWeek.THURSDAY -> "Czw"
        DayOfWeek.FRIDAY -> "Pt"
        DayOfWeek.SATURDAY -> "Sob"
        DayOfWeek.SUNDAY -> "Nd"
    }

    fun shortWeekdayUpper(day: DayOfWeek): String = shortWeekdayTitle(day).uppercase()

    data class CountdownParts(
        val bigValue: String,
        val unitLabel: String,
        val isOverdue: Boolean,
        val isUrgent24h: Boolean,
        val compactLabel: String,
    )

    fun countdown(targetEpochMs: Long, nowEpochMs: Long = nowMs()): CountdownParts {
        val diffMs = targetEpochMs - nowEpochMs
        if (diffMs <= 0L) {
            return CountdownParts(
                bigValue = "0",
                unitLabel = "po terminie",
                isOverdue = true,
                isUrgent24h = false,
                compactLabel = "Po terminie",
            )
        }
        val totalMinutes = diffMs / 60_000L
        val totalHours = diffMs / 3_600_000L
        val todayDate = today(nowEpochMs)
        val targetDate = toLocalDate(targetEpochMs)
        val calendarDays = todayDate.daysUntil(targetDate)
        val isUrgent = diffMs <= 86_400_000L

        return when {
            totalHours < 1L -> {
                val mins = totalMinutes.coerceAtLeast(1L)
                CountdownParts(
                    bigValue = mins.toString(),
                    unitLabel = if (mins == 1L) "minuta została" else "min zostało",
                    isOverdue = false,
                    isUrgent24h = true,
                    compactLabel = "za $mins min",
                )
            }
            totalHours < 24L -> {
                CountdownParts(
                    bigValue = totalHours.toString(),
                    unitLabel = when {
                        totalHours == 1L -> "godzina została"
                        totalHours in 2L..4L -> "godziny zostały"
                        else -> "godzin zostało"
                    },
                    isOverdue = false,
                    isUrgent24h = true,
                    compactLabel = "za $totalHours godz.",
                )
            }
            calendarDays <= 1 -> {
                CountdownParts(
                    bigValue = "1",
                    unitLabel = "dzień został",
                    isOverdue = false,
                    isUrgent24h = diffMs <= 86_400_000L,
                    compactLabel = "Jutro, ${formatTime(targetEpochMs)}",
                )
            }
            else -> {
                CountdownParts(
                    bigValue = calendarDays.toString(),
                    unitLabel = if (calendarDays in 2..4) "dni zostały" else "dni zostało",
                    isOverdue = false,
                    isUrgent24h = false,
                    compactLabel = "za $calendarDays dni",
                )
            }
        }
    }

    fun formatFileSize(bytes: Long?): String? {
        if (bytes == null || bytes <= 0L) return null
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> {
                val tenths = (bytes * 10L) / (1024L * 1024L)
                "${tenths / 10L}.${tenths % 10L} MB"
            }
        }
    }

    private fun shortMonthUpper(month: Month): String = when (month) {
        Month.JANUARY -> "STY"
        Month.FEBRUARY -> "LUT"
        Month.MARCH -> "MAR"
        Month.APRIL -> "KWI"
        Month.MAY -> "MAJ"
        Month.JUNE -> "CZE"
        Month.JULY -> "LIP"
        Month.AUGUST -> "SIE"
        Month.SEPTEMBER -> "WRZ"
        Month.OCTOBER -> "PAŹ"
        Month.NOVEMBER -> "LIS"
        Month.DECEMBER -> "GRU"
    }

    private fun genitiveMonthShort(month: Month): String = when (month) {
        Month.JANUARY -> "sty"
        Month.FEBRUARY -> "lut"
        Month.MARCH -> "mar"
        Month.APRIL -> "kwi"
        Month.MAY -> "maj"
        Month.JUNE -> "cze"
        Month.JULY -> "lip"
        Month.AUGUST -> "sie"
        Month.SEPTEMBER -> "wrz"
        Month.OCTOBER -> "paź"
        Month.NOVEMBER -> "lis"
        Month.DECEMBER -> "gru"
    }

    private fun nominativeMonthTitle(month: Month): String = when (month) {
        Month.JANUARY -> "Styczeń"
        Month.FEBRUARY -> "Luty"
        Month.MARCH -> "Marzec"
        Month.APRIL -> "Kwiecień"
        Month.MAY -> "Maj"
        Month.JUNE -> "Czerwiec"
        Month.JULY -> "Lipiec"
        Month.AUGUST -> "Sierpień"
        Month.SEPTEMBER -> "Wrzesień"
        Month.OCTOBER -> "Październik"
        Month.NOVEMBER -> "Listopad"
        Month.DECEMBER -> "Grudzień"
    }

    private fun genitiveMonthLower(month: Month): String = when (month) {
        Month.JANUARY -> "stycznia"
        Month.FEBRUARY -> "lutego"
        Month.MARCH -> "marca"
        Month.APRIL -> "kwietnia"
        Month.MAY -> "maja"
        Month.JUNE -> "czerwca"
        Month.JULY -> "lipca"
        Month.AUGUST -> "sierpnia"
        Month.SEPTEMBER -> "września"
        Month.OCTOBER -> "października"
        Month.NOVEMBER -> "listopada"
        Month.DECEMBER -> "grudnia"
    }

    private fun fullWeekdayLower(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "poniedziałek"
        DayOfWeek.TUESDAY -> "wtorek"
        DayOfWeek.WEDNESDAY -> "środa"
        DayOfWeek.THURSDAY -> "czwartek"
        DayOfWeek.FRIDAY -> "piątek"
        DayOfWeek.SATURDAY -> "sobota"
        DayOfWeek.SUNDAY -> "niedziela"
    }

    private fun Int.pad2(): String = toString().padStart(2, '0')
}
