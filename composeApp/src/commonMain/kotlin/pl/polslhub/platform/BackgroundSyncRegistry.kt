package pl.polslhub.platform

import kotlin.concurrent.Volatile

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
}
