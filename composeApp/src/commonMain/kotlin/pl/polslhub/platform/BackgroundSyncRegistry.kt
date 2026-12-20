package pl.polslhub.platform

import pl.polslhub.demo.DemoModeSession
import kotlin.concurrent.Volatile
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.milliseconds

enum class SyncTrigger {
    PERIODIC_SCHEDULE,
    PERIODIC_DAILY,
    MANUAL,
}

/**
 * Hook registered by the application layer in Phase 3 so platform background workers
 * (Android WorkManager and Desktop periodic timer) can trigger a full USOS + Moodle sync
 * without introducing circular dependencies.
 */
object BackgroundSyncRegistry {
    @Volatile
    var onBackgroundSync: (suspend (SyncTrigger) -> Unit)? = null

    suspend fun triggerSync(trigger: SyncTrigger) {
        if (DemoModeSession.isDemoActive) return
        onBackgroundSync?.invoke(trigger)
    }

    /** Interval of the light check in normal mode; see [LightCheckSchedule.INTERVAL_HOURS]. */
    const val LIGHT_CHECK_INTERVAL_HOURS = LightCheckSchedule.INTERVAL_HOURS

    /** Random per-device offset (0 until [LightCheckSchedule.MAX_JITTER_MINUTES] min), set by AppContainer. */
    @Volatile
    var deviceJitterMs: Long = 0L

    /** While now < this value USOS throttled us recently and the light check runs only every 6 h. */
    @Volatile
    var throttleBackoffUntilMs: Long = 0L

    /** Milliseconds from [nowMs] until the next light-check slot in Polish time (always > 0). */
    fun millisUntilNextLightCheck(
        nowMs: Long,
        jitterMs: Long = deviceJitterMs,
        backoffUntilMs: Long = throttleBackoffUntilMs,
    ): Long = LightCheckSchedule.nextSlotMs(
        nowMs = nowMs,
        jitterMs = jitterMs,
        intervalHours = LightCheckSchedule.effectiveIntervalHours(nowMs, backoffUntilMs),
    ) - nowMs
}

/**
 * Pure schedule maths of the light check (plan for 21 days, grades, Moodle, mail, crstests change detection).
 *
 * Slots fall on full hours from [FIRST_HOUR] to 23 (Europe/Warsaw) plus a per-device jitter, so nothing runs
 * between 00:00 and 06:00. After USOS throttled us the interval becomes [BACKOFF_INTERVAL_HOURS] for
 * [BACKOFF_DURATION_HOURS] hours.
 */
object LightCheckSchedule {
    /** Normal light-check interval. Change this single constant to tune the frequency. */
    const val INTERVAL_HOURS = 1
    const val FIRST_HOUR = 6
    /** Exclusive end of the active window: 24 means the last slot is 23:xx, nothing after midnight. */
    const val END_HOUR = 24
    const val MAX_JITTER_MINUTES = 20
    const val BACKOFF_INTERVAL_HOURS = 6
    const val BACKOFF_DURATION_HOURS = 24
    /** A run may start this much earlier than the nominal interval after the previous attempt (WorkManager drift). */
    const val EARLY_TOLERANCE_MINUTES = 15

    private const val HOUR_MS = 3_600_000L
    private val tz = kotlinx.datetime.TimeZone.of("Europe/Warsaw")

    fun jitterFromRandom(random: Long): Long =
        ((random % (MAX_JITTER_MINUTES * 60_000L)) + MAX_JITTER_MINUTES * 60_000L) % (MAX_JITTER_MINUTES * 60_000L)

    fun isBackoffActive(nowMs: Long, backoffUntilMs: Long): Boolean = nowMs < backoffUntilMs

    fun effectiveIntervalHours(nowMs: Long, backoffUntilMs: Long): Int =
        if (isBackoffActive(nowMs, backoffUntilMs)) BACKOFF_INTERVAL_HOURS else INTERVAL_HOURS

    fun backoffUntil(nowMs: Long): Long = nowMs + BACKOFF_DURATION_HOURS * HOUR_MS

    fun slotHours(intervalHours: Int): List<Int> =
        (FIRST_HOUR until END_HOUR step intervalHours.coerceAtLeast(1)).toList()

    fun isQuietHour(nowMs: Long): Boolean {
        val hour = kotlinx.datetime.Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz).hour
        return hour < FIRST_HOUR || hour >= END_HOUR
    }

    /** Epoch millis of the first slot strictly after [nowMs]. */
    fun nextSlotMs(nowMs: Long, jitterMs: Long, intervalHours: Int): Long {
        val now = kotlinx.datetime.Instant.fromEpochMilliseconds(nowMs)
        val today = now.toLocalDateTime(tz).date
        val hours = slotHours(intervalHours)
        val jitter = jitterMs.milliseconds
        val candidates = hours.map { today.atTime(it, 0).toInstant(tz) + jitter } +
            hours.map { today.plus(1, kotlinx.datetime.DateTimeUnit.DAY).atTime(it, 0).toInstant(tz) + jitter }
        return candidates.first { it > now }.toEpochMilliseconds()
    }

    /**
     * Gate applied when a platform timer fires: false in quiet hours, or when the previous attempt was
     * too recent for the current (possibly backed-off) interval.
     */
    fun shouldRunNow(nowMs: Long, lastAttemptMs: Long?, backoffUntilMs: Long): Boolean {
        if (isQuietHour(nowMs)) return false
        if (lastAttemptMs == null) return true
        val minGap = effectiveIntervalHours(nowMs, backoffUntilMs) * HOUR_MS - EARLY_TOLERANCE_MINUTES * 60_000L
        return nowMs - lastAttemptMs >= minGap
    }
}
