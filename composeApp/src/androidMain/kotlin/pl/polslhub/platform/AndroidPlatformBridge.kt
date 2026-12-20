package pl.polslhub.platform

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.DownloadManager
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.polslhub.MainActivity
import pl.polslhub.worker.DailyGradesAndDeadlinesWorker
import pl.polslhub.worker.GlanceWidgetRefreshWorker
import pl.polslhub.worker.PolslSyncWorker
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Android implementation of [PlatformBridge], [FileSaver], and [NotificationBridge].
 */
class AndroidPlatformBridge(
    private val context: Context,
) : PlatformBridge, FileSaver, NotificationBridge, LessonReminderScheduler, pl.polslhub.update.UpdateInstaller {

    private val appContext: Context = context.applicationContext

    private val updateInstaller = AndroidUpdateInstaller(context)
    override val installExtension: String? get() = updateInstaller.installExtension
    override fun createSink(fileName: String) = updateInstaller.createSink(fileName)
    override fun install(path: String) = updateInstaller.install(path)

    override fun replaceLessonReminders(reminders: List<LessonReminder>) {
        runCatching { AndroidLessonReminderScheduler(appContext).replace(reminders) }
    }

    override fun openBrowser(url: String) {
        AndroidOAuthCallbackProvider.openInCustomTabsOrBrowser(context, url)
    }

    override suspend fun exportIcs(filename: String, icsContent: String): Boolean {
        val safeName = if (filename.endsWith(".ics", ignoreCase = true)) {
            filename
        } else {
            "$filename.ics"
        }
        return saveAndOpenFile(
            filename = safeName,
            bytes = icsContent.toByteArray(Charsets.UTF_8),
            mimeType = "text/calendar",
        )
    }

    override suspend fun saveAndOpenFile(
        filename: String,
        bytes: ByteArray,
        mimeType: String?,
    ): Boolean = withContext(Dispatchers.IO) {
        val safeName = sanitizeFilename(filename)
        val exportsDir = File(appContext.cacheDir, EXPORTS_DIR_NAME).apply { mkdirs() }
        val targetFile = File(exportsDir, safeName)

        runCatching {
            targetFile.writeBytes(bytes)
            val authority = "${appContext.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(appContext, authority, targetFile)
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: guessMimeType(safeName)

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }

            try {
                context.startActivity(viewIntent)
                true
            } catch (_: ActivityNotFoundException) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = resolvedMime
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, safeName).apply {
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(chooser)
                true
            }
        }.getOrDefault(false)
    }

    /** API 29+: inserts into MediaStore.Downloads (the system renames duplicates to "name (1).ext"). Older: unsupported (null). */
    override suspend fun saveToDownloads(
        filename: String,
        bytes: ByteArray,
        mimeType: String?,
    ): SavedDownload? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null
        val safeName = filename.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[<>:\"|?*\\u0000-\\u001F]"), "_").trim().ifEmpty { "plik" }
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: guessMimeType(safeName)
        val resolver = appContext.contentResolver
        var uri: Uri? = null
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val created = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore insert failed")
            uri = created
            resolver.openOutputStream(created)?.use { it.write(bytes) } ?: error("No output stream")
            resolver.update(created, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            val finalName = resolver.query(created, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: safeName
            SavedDownload(finalName, created.toString(), resolvedMime)
        }.getOrElse {
            uri?.let { u -> runCatching { resolver.delete(u, null, null) } }
            null
        }
    }

    override fun revealDownload(saved: SavedDownload): Boolean = runCatching {
        context.startActivity(
            Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        true
    }.getOrDefault(false)

    override fun openDownload(saved: SavedDownload): Boolean = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(saved.location), saved.mimeType ?: guessMimeType(saved.displayName))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        true
    }.getOrDefault(false)

    override fun showNotification(title: String, body: String, notificationId: Int) {
        showNotification(
            title = title,
            body = body,
            notificationId = notificationId,
            channel = inferChannel(title),
            targetId = null,
        )
    }

    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
    ) {
        showNotification(
            title = title,
            body = body,
            notificationId = notificationId,
            channel = channel,
            targetId = null,
        )
    }

    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
        targetId: String?,
    ) {
        ensureNotificationChannels(appContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return
            }
        }

        val managerCompat = NotificationManagerCompat.from(appContext)
        if (!managerCompat.areNotificationsEnabled()) {
            return
        }

        val isTestNotification = notificationId == NotificationTargetMapper.TEST_NOTIFICATION_ID
        val target = NotificationTargetMapper.targetForNotification(channel, targetId)
        val requestCode = NotificationTargetMapper.requestCodeFor(
            notificationId,
            channel,
            if (isTestNotification) null else target.itemId,
        )
        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            action = "${NotificationTargetMapper.ACTION_OPEN_NOTIFICATION}.${channel.channelId}"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!isTestNotification) {
                putExtra(NotificationTargetMapper.EXTRA_DESTINATION, target.destination.name)
                putExtra(NotificationTargetMapper.EXTRA_CHANNEL, channel.name)
                target.itemId?.let { putExtra(NotificationTargetMapper.EXTRA_ITEM_ID, it) }
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val smallIcon = appContext.applicationInfo.icon.takeIf { it != 0 }
            ?: android.R.drawable.ic_dialog_info

        val notification = NotificationCompat.Builder(appContext, channel.channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            managerCompat.notify(notificationId, notification)
        }
    }

    override fun scheduleBackgroundSync(intervalHours: Long) {
        val safeIntervalHours = intervalHours.coerceAtLeast(1L)
        val workManager = WorkManager.getInstance(appContext)
        val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val periodicSyncRequest = PeriodicWorkRequestBuilder<PolslSyncWorker>(
            safeIntervalHours,
            TimeUnit.HOURS,
        )
            .setConstraints(networkConstraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_PERIODIC_SYNC,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicSyncRequest,
        )

        // Light check every hour 06:00-24:00 (Polish time) plus a per-device jitter; quiet hours and backoff are
        // applied again in SyncCoordinator when the job fires.
        val dailyRequest = PeriodicWorkRequestBuilder<DailyGradesAndDeadlinesWorker>(
            BackgroundSyncRegistry.LIGHT_CHECK_INTERVAL_HOURS.toLong(),
            TimeUnit.HOURS,
        )
            .setConstraints(networkConstraints)
            .setInitialDelay(
                BackgroundSyncRegistry.millisUntilNextLightCheck(System.currentTimeMillis()),
                TimeUnit.MILLISECONDS,
            )
            .build()

        // Older versions ran this job once a day at a random hour under a different name.
        workManager.cancelUniqueWork(WORK_DAILY_SYNC_LEGACY)
        workManager.cancelUniqueWork(WORK_LIGHT_CHECK_6H)
        workManager.enqueueUniquePeriodicWork(
            WORK_DAILY_SYNC,
            ExistingPeriodicWorkPolicy.UPDATE,
            dailyRequest,
        )

        scheduleWidgetRefresh(appContext)
    }

    override fun cancelBackgroundSync() {
        val workManager = WorkManager.getInstance(appContext)
        workManager.cancelUniqueWork(WORK_PERIODIC_SYNC)
        workManager.cancelUniqueWork(WORK_DAILY_SYNC)
        workManager.cancelUniqueWork(WORK_WIDGET_REFRESH)
    }

    private fun inferChannel(title: String): NotificationChannelKind {
        val lower = title.lowercase()
        return when {
            "poczt" in lower || "wiadomoś" in lower || "mail" in lower -> NotificationChannelKind.MAIL
            "ocen" in lower -> NotificationChannelKind.GRADES
            "termin" in lower || "zadani" in lower -> NotificationChannelKind.DEADLINES
            else -> NotificationChannelKind.PLAN_CHANGES
        }
    }

    private fun sanitizeFilename(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace("..", "_")
            .replace(Regex("[^a-zA-Z0-9._\\-() ]"), "_")
            .trim()
        return base.ifEmpty { "polslhub_export.bin" }
    }

    private fun guessMimeType(filename: String): String {
        val ext = filename.substringAfterLast('.', "").lowercase()
        if (ext == "ics") return "text/calendar"
        if (ext.isEmpty()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
    }

    companion object {
        private const val EXPORTS_DIR_NAME = "exports"
        const val WORK_PERIODIC_SYNC = "polslhub_periodic_sync"
        const val WORK_DAILY_SYNC = "polslhub_light_check_1h"
        private const val WORK_LIGHT_CHECK_6H = "polslhub_light_check_6h"
        private const val WORK_DAILY_SYNC_LEGACY = "polslhub_daily_sync"
        const val WORK_WIDGET_REFRESH = "polslhub_widget_refresh"

        fun ensureNotificationChannels(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channels = listOf(
                NotificationChannel(
                    NotificationChannelKind.PLAN_CHANGES.channelId,
                    "Zmiany w planie",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Powiadomienia o nowych, przeniesionych lub odwołanych zajęciach oraz zmianach sal."
                },
                NotificationChannel(
                    NotificationChannelKind.GRADES.channelId,
                    "Nowe oceny",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Powiadomienia o nowych ocenach z USOS i Moodle."
                },
                NotificationChannel(
                    NotificationChannelKind.TESTS.channelId,
                    "Sprawdziany",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Nowe punkty, plusy, minusy i oceny cząstkowe ze sprawdzianów w USOS."
                },
                NotificationChannel(
                    NotificationChannelKind.DEADLINES.channelId,
                    "Terminy zadań",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Przypomnienia o zbliżających się terminach zadań na Moodle."
                },
                NotificationChannel(
                    NotificationChannelKind.MAIL.channelId,
                    "Poczta studencka",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Powiadomienia o nowych wiadomościach na poczcie @student.polsl.pl."
                },
                NotificationChannel(
                    NotificationChannelKind.LESSONS.channelId,
                    "Przypomnienia o zajęciach",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Przypomnienie na chwilę przed rozpoczęciem zajęć."
                },
            )
            manager.createNotificationChannels(channels)
        }

        fun scheduleWidgetRefresh(context: Context) {
            val widgetRequest = PeriodicWorkRequestBuilder<GlanceWidgetRefreshWorker>(
                1L,
                TimeUnit.HOURS,
            ).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_WIDGET_REFRESH,
                ExistingPeriodicWorkPolicy.KEEP,
                widgetRequest,
            )
        }
    }
}
