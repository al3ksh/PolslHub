package pl.polslhub.platform

import kotlin.concurrent.Volatile
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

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
        onBackgroundSync?.invoke(trigger)
    }

    /**
     * The light check ([SyncTrigger.PERIODIC_DAILY]: plan for the coming weeks, grades, Moodle, mail) runs every
     * [LIGHT_CHECK_INTERVAL_HOURS] hours at fixed local times: 2:00, 8:00, 14:00 and 20:00.
     */
    const val LIGHT_CHECK_INTERVAL_HOURS = 6
    private const val LIGHT_CHECK_ANCHOR_HOUR = 20

    /** Milliseconds from [nowMs] until the next light-check slot in Polish time (always > 0). */
    fun millisUntilNextLightCheck(nowMs: Long): Long {
        val tz = kotlinx.datetime.TimeZone.of("Europe/Warsaw")
        val now = kotlinx.datetime.Instant.fromEpochMilliseconds(nowMs)
        val today = now.toLocalDateTime(tz).date
        val slots = (0 until 24 / LIGHT_CHECK_INTERVAL_HOURS)
            .map { (LIGHT_CHECK_ANCHOR_HOUR + it * LIGHT_CHECK_INTERVAL_HOURS) % 24 }
            .sorted()
        val target = (slots.map { today.atTime(it, 0).toInstant(tz) } +
            today.plus(1, kotlinx.datetime.DateTimeUnit.DAY).atTime(slots.first(), 0).toInstant(tz))
            .first { it > now }
        return (target - now).inWholeMilliseconds
    }
}
