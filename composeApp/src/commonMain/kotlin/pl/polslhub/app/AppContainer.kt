package pl.polslhub.app

import pl.polslhub.platform.LessonReminderScheduler
import pl.polslhub.platform.LessonReminderPlanner
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.Instant
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.platform.NotificationPreferences
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import app.cash.sqldelight.db.SqlDriver
import pl.polslhub.db.DatabaseDriverFactory
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.demo.createDemoHttpClient
import pl.polslhub.mail.OutlookAuthClient
import pl.polslhub.mail.OutlookGraphClient
import pl.polslhub.mail.OutlookRepository
import kotlinx.serialization.json.Json
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.Lesson
import pl.polslhub.model.NotificationHistoryStore
import pl.polslhub.model.PlanChange
import pl.polslhub.model.SyncResult
import pl.polslhub.moodle.MoodleApiClient
import pl.polslhub.moodle.MoodleRepository
import pl.polslhub.notes.NotesRepository
import pl.polslhub.notes.NotesSyncClient
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.platform.BackgroundSyncRegistry
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.NotificationBridge
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.platform.SyncTrigger
import pl.polslhub.platform.createPolslHttpClient
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.update.UpdateInstaller
import pl.polslhub.update.UpdateSettingsStore
import pl.polslhub.platform.LightCheckSchedule
import pl.polslhub.usos.CrstestsChangeDetector
import pl.polslhub.usos.UsosApiClient
import pl.polslhub.usos.UsosGradesSyncResult
import pl.polslhub.usos.UsosOAuthClient
import pl.polslhub.usos.UsosRepository
import pl.polslhub.usos.UsosTestsSyncResult

/**
 * Resolved base surface polarity. User preferences are stored as [ThemeMode] + [ThemeAccent];
 * this enum stays with only [LIGHT] and [OBSIDIAN] for palette/surface resolution.
 */
enum class ThemePreset(
    val dbValue: String,
    val displayName: String,
    val subtitle: String,
    val isLight: Boolean,
) {
    LIGHT(
        dbValue = "light",
        displayName = "Jasny",
        subtitle = "Jasne tło i czyste szkło",
        isLight = true,
    ),
    OBSIDIAN(
        dbValue = "obsidian",
        displayName = "Ciemny",
        subtitle = "Głęboka czerń bez odblasków",
        isLight = false,
    );

    companion object {
        fun fromDb(value: String?): ThemePreset =
            if (ThemePreference.migrateFromLegacyPreset(value).mode == ThemeMode.LIGHT) LIGHT else OBSIDIAN
    }
}

enum class ThemeMode(val dbValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    fun label(systemLabel: String): String = when (this) {
        SYSTEM -> systemLabel
        LIGHT -> "Jasny"
        DARK -> "Ciemny"
    }

    fun hint(resolvedIsLight: Boolean, systemSubject: String): String = when (this) {
        SYSTEM -> "Zmienia się razem z $systemSubject, teraz ${if (resolvedIsLight) "jasny" else "ciemny"}"
        LIGHT -> "Zawsze jasny"
        DARK -> "Zawsze ciemny"
    }

    fun resolvePreset(systemIsDark: Boolean): ThemePreset = when (this) {
        SYSTEM -> if (systemIsDark) ThemePreset.OBSIDIAN else ThemePreset.LIGHT
        LIGHT -> ThemePreset.LIGHT
        DARK -> ThemePreset.OBSIDIAN
    }

    companion object {
        fun fromDb(value: String?): ThemeMode =
            entries.firstOrNull { it.dbValue == value } ?: SYSTEM
    }
}

enum class ThemeAccent(
    val dbValue: String,
    val displayName: String,
    val lightHex: Long,
    val darkHex: Long,
) {
    MONO("mono", "Mono", 0xFF0F172A, 0xFFF1F5F9),
    BLUE("blue", "Niebieski", 0xFF2563EB, 0xFF60A5FA),
    GREEN("green", "Zielony", 0xFF059669, 0xFF34D399),
    VIOLET("violet", "Fioletowy", 0xFF7C3AED, 0xFFA78BFA),
    ORANGE("orange", "Pomarańczowy", 0xFFEA580C, 0xFFFB923C),
    AMBER("amber", "Bursztynowy", 0xFFB45309, 0xFFFBBF24);

    fun hexFor(isLight: Boolean): Long = if (isLight) lightHex else darkHex

    companion object {
        fun fromDb(value: String?): ThemeAccent =
            entries.firstOrNull { it.dbValue == value } ?: BLUE
    }
}

