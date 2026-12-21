package pl.polslhub.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import pl.polslhub.demo.DemoModeSession
import pl.polslhub.platform.BackgroundSyncRegistry
import pl.polslhub.platform.SyncTrigger
import pl.polslhub.widget.refreshNextLessonsWidget

/**
 * Periodic WorkManager job executing full timetable/Moodle sync on connected network.
 */
class PolslSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (DemoModeSession.isDemoActive) return Result.success()
        return try {
            BackgroundSyncRegistry.triggerSync(SyncTrigger.PERIODIC_SCHEDULE)
            refreshNextLessonsWidget(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}

/**
 * Light WorkManager job (hourly 06:00-24:00 Polish time, plus jitter): plan changes in the coming weeks, new USOS/Moodle grades,
 * mail and upcoming 24h assignment deadlines.
 */
class DailyGradesAndDeadlinesWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (DemoModeSession.isDemoActive) return Result.success()
        return try {
            BackgroundSyncRegistry.triggerSync(SyncTrigger.PERIODIC_DAILY)
            refreshNextLessonsWidget(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}

/**
 * Hourly offline WorkManager job keeping the "Najbliższe zajęcia" Glance widget up to date.
 */
class GlanceWidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (DemoModeSession.isDemoActive) return Result.success()
        return try {
            refreshNextLessonsWidget(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success()
        }
    }
}