data class ThemePreference(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val accent: ThemeAccent = ThemeAccent.BLUE,
) {
    companion object {
        /** Maps a legacy `theme_preset` DB value (or null/blank) to the new mode + accent pair. */
        fun migrateFromLegacyPreset(rawPreset: String?): ThemePreference = when (rawPreset?.trim()?.lowercase()) {
            null, "" -> ThemePreference(ThemeMode.SYSTEM, ThemeAccent.BLUE)
            "light" -> ThemePreference(ThemeMode.LIGHT, ThemeAccent.BLUE)
            "light_peach", "sunset" -> ThemePreference(ThemeMode.LIGHT, ThemeAccent.ORANGE)
            "light_mint" -> ThemePreference(ThemeMode.LIGHT, ThemeAccent.GREEN)
            "light_lavender" -> ThemePreference(ThemeMode.LIGHT, ThemeAccent.VIOLET)
            "light_paper" -> ThemePreference(ThemeMode.LIGHT, ThemeAccent.AMBER)
            "obsidian", "midnight", "aurora" -> ThemePreference(ThemeMode.DARK, ThemeAccent.BLUE)
            "graphite" -> ThemePreference(ThemeMode.DARK, ThemeAccent.MONO)
            "emerald" -> ThemePreference(ThemeMode.DARK, ThemeAccent.GREEN)
            "amethyst" -> ThemePreference(ThemeMode.DARK, ThemeAccent.VIOLET)
            else -> ThemePreference(ThemeMode.SYSTEM, ThemeAccent.BLUE)
        }

        /** Reads current mode/accent when stored; otherwise falls back to legacy preset migration. */
        fun resolve(
            rawMode: String?,
            rawAccent: String?,
            rawLegacyPreset: String?,
        ): ThemePreference = if (!rawMode.isNullOrBlank()) {
            ThemePreference(
                mode = ThemeMode.fromDb(rawMode),
                accent = ThemeAccent.fromDb(rawAccent),
            )
        } else {
            migrateFromLegacyPreset(rawLegacyPreset)
        }
    }
}

data class FullSyncReport(
    val scheduleResult: SyncResult,
    val gradesResult: UsosGradesSyncResult?,
    val moodleResult: SyncResult?,
    val newChangesCount: Int,
    val newGradesCount: Int,
    val upcoming24hCount: Int,
    val mailResult: SyncResult? = null,
    val newUnreadMailCount: Int = 0,
    val crstestsResult: UsosTestsSyncResult? = null,
    val notesResult: SyncResult? = null,
)

data class SyncStatusSnapshot(
    val lastLightSyncAtEpochMs: Long? = null,
    val lastFullSyncAtEpochMs: Long? = null,
    val lastBackgroundSyncFailed: Boolean = false,
)

/**
 * Coordinates sequential USOS + Moodle + Outlook + Notes syncs, emits platform notifications on schedule
 * changes / new USOS grades / 24h Moodle deadlines / new unread mail, and invokes [onAfterSync] (e.g. Glance refresh).
 */
class SyncCoordinator(
    private val database: PolslHubDatabase,
    private val usosRepository: UsosRepository,
    private val moodleRepository: MoodleRepository,
    private val oauthClient: UsosOAuthClient,
    private val platformBridge: PlatformBridge,
    private val outlookRepository: OutlookRepository? = null,
    private val notesRepository: NotesRepository? = null,
    private val onAfterSync: suspend () -> Unit = {},
    private val clockMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val notificationPreferences: () -> NotificationPreferences = { NotificationPreferences() },
    private val notificationHistory: NotificationHistoryStore? = null,
    private val onStatusUpdated: (SyncStatusSnapshot) -> Unit = {},
) {
    private val syncMutex = Mutex()
    private val notificationBridge: NotificationBridge? = platformBridge as? NotificationBridge

    suspend fun syncAll(trigger: SyncTrigger): FullSyncReport = syncMutex.withLock {
        try {
            val activePlan = usosRepository.getActivePlan() ?: usosRepository.ensureDefaultPlan()
            val usosLoggedIn = oauthClient.isLoggedIn()

            var newChangesCount = 0
            val scheduleResult: SyncResult = when (trigger) {
                SyncTrigger.MANUAL,
                SyncTrigger.PERIODIC_SCHEDULE,
                SyncTrigger.PERIODIC_DAILY,
                -> {
                    val maxChangeIdBefore = usosRepository.getAllChanges().maxOfOrNull { it.id } ?: 0L
                    // The frequent light check only looks at the coming weeks: a few cheap USOS requests.
                    // The whole semester is fetched by PERIODIC_SCHEDULE (every few days) and MANUAL.
                    val windowDays = if (trigger == SyncTrigger.PERIODIC_DAILY) DAILY_PLAN_WINDOW_DAYS else null
                    val result = usosRepository.syncPlan(activePlan.id, windowDays)
                    val newChanges = usosRepository.getChangesByPlan(activePlan.id)
                        .filter { it.id > maxChangeIdBefore }
                    newChangesCount = newChanges.size
                    if (newChanges.isNotEmpty()) {
                        val body = if (newChanges.size == 1) {
                            newChanges.first().summary
                        } else {
                            "Wykryto ${newChanges.size} zmian w planie. ${newChanges.first().summary}"
                        }
                        sendNotification(
                            title = "Zmiana w planie: ${activePlan.name}",
                            body = body,
                            notificationId = NOTIF_ID_PLAN_CHANGES,
                            channel = NotificationChannelKind.PLAN_CHANGES,
                            targetId = planChangeTargetId(newChanges),
                        )
                    }
                    result
                }
            }

            val gradesResult = if (usosLoggedIn) {
                usosRepository.syncGrades().also { result ->
                    if (result.newGradesCount > 0) {
                        sendNotification(
                            title = "Nowa ocena w USOS",
                            body = if (result.newGradesCount == 1) {
                                "Pojawiła się 1 nowa ocena w USOS. Sprawdź zakładkę Oceny."
                            } else {
                                "Pojawiło się ${result.newGradesCount} nowych ocen w USOS."
                            },
                            notificationId = NOTIF_ID_GRADES,
                            channel = NotificationChannelKind.GRADES,
                            targetId = "usos",
                        )
                    }
                }
            } else {
                null
            }

            val crstestsResult = if (
                usosLoggedIn &&
                (trigger == SyncTrigger.MANUAL || trigger == SyncTrigger.PERIODIC_DAILY)
            ) {
                syncCrstestsAndNotify(trigger)
            } else {
                null
            }

            val moodleInstances = moodleRepository.getInstances()
            val moodleResult = if (moodleInstances.isNotEmpty()) {
                moodleRepository.syncAllInstances(includeCourseContents = false)
            } else {
                null
            }

            val upcoming24hCount = notifyUpcomingDeadlines()

            var newUnreadMailCount = 0
            val mailResult = if (
                (trigger == SyncTrigger.MANUAL || trigger == SyncTrigger.PERIODIC_DAILY) &&
                outlookRepository != null &&
                outlookRepository.isLoggedIn()
            ) {
                val unreadBefore = outlookRepository.getInboxMessages().count { !it.isRead }
                val result = outlookRepository.syncInbox()
                if (result is SyncResult.Success) {
                    val inbox = outlookRepository.getInboxMessages()
                    val unreadAfter = inbox.count { !it.isRead }
                    if (unreadAfter > unreadBefore) {
                        newUnreadMailCount = unreadAfter - unreadBefore
                        val newestUnread = inbox.firstOrNull { !it.isRead }
                        val title = if (newUnreadMailCount == 1) {
                            "Nowa wiadomość w poczcie"
                        } else {
                            "Nowe wiadomości w poczcie ($newUnreadMailCount)"
                        }
                        val body = newestUnread?.let { "${it.senderName}: ${it.subject}" }
                            ?: "Sprawdź skrzynkę @student.polsl.pl."
                        sendNotification(
                            title = title,
                            body = body,
                            notificationId = NOTIF_ID_MAIL,
                            channel = NotificationChannelKind.MAIL,
                            targetId = if (newUnreadMailCount == 1) newestUnread?.id else null,
                        )
                    }
                }
                result
            } else {
                null
            }

            val notesRepo = notesRepository
            val notesResult = if (notesRepo != null) {
                val notesConfig = try {
                    notesRepo.getSyncConfig()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
                if (notesConfig != null && notesConfig.mode != NotesSyncMode.DISABLED) {
                    notesRepo.syncWithServer()
                } else {
                    null
                }
            } else {
                null
            }

            val planSucceeded = scheduleResult is SyncResult.Success || scheduleResult is SyncResult.Partial
            val moodleSucceeded = moodleResult is SyncResult.Success || moodleResult is SyncResult.Partial
            val mailSucceeded = mailResult is SyncResult.Success || mailResult is SyncResult.Partial
            val anyError = scheduleResult is SyncResult.Error ||
                gradesResult?.syncResult is SyncResult.Error ||
                moodleResult is SyncResult.Error ||
                mailResult is SyncResult.Error ||
                (usosLoggedIn && scheduleResult is SyncResult.AuthRequired)

            if (!anyError && (planSucceeded || moodleSucceeded || mailSucceeded)) {
                recordSyncSuccess(trigger, clockMillis())
            } else if (anyError && trigger != SyncTrigger.MANUAL) {
                recordBackgroundFailure()
            }

            if (trigger != SyncTrigger.PERIODIC_DAILY || newChangesCount > 0 || moodleInstances.isNotEmpty() || newUnreadMailCount > 0) {
                try {
                    onAfterSync()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // Widget refresh errors must never abort sync completion.
                }
            }

            FullSyncReport(
                scheduleResult = scheduleResult,
                gradesResult = gradesResult,
                moodleResult = moodleResult,
                newChangesCount = newChangesCount,
                newGradesCount = gradesResult?.newGradesCount ?: 0,
                upcoming24hCount = upcoming24hCount,
                mailResult = mailResult,
                newUnreadMailCount = newUnreadMailCount,
                crstestsResult = crstestsResult,
                notesResult = notesResult,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (trigger != SyncTrigger.MANUAL) {
                recordBackgroundFailure()
            }
            throw e
        }
    }

    private fun readSetting(key: String): String? =
        runCatching { database.settingQueries.selectSetting(key).executeAsOneOrNull() }.getOrNull()

    private fun writeSetting(key: String, value: String) {
        runCatching { database.settingQueries.upsertSetting(key, value) }
    }

    /**
     * MANUAL and the very first run (baseline) do the full crstests sync; the hourly light check only
     * compares cheap `user_points` / `user_grades` answers and refreshes changed trees.
     * The baseline run never notifies, later runs notify about new or changed entries.
     */
    private suspend fun syncCrstestsAndNotify(trigger: SyncTrigger): UsosTestsSyncResult? {
        val scopeMissing = readSetting(AppContainer.KEY_CRSTESTS_SCOPE_MISSING)?.toBooleanStrictOrNull() ?: false
        // Without the scope every call fails; only a manual sync (e.g. after re-login) tries again.
        if (scopeMissing && trigger != SyncTrigger.MANUAL) return null

        val nowMs = clockMillis()
        val baselineDone = readSetting(AppContainer.KEY_CRSTESTS_BASELINE_DONE) == "true"
        val before = usosRepository.getAllTestNodes()
        val lastDiscovery = readSetting(AppContainer.KEY_CRSTESTS_LAST_DISCOVERY_AT)?.toLongOrNull()
        val discover = lastDiscovery == null || nowMs - lastDiscovery >= CRSTESTS_DISCOVERY_INTERVAL_MS

        val full = trigger == SyncTrigger.MANUAL || !baselineDone
        val result = if (full) {
            usosRepository.syncCrstests()
        } else {
            usosRepository.lightCheckCrstests(discoverNewRoots = discover)
        }
        when {
            result.missingScope -> writeSetting(AppContainer.KEY_CRSTESTS_SCOPE_MISSING, "true")
            result.syncResult is SyncResult.Success -> writeSetting(AppContainer.KEY_CRSTESTS_SCOPE_MISSING, "false")
        }
        if (result.syncResult is SyncResult.Success) {
            if (full || discover) writeSetting(AppContainer.KEY_CRSTESTS_LAST_DISCOVERY_AT, nowMs.toString())
            if (!baselineDone) {
                writeSetting(AppContainer.KEY_CRSTESTS_BASELINE_DONE, "true")
            } else {
                val changes = CrstestsChangeDetector.diff(before, usosRepository.getAllTestNodes())
                CrstestsChangeDetector.buildNotification(changes)?.let { text ->
                    sendNotification(
                        title = text.title,
                        body = text.body,
                        notificationId = NOTIF_ID_TESTS,
                        channel = NotificationChannelKind.TESTS,
                        targetId = "tests",
                    )
                }
            }
        }
        return result
    }

    private fun recordSyncSuccess(trigger: SyncTrigger, completedAtMs: Long) {
        val current = AppContainer.loadSyncStatus(database)
        val newFull = if (trigger == SyncTrigger.MANUAL || trigger == SyncTrigger.PERIODIC_SCHEDULE) {
            completedAtMs
        } else {
            current.lastFullSyncAtEpochMs
        }
        runCatching {
            database.settingQueries.upsertSetting(AppContainer.KEY_LAST_LIGHT_SYNC_AT, completedAtMs.toString())
            if (newFull != null) {
                database.settingQueries.upsertSetting(AppContainer.KEY_LAST_FULL_SYNC_AT, newFull.toString())
            }
            database.settingQueries.upsertSetting(AppContainer.KEY_LAST_BG_SYNC_FAILED, "false")
        }
        onStatusUpdated(
            SyncStatusSnapshot(
                lastLightSyncAtEpochMs = completedAtMs,
                lastFullSyncAtEpochMs = newFull,
                lastBackgroundSyncFailed = false,
            ),
        )
    }

    private fun recordBackgroundFailure() {
        runCatching {
            database.settingQueries.upsertSetting(AppContainer.KEY_LAST_BG_SYNC_FAILED, "true")
        }
        onStatusUpdated(AppContainer.loadSyncStatus(database).copy(lastBackgroundSyncFailed = true))
    }

    private fun notifyUpcomingDeadlines(): Int {
        val nowMs = clockMillis()
        val leadHours = notificationPreferences().deadlineLeadHours
        val dueSoon = moodleRepository.getAssignmentsDueWithin(nowMs, leadHours)
        if (dueSoon.isEmpty()) return 0

        val alreadyNotified = loadNotifiedDeadlines(nowMs)
        val freshDue = dueSoon.filter { it.id !in alreadyNotified }
        if (freshDue.isNotEmpty()) {
            val title = if (freshDue.size == 1) {
                "Zbliża się termin (${leadHours}h): ${freshDue.first().name}"
            } else {
                "Zbliżają się terminy (${leadHours}h): ${freshDue.size} zadań"
            }
            val body = if (freshDue.size == 1) {
                val item = freshDue.first()
                item.courseName?.let { "$it — termin oddania w ciągu najbliższych $leadHours godzin." }
                    ?: "Termin oddania zadania upływa w ciągu najbliższych $leadHours godzin."
            } else {
                freshDue.take(3).joinToString(" • ") { item ->
                    val course = item.courseName?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    "${item.name}$course"
                }
            }
            sendNotification(
                title = title,
                body = body,
                notificationId = NOTIF_ID_DEADLINES,
                channel = NotificationChannelKind.DEADLINES,
                targetId = if (freshDue.size == 1) freshDue.first().id else null,
            )

            val updated = LinkedHashMap(alreadyNotified)
            for (item in freshDue) {
                updated[item.id] = nowMs
            }
            saveNotifiedDeadlines(updated)
        }
        return dueSoon.size
    }

    private fun loadNotifiedDeadlines(nowMs: Long): Map<String, Long> {
        val raw = runCatching {
            database.settingQueries.selectSetting(KEY_NOTIFIED_DEADLINES).executeAsOneOrNull()
        }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyMap()
        val cutoff = nowMs - DEADLINE_DEDUP_WINDOW_MS
        val result = LinkedHashMap<String, Long>()
        for (entry in raw.split(';')) {
            val idx = entry.lastIndexOf('@')
            if (idx <= 0) continue
            val id = entry.substring(0, idx)
            val ts = entry.substring(idx + 1).toLongOrNull() ?: continue
            if (ts >= cutoff) {
                result[id] = ts
            }
        }
        return result
    }

    private fun saveNotifiedDeadlines(entries: Map<String, Long>) {
        val serialized = serializeNotifiedDeadlines(entries)
        runCatching {
            database.settingQueries.upsertSetting(KEY_NOTIFIED_DEADLINES, serialized)
        }
    }

    private fun sendNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
        targetId: String? = null,
    ) {
        // History is recorded even when the OS notification is disabled or muted by quiet hours.
        runCatching {
            notificationHistory?.record(
                channel = channel,
                title = title,
                body = body,
                timestampMs = clockMillis(),
                target = when (channel) {
                    NotificationChannelKind.PLAN_CHANGES, NotificationChannelKind.LESSONS -> "timetable"
                    NotificationChannelKind.GRADES, NotificationChannelKind.TESTS -> "grades"
                    NotificationChannelKind.DEADLINES -> "deadlines"
                    NotificationChannelKind.MAIL -> "mail"
                },
            )
        }
        val prefs = notificationPreferences()
        if (!prefs.isEnabled(channel)) return
        val localHour = Instant.fromEpochMilliseconds(clockMillis())
            .toLocalDateTime(DateTimeFormatters.WARSAW_TZ).hour
        if (prefs.isQuietAt(localHour)) return
        if (notificationBridge != null) {
            notificationBridge.showNotification(
                title = title,
                body = body,
                notificationId = notificationId,
                channel = channel,
                targetId = targetId,
            )
        } else {
            platformBridge.showNotification(
                title = title,
                body = body,
                notificationId = notificationId,
            )
        }
    }

    private fun planChangeTargetId(changes: List<PlanChange>): String? {
        val first = changes.firstOrNull() ?: return null
        val lessonJson = if (first.kind == ChangeKind.REMOVED) {
            first.beforeJson
        } else {
            first.afterJson ?: first.beforeJson
        }
        val lesson = lessonJson?.let { runCatching { changeJson.decodeFromString<Lesson>(it) }.getOrNull() }
            ?: return null
        return if (changes.size == 1 && first.kind != ChangeKind.REMOVED) {
            lesson.id
        } else {
            "date:${DateTimeFormatters.toLocalDate(lesson.startEpochMs)}"
        }
    }

    internal companion object {
        val changeJson = Json { ignoreUnknownKeys = true; isLenient = true }
        const val KEY_NOTIFIED_DEADLINES = "notified_deadline_ids"
        const val MAX_NOTIFIED_DEADLINES = 50
        const val DEADLINE_DEDUP_WINDOW_MS = 48L * 3_600_000L

        internal fun serializeNotifiedDeadlines(
            entries: Map<String, Long>,
            maxEntries: Int = MAX_NOTIFIED_DEADLINES,
        ): String = entries.entries
            .sortedByDescending { it.value }
            .take(maxEntries)
            .joinToString(";") { (id, ts) -> "$id@$ts" }
        const val NOTIF_ID_PLAN_CHANGES = 1001
        const val DAILY_PLAN_WINDOW_DAYS = 21
        const val NOTIF_ID_GRADES = 1002
        const val NOTIF_ID_TESTS = 1005
        /** `participant` discovery of brand-new tests runs at most this often. */
        const val CRSTESTS_DISCOVERY_INTERVAL_MS = 3L * 3_600_000L
        const val NOTIF_ID_DEADLINES = 1003
        const val NOTIF_ID_MAIL = 1004
    }
}

/**
 * Dependency container shared across Android and Desktop entry points.
 *
 * Security: uses a shared Ktor [HttpClient] with timeouts and zero HTTP logging so secrets
 * (Consumer Secret, OAuth tokens, Moodle tokens, passwords) are never logged.
 */
class AppContainer(
    driverFactory: DatabaseDriverFactory,
    val secretStore: SecretStore,
    val platformBridge: PlatformBridge,
    val fileSaver: FileSaver,
    val oauthCallbackProvider: OAuthCallbackProvider,
    private val onAfterSync: suspend () -> Unit = {},
    customHttpClient: HttpClient? = null,
    /** Called after the theme preset changes (Android: redraw the home-screen widget in the new colours). */
    private val onThemeChanged: () -> Unit = {},
    /** True when running on isolated fake data (no network calls, no background sync, no updater). */
    val isDemoMode: Boolean = false,
) : AutoCloseable {

    private val sqlDriver: SqlDriver = driverFactory.createDriver()
    val database: PolslHubDatabase = PolslHubDatabase(sqlDriver)
    private val ownsHttpClient: Boolean = customHttpClient == null
    val httpClient: HttpClient = customHttpClient
        ?: if (isDemoMode) createDemoHttpClient() else createDefaultHttpClient()

    val oauthClient: UsosOAuthClient = UsosOAuthClient(
        httpClient = httpClient,
        secretStore = secretStore,
    )
    val usosApiClient: UsosApiClient = UsosApiClient(
        httpClient = httpClient,
        oauthClient = oauthClient,
    )
    val usosRepository: UsosRepository = UsosRepository(
        database = database,
        apiClient = usosApiClient,
        oauthClient = oauthClient,
    )
    val moodleApiClient: MoodleApiClient = MoodleApiClient(
        httpClient = httpClient,
    )
    val moodleRepository: MoodleRepository = MoodleRepository(
        database = database,
        apiClient = moodleApiClient,
        secretStore = secretStore,
    )
    val outlookAuthClient: OutlookAuthClient = OutlookAuthClient(
        httpClient = httpClient,
        secretStore = secretStore,
    )
    val outlookGraphClient: OutlookGraphClient = OutlookGraphClient(
        httpClient = httpClient,
    )
    val outlookRepository: OutlookRepository = OutlookRepository(
        database = database,
        authClient = outlookAuthClient,
        graphClient = outlookGraphClient,
    )
    val notesSyncClient: NotesSyncClient = NotesSyncClient(
        httpClient = httpClient,
    )
    val notesRepository: NotesRepository = NotesRepository(
        database = database,
        secretStore = secretStore,
        syncClient = notesSyncClient,
    )

    val notificationHistory: NotificationHistoryStore = NotificationHistoryStore(database)

    private val _syncStatus = MutableStateFlow(loadSyncStatus(database))
    val syncStatus: StateFlow<SyncStatusSnapshot> = _syncStatus.asStateFlow()

    val syncCoordinator: SyncCoordinator = SyncCoordinator(
        database = database,
        usosRepository = usosRepository,
        moodleRepository = moodleRepository,
        oauthClient = oauthClient,
        platformBridge = platformBridge,
        outlookRepository = outlookRepository,
        notesRepository = notesRepository,
        onAfterSync = {
            onAfterSync()
            rescheduleLessonReminders()
        },
        notificationPreferences = { getNotificationPreferences() },
        notificationHistory = notificationHistory,
        onStatusUpdated = { _syncStatus.value = it },
    )

    private val backgroundSyncHandler: suspend (SyncTrigger) -> Unit = handler@{ trigger ->
        if (trigger == SyncTrigger.PERIODIC_DAILY) {
            val nowMs = Clock.System.now().toEpochMilliseconds()
            val lastAttempt = runCatching {
                database.settingQueries.selectSetting(KEY_LAST_LIGHT_ATTEMPT_AT).executeAsOneOrNull()
            }.getOrNull()?.toLongOrNull()
            // Quiet hours (00:00-06:00) and a recent attempt (also the 6 h backoff) make no network calls.
            if (!LightCheckSchedule.shouldRunNow(nowMs, lastAttempt, BackgroundSyncRegistry.throttleBackoffUntilMs)) {
                return@handler
            }
            runCatching { database.settingQueries.upsertSetting(KEY_LAST_LIGHT_ATTEMPT_AT, nowMs.toString()) }
        }
        syncCoordinator.syncAll(trigger)
    }

    private fun loadOrCreateDeviceJitterMs(): Long {
        val stored = runCatching {
            database.settingQueries.selectSetting(KEY_DEVICE_JITTER_MS).executeAsOneOrNull()
        }.getOrNull()?.toLongOrNull()
        if (stored != null && stored in 0 until LightCheckSchedule.MAX_JITTER_MINUTES * 60_000L) return stored
        val created = LightCheckSchedule.jitterFromRandom(kotlin.random.Random.nextLong(0, Long.MAX_VALUE))
        runCatching { database.settingQueries.upsertSetting(KEY_DEVICE_JITTER_MS, created.toString()) }
        return created
    }

    /** Called when USOS throttles us: light checks fall back to 6 h for the next 24 h. */
    private fun enterThrottleBackoff(statusCode: Int, detail: String?) {
        val nowMs = Clock.System.now().toEpochMilliseconds()
        if (LightCheckSchedule.isBackoffActive(nowMs, BackgroundSyncRegistry.throttleBackoffUntilMs)) return
        val until = LightCheckSchedule.backoffUntil(nowMs)
        BackgroundSyncRegistry.throttleBackoffUntilMs = until
        runCatching { database.settingQueries.upsertSetting(KEY_BACKOFF_UNTIL_MS, until.toString()) }
        println(
            "PolslHub: USOS throttling (HTTP $statusCode${detail?.let { ", $it" }.orEmpty()}), " +
                "light check every ${LightCheckSchedule.BACKOFF_INTERVAL_HOURS} h until $until",
        )
    }

    fun getThrottleBackoffUntilMs(): Long = BackgroundSyncRegistry.throttleBackoffUntilMs

    fun resetCrstestsBaseline() {
        runCatching {
            database.settingQueries.deleteSetting(KEY_CRSTESTS_BASELINE_DONE)
            database.settingQueries.deleteSetting(KEY_CRSTESTS_LAST_DISCOVERY_AT)
        }
    }

    init {
        migrateLegacyThemeIfNeeded()
        usosRepository.ensureDefaultPlan()
        if (!isDemoMode) {
            BackgroundSyncRegistry.deviceJitterMs = loadOrCreateDeviceJitterMs()
            BackgroundSyncRegistry.throttleBackoffUntilMs = runCatching {
                database.settingQueries.selectSetting(KEY_BACKOFF_UNTIL_MS).executeAsOneOrNull()
            }.getOrNull()?.toLongOrNull() ?: 0L
            usosApiClient.onThrottled = { status, detail -> enterThrottleBackoff(status, detail) }
            BackgroundSyncRegistry.onBackgroundSync = backgroundSyncHandler
        }
    }

    private fun migrateLegacyThemeIfNeeded() {
        runCatching {
            val existingMode = database.settingQueries.selectSetting(KEY_THEME_MODE).executeAsOneOrNull()
            if (!existingMode.isNullOrBlank()) return
            val legacyPreset = database.settingQueries.selectSetting(KEY_THEME_PRESET).executeAsOneOrNull()
            if (!legacyPreset.isNullOrBlank()) {
                val migrated = ThemePreference.migrateFromLegacyPreset(legacyPreset)
                database.settingQueries.upsertSetting(KEY_THEME_MODE, migrated.mode.dbValue)
                database.settingQueries.upsertSetting(KEY_THEME_ACCENT, migrated.accent.dbValue)
            }
        }
    }

    fun getThemePreference(): ThemePreference = loadThemePreference(database)

    fun setThemeMode(mode: ThemeMode) {
        database.settingQueries.upsertSetting(KEY_THEME_MODE, mode.dbValue)
        runCatching { onThemeChanged() }
    }

    fun setThemeAccent(accent: ThemeAccent) {
        database.settingQueries.upsertSetting(KEY_THEME_ACCENT, accent.dbValue)
        runCatching { onThemeChanged() }
    }

    fun getThemePreset(systemIsDark: Boolean = true): ThemePreset =
        getThemePreference().mode.resolvePreset(systemIsDark)

    fun setThemePreset(preset: ThemePreset) {
        val mode = if (preset == ThemePreset.LIGHT) ThemeMode.LIGHT else ThemeMode.DARK
        database.settingQueries.upsertSetting(KEY_THEME_MODE, mode.dbValue)
        database.settingQueries.upsertSetting(KEY_THEME_PRESET, preset.dbValue)
        runCatching { onThemeChanged() }
    }

    /** Last Plan view mode ("DAY" / "WEEK") the user picked, or null when never chosen. */
    fun getScheduleViewModeName(): String? = runCatching {
        database.settingQueries.selectSetting(KEY_SCHEDULE_VIEW_MODE).executeAsOneOrNull()
    }.getOrNull()

    fun setScheduleViewModeName(name: String) {
        runCatching { database.settingQueries.upsertSetting(KEY_SCHEDULE_VIEW_MODE, name) }
    }

    fun getNotificationPreferences(): NotificationPreferences = NotificationPreferences.parse(
        runCatching {
            database.settingQueries.selectSetting(KEY_NOTIFICATION_PREFS).executeAsOneOrNull()
        }.getOrNull(),
    )

    fun setNotificationPreferences(prefs: NotificationPreferences) {
        database.settingQueries.upsertSetting(KEY_NOTIFICATION_PREFS, prefs.serialize())
        rescheduleLessonReminders()
    }

    /**
     * Re-plans "class starts soon" reminders for the active plan's next 8 days. Called on start,
     * after every sync, and when the active plan or notification preferences change.
     */
    fun rescheduleLessonReminders() {
        if (isDemoMode) return
        val scheduler = platformBridge as? LessonReminderScheduler ?: return
        runCatching {
            val prefs = getNotificationPreferences()
            val plan = usosRepository.getActivePlan()
            if (prefs.lessonReminderMinutes <= 0 || plan == null) {
                scheduler.replaceLessonReminders(emptyList())
                return
            }
            val nowMs = DateTimeFormatters.nowMs()
            val lessons = usosRepository.getLessonsInRange(plan.id, nowMs, nowMs + 8L * 24 * 3_600_000L)
            val reminders = LessonReminderPlanner.plan(lessons, prefs.lessonReminderMinutes, nowMs)
                .filterNot { reminder ->
                    val hour = Instant.fromEpochMilliseconds(reminder.fireAtEpochMs)
                        .toLocalDateTime(DateTimeFormatters.WARSAW_TZ).hour
                    prefs.isQuietAt(hour)
                }
            scheduler.replaceLessonReminders(reminders)
        }
    }

    /** Platform self-updater, when the bridge provides one (null in tests, demo mode, or unsupported platforms). */
    val updateInstaller: UpdateInstaller? get() = if (isDemoMode) null else platformBridge as? UpdateInstaller

    val updateSettings: UpdateSettingsStore = object : UpdateSettingsStore {
        override fun get(key: String): String? = runCatching {
            database.settingQueries.selectSetting(key).executeAsOneOrNull()
        }.getOrNull()

        override fun put(key: String, value: String) {
            runCatching { database.settingQueries.upsertSetting(key, value) }
        }
    }

    /** Persists collapsed/expanded state of collapsible sections (grades, course modules) across restarts. */
    val sectionStateStore: pl.polslhub.ui.util.SectionStateStore = object : pl.polslhub.ui.util.SectionStateStore {
        override fun get(key: String): String? = runCatching {
            database.settingQueries.selectSetting("ui_sections_$key").executeAsOneOrNull()
        }.getOrNull()

        override fun put(key: String, value: String) {
            runCatching { database.settingQueries.upsertSetting("ui_sections_$key", value) }
        }
    }

    fun getCloseToTray(): Boolean = runCatching {
        database.settingQueries.selectSetting(KEY_CLOSE_TO_TRAY).executeAsOneOrNull()
    }.getOrNull()?.toBooleanStrictOrNull() ?: true

    fun getOverlayBlurEnabled(): Boolean = runCatching {
        database.settingQueries.selectSetting(KEY_OVERLAY_BLUR).executeAsOneOrNull()
    }.getOrNull()?.toBooleanStrictOrNull() ?: true

    fun getDevOptionsUnlocked(): Boolean = runCatching {
        database.settingQueries.selectSetting(KEY_DEV_OPTIONS).executeAsOneOrNull()
    }.getOrNull()?.toBooleanStrictOrNull() ?: false

    fun setDevOptionsUnlocked(unlocked: Boolean) {
        runCatching { database.settingQueries.upsertSetting(KEY_DEV_OPTIONS, unlocked.toString()) }
    }

    fun setOverlayBlurEnabled(enabled: Boolean) {
        runCatching { database.settingQueries.upsertSetting(KEY_OVERLAY_BLUR, enabled.toString()) }
    }

    fun setCloseToTray(enabled: Boolean) {
        database.settingQueries.upsertSetting(KEY_CLOSE_TO_TRAY, enabled.toString())
    }

    /** null = never decided (fresh install or install from before onboarding existed). */
    fun getOnboardingCompleted(): Boolean? = runCatching {
        database.settingQueries.selectSetting(KEY_ONBOARDING_COMPLETED).executeAsOneOrNull()
    }.getOrNull()?.toBooleanStrictOrNull()

    fun setOnboardingCompleted(completed: Boolean) {
        runCatching {
            database.settingQueries.upsertSetting(KEY_ONBOARDING_COMPLETED, completed.toString())
        }
    }

    fun getCrstestsScopeMissing(): Boolean = runCatching {
        database.settingQueries.selectSetting(KEY_CRSTESTS_SCOPE_MISSING).executeAsOneOrNull()
    }.getOrNull()?.toBooleanStrictOrNull() ?: false

    fun setCrstestsScopeMissing(missing: Boolean) {
        runCatching {
            database.settingQueries.upsertSetting(KEY_CRSTESTS_SCOPE_MISSING, missing.toString())
        }
    }

    fun getSyncStatus(): SyncStatusSnapshot = loadSyncStatus(database).also { _syncStatus.value = it }

    fun getSyncIntervalDays(): Int {
        val raw = runCatching {
            database.settingQueries.selectSetting(KEY_SYNC_INTERVAL_DAYS).executeAsOneOrNull()
        }.getOrNull()
        return raw?.toIntOrNull()?.takeIf { it in ALLOWED_SYNC_INTERVAL_DAYS } ?: DEFAULT_SYNC_INTERVAL_DAYS
    }

    fun setSyncIntervalDays(days: Int) {
        val safeDays = if (days in ALLOWED_SYNC_INTERVAL_DAYS) days else DEFAULT_SYNC_INTERVAL_DAYS
        database.settingQueries.upsertSetting(KEY_SYNC_INTERVAL_DAYS, safeDays.toString())
        if (!isDemoMode) {
            platformBridge.scheduleBackgroundSync(safeDays * 24L)
        }
    }

    fun scheduleConfiguredBackgroundSync() {
        if (isDemoMode) return
        val days = getSyncIntervalDays()
        platformBridge.scheduleBackgroundSync(days * 24L)
        rescheduleLessonReminders()
    }

    fun createViewModel(): PolslHubViewModel = PolslHubViewModel(
        container = this,
    )

    override fun close() {
        if (BackgroundSyncRegistry.onBackgroundSync === backgroundSyncHandler) {
            BackgroundSyncRegistry.onBackgroundSync = null
        }
        if (ownsHttpClient) {
            httpClient.close()
        }
        runCatching { sqlDriver.close() }
    }

    companion object {
        const val KEY_THEME_PRESET = "theme_preset"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_THEME_ACCENT = "theme_accent"

        fun loadThemePreference(database: PolslHubDatabase): ThemePreference {
            val mode = runCatching {
                database.settingQueries.selectSetting(KEY_THEME_MODE).executeAsOneOrNull()
            }.getOrNull()
            val accent = runCatching {
                database.settingQueries.selectSetting(KEY_THEME_ACCENT).executeAsOneOrNull()
            }.getOrNull()
            val legacy = if (mode.isNullOrBlank()) {
                runCatching {
                    database.settingQueries.selectSetting(KEY_THEME_PRESET).executeAsOneOrNull()
                }.getOrNull()
            } else {
                null
            }
            return ThemePreference.resolve(mode, accent, legacy)
        }
        const val KEY_SCHEDULE_VIEW_MODE = "schedule_view_mode"
        const val KEY_SYNC_INTERVAL_DAYS = "sync_interval_days"
        const val KEY_NOTIFICATION_PREFS = "notification_prefs"
        const val KEY_CLOSE_TO_TRAY = "close_to_tray"
        const val KEY_OVERLAY_BLUR = "overlay_blur"
        const val KEY_DEV_OPTIONS = "dev_options_unlocked"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_CRSTESTS_SCOPE_MISSING = "crstests_scope_missing"
        const val KEY_LAST_LIGHT_SYNC_AT = "last_light_sync_at"
        const val KEY_LAST_LIGHT_ATTEMPT_AT = "last_light_attempt_at"
        const val KEY_DEVICE_JITTER_MS = "light_check_jitter_ms"
        const val KEY_BACKOFF_UNTIL_MS = "usos_backoff_until_ms"
        const val KEY_CRSTESTS_BASELINE_DONE = "crstests_baseline_done"
        const val KEY_CRSTESTS_LAST_DISCOVERY_AT = "crstests_last_discovery_at"
        const val KEY_LAST_FULL_SYNC_AT = "last_full_sync_at"
        const val KEY_LAST_BG_SYNC_FAILED = "last_bg_sync_failed"
        const val DEFAULT_SYNC_INTERVAL_DAYS = 7
        val ALLOWED_SYNC_INTERVAL_DAYS: List<Int> = listOf(1, 3, 7, 14)

        internal fun loadSyncStatus(database: PolslHubDatabase): SyncStatusSnapshot {
            val light = runCatching {
                database.settingQueries.selectSetting(KEY_LAST_LIGHT_SYNC_AT).executeAsOneOrNull()
            }.getOrNull()?.toLongOrNull()
            val full = runCatching {
                database.settingQueries.selectSetting(KEY_LAST_FULL_SYNC_AT).executeAsOneOrNull()
            }.getOrNull()?.toLongOrNull()
            val failed = runCatching {
                database.settingQueries.selectSetting(KEY_LAST_BG_SYNC_FAILED).executeAsOneOrNull()
            }.getOrNull()?.toBooleanStrictOrNull() ?: false
            return SyncStatusSnapshot(
                lastLightSyncAtEpochMs = light,
                lastFullSyncAtEpochMs = full,
                lastBackgroundSyncFailed = failed,
            )
        }

        fun createDefaultHttpClient(): HttpClient = createPolslHttpClient()
    }
}
