package pl.polslhub.demo

import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.apache.pdfbox.Loader
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.mail.OutlookAuthClient
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.NotificationHistoryStore
import pl.polslhub.moodle.MoodleRepository
import pl.polslhub.platform.BackgroundSyncRegistry
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.NotificationBridge
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.OutlookWebViewSession
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SyncTrigger
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private data class RecordedNotification(
    val id: Int,
    val title: String,
    val body: String,
    val channel: NotificationChannelKind,
    val targetId: String?,
)

private class NoOpPlatformBridge : PlatformBridge, FileSaver, NotificationBridge {
    var scheduledSyncCount = 0
    val recordedNotifications = mutableListOf<RecordedNotification>()
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
    ) {
        showNotification(title, body, notificationId, channel, null)
    }

    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
        targetId: String?,
    ) {
        recordedNotifications += RecordedNotification(notificationId, title, body, channel, targetId)
    }

    override fun scheduleBackgroundSync(intervalHours: Long) { scheduledSyncCount++ }
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class NoOpOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

class DemoDataTest {

    @Test
    fun desktopFlagGatingRejectsPackagedAndUnsetRuns() {
        // Unset flags -> disabled
        assertFalse(DemoModeFlags.isDesktopDemoEnabled(envValue = null, propertyValue = null, jpackageAppPath = null))
        assertFalse(DemoModeFlags.isDesktopDemoEnabled(envValue = "0", propertyValue = "", jpackageAppPath = null))
        assertFalse(DemoModeFlags.isDesktopDemoEnabled(envValue = "true", propertyValue = null, jpackageAppPath = null))

        // Dev runs with env var or Gradle/JVM property -> enabled
        assertTrue(DemoModeFlags.isDesktopDemoEnabled(envValue = "1", propertyValue = null, jpackageAppPath = null))
        assertTrue(DemoModeFlags.isDesktopDemoEnabled(envValue = null, propertyValue = "1", jpackageAppPath = null))
        assertTrue(DemoModeFlags.isDesktopDemoEnabled(envValue = "1", propertyValue = "1", jpackageAppPath = null))

        // Packaged desktop builds -> ALWAYS disabled even if flags are set
        assertFalse(
            DemoModeFlags.isDesktopDemoEnabled(
                envValue = "1",
                propertyValue = "1",
                jpackageAppPath = "C:\\Program Files\\PolslHub\\PolslHub.exe",
            ),
        )
        assertFalse(
            DemoModeFlags.isDesktopDemoEnabled(
                envValue = "1",
                propertyValue = null,
                jpackageAppPath = "/opt/polslhub/bin/PolslHub",
            ),
        )
    }

    @Test
    fun seedDemoDatabaseCoversEveryScreenForFixedDate() = runBlocking {
        // Fixed Wednesday in December 2026
        val fixedDate = LocalDate(2026, 12, 16)
        val nowMs = fixedDate.atTime(11, 30, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()
        val monday = DateTimeFormatters.weekMonday(fixedDate)

        val secretStore = InMemorySecretStore()
        DemoDataSeeder.seedCredentials(secretStore, nowMs)
        val baseBridge = NoOpPlatformBridge()
        val demoBridge = DemoPlatformBridge(baseBridge)
        val demoHttp = createDemoHttpClient()

        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = demoBridge,
            fileSaver = demoBridge,
            oauthCallbackProvider = NoOpOAuthCallbackProvider(),
            customHttpClient = demoHttp,
            isDemoMode = true,
        )

        try {
            DemoDataSeeder.seedDatabase(container.database, nowMs)
            container.notificationHistory.reload()
            container.scheduleConfiguredBackgroundSync()
            assertEquals(0, baseBridge.scheduledSyncCount, "Demo mode must never schedule background sync")
            assertEquals(null, container.updateInstaller, "Demo mode must disable self-updater")

            // Profile & settings
            assertEquals(
                DemoDataSeeder.DEMO_USER_NAME,
                container.database.settingQueries.selectSetting(PolslHubViewModel.KEY_USOS_USER_NAME).executeAsOneOrNull(),
            )
            assertEquals("true", container.database.settingQueries.selectSetting(AppContainer.KEY_ONBOARDING_COMPLETED).executeAsOneOrNull())
            assertNotNull(secretStore.get(UsosOAuthClient.KEY_ACCESS_TOKEN))
            assertNotNull(secretStore.get(MoodleRepository.tokenKey(DemoDataSeeder.DEMO_INSTANCE_RAU)))
            assertEquals(DemoDataSeeder.DEMO_EMAIL, secretStore.get(OutlookAuthClient.KEY_ACCOUNT_EMAIL))

            // Plans & timetable
            val plans = container.usosRepository.getAllPlans()
            assertTrue(plans.size >= 3, "Expected multiple plans")
            val activePlan = container.usosRepository.getActivePlan()
            assertNotNull(activePlan)

            val allLessons = container.usosRepository.getLessonsForPlan(activePlan.id)
            assertTrue(allLessons.isNotEmpty(), "Expected timetable lessons")

            val currentWeekDates = (0..6).map { monday.plus(it, DateTimeUnit.DAY) }
            val byDay = currentWeekDates.associateWith { day ->
                allLessons.filter { DateTimeFormatters.toLocalDate(it.startEpochMs) == day }
            }
            for (day in currentWeekDates.take(5)) {
                assertTrue(byDay[day].orEmpty().isNotEmpty(), "Expected lessons on weekday $day")
            }
            val saturday = currentWeekDates.first { it.dayOfWeek == DayOfWeek.SATURDAY }
            val sunday = currentWeekDates.first { it.dayOfWeek == DayOfWeek.SUNDAY }
            assertTrue(byDay[saturday].orEmpty().isEmpty(), "Saturday should be empty")
            assertTrue(byDay[sunday].orEmpty().isEmpty(), "Sunday should be empty")

            // Overlap check in current week
            val hasOverlap = currentWeekDates.take(5).any { day ->
                val sorted = byDay[day].orEmpty().sortedBy { it.startEpochMs }
                sorted.zipWithNext().any { (a, b) -> b.startEpochMs < a.endEpochMs }
            }
            assertTrue(hasOverlap, "Expected at least one overlapping lesson pair in current week")

            // Cancelled class check
            assertTrue(
                allLessons.any { it.courseName.contains("ODWOŁANE", ignoreCase = true) },
                "Expected a cancelled class entry",
            )

            // Multiple weeks around today
            val distinctWeeks = allLessons.map { DateTimeFormatters.weekMonday(DateTimeFormatters.toLocalDate(it.startEpochMs)) }.toSet()
            assertTrue(distinctWeeks.size >= 5, "Expected several weeks around today, got ${distinctWeeks.size}")

            // Changes & notifications
            val changes = container.usosRepository.getAllChanges()
            assertTrue(changes.isNotEmpty(), "Expected plan changes")
            assertTrue(changes.any { !it.seen }, "Expected unseen plan changes")
            assertTrue(changes.any { it.kind == ChangeKind.REMOVED }, "Expected a removed/cancelled change")

            val history = container.notificationHistory.entries.value
            assertTrue(history.size >= 5, "Expected notification history items")
            assertTrue(history.any { !it.seen }, "Expected unseen notifications")

            // USOS Grades (multiple terms, 2.0 retake, new grade, dynamic academic year)
            val grades = container.usosRepository.getAllGrades()
            assertTrue(grades.map { it.termId }.toSet().size >= 2, "Expected multiple terms")
            assertTrue(grades.any { it.termId == "2026/27-Z" }, "Expected current term relative to 2026-12-16")
            assertFalse(grades.any { it.termId.startsWith("2024/25") }, "Terms must be anchored to seed date")
            assertTrue(grades.any { it.valueSymbol == "2.0" }, "Expected a 2.0 grade")
            assertTrue(grades.any { (it.examSessionNumber ?: 0) >= 2 }, "Expected a retake session grade")
            assertTrue(grades.any { it.isNew }, "Expected at least one unseen grade")

            // Sprawdziany (crstests)
            val testNodes = container.usosRepository.getAllTestNodes()
            assertTrue(testNodes.any { it.nodeType == "root" })
            assertTrue(testNodes.any { it.nodeType == "folder" })
            assertTrue(testNodes.any { it.nodeType == "task" && it.points != null })

            // Moodle courses, modules (PDF), assignments (overdue/today/+2d/next week/submitted), grades
            val instances = container.moodleRepository.getInstances()
            assertTrue(instances.size >= 2, "Expected multiple Moodle instances")
            val courses = container.moodleRepository.getCourses()
            assertTrue(courses.size >= 4, "Expected multiple Moodle courses")
            val firstCourse = courses.first()
            val modules = container.moodleRepository.getCourseModules(firstCourse.instanceId, firstCourse.courseId)
            assertTrue(modules.any { it.fileName?.endsWith(".pdf") == true }, "Expected downloadable PDF module")

            val assignments = container.moodleRepository.getAllAssignments()
            assertTrue(assignments.any { !it.submitted && it.dueEpochMs < nowMs }, "Expected overdue assignment")
            assertTrue(assignments.any { !it.submitted && DateTimeFormatters.toLocalDate(it.dueEpochMs) == fixedDate }, "Expected assignment due today")
            assertTrue(assignments.any { !it.submitted && DateTimeFormatters.toLocalDate(it.dueEpochMs) == fixedDate.plus(2, DateTimeUnit.DAY) }, "Expected assignment due in 2 days")
            assertTrue(assignments.any { !it.submitted && it.dueEpochMs > nowMs + 5 * 86_400_000L }, "Expected assignment due next week")
            assertTrue(assignments.any { it.submitted }, "Expected submitted assignment")

            val moodleGrades = container.moodleRepository.getGrades()
            assertTrue(moodleGrades.isNotEmpty(), "Expected Moodle grades")

            // Mail (~15 messages, read/unread, attachments, thread)
            val messages = container.outlookRepository.getInboxMessages()
            assertEquals(15, messages.size, "Expected 15 inbox messages")
            assertTrue(messages.any { !it.isRead } && messages.any { it.isRead }, "Expected mix of read/unread mail")
            assertTrue(messages.any { it.hasAttachments }, "Expected mail with attachments")
            assertTrue(messages.all { !it.bodyText.isNullOrBlank() }, "Expected offline bodyText for all demo mail")

            // Notes
            val notes = container.notesRepository.getActiveNotes()
            assertTrue(notes.size >= 4, "Expected demo notes")
            assertTrue(notes.any { !it.courseId.isNullOrBlank() }, "Expected notes linked to courses")
        } finally {
            container.close()
            demoHttp.close()
        }
    }

    @Test
    fun demoOfflineHttpClientServesValidPdfWithoutNetwork() = runBlocking {
        val client = createDemoHttpClient()
        try {
            val bytes = client.get("https://platforma.polsl.pl/rau/webservice/pluginfile.php/1001/mod_resource/content/1/sylabus.pdf")
                .readRawBytes()
            val header = bytes.copyOfRange(0, 8).decodeToString()
            assertTrue(header.startsWith("%PDF-1.4"), "Expected valid PDF header, got: $header")
            assertTrue(bytes.decodeToString().contains("%%EOF"), "Expected PDF EOF trailer")
            // Parse with PDFBox to confirm strict validity
            Loader.loadPDF(bytes).use { doc ->
                assertEquals(1, doc.numberOfPages)
            }
        } finally {
            client.close()
        }
    }

    @Test
    fun demoIsolationProtectsRealStateAndSimulatesDeepLinkNotifications() = runBlocking {
        val prevProp = System.getProperty("POLSLHUB_DEMO")
        val prevClearHook = OutlookWebViewSession.onClearSession
        val prevBgSync = BackgroundSyncRegistry.onBackgroundSync
        val prevDemoActive = DemoModeSession.isDemoActive

        var webViewClearCalls = 0
        var bgSyncCalls = 0
        OutlookWebViewSession.onClearSession = { webViewClearCalls++ }

        val realSecrets = InMemorySecretStore(
            mapOf(UsosOAuthClient.KEY_ACCESS_TOKEN to "real-usos-token"),
        )
        val realBridge = NoOpPlatformBridge()
        val realContainer = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = realSecrets,
            platformBridge = realBridge,
            fileSaver = realBridge,
            oauthCallbackProvider = NoOpOAuthCallbackProvider(),
            customHttpClient = createDemoHttpClient(),
            isDemoMode = false,
        )
        realContainer.database.settingQueries.upsertSetting(PolslHubViewModel.KEY_USOS_USER_NAME, "Anna Real")
        realContainer.notificationHistory.record(
            channel = NotificationChannelKind.GRADES,
            title = "Real grade",
            body = "5.0",
            timestampMs = 1_700_000_000_000L,
            target = "grades",
        )
        BackgroundSyncRegistry.onBackgroundSync = { bgSyncCalls++ }

        System.setProperty("POLSLHUB_DEMO", "1")
        DemoModeSession.isDemoActive = true
        val demoBridge = DemoPlatformBridge(realBridge)
        val demoSecrets = InMemorySecretStore()
        DemoDataSeeder.seedCredentials(demoSecrets)
        // Omit customHttpClient so AppContainer creates & owns DemoOfflineHttpEngine itself.
        val demoContainer = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = demoSecrets,
            platformBridge = demoBridge,
            fileSaver = demoBridge,
            oauthCallbackProvider = NoOpOAuthCallbackProvider(),
            isDemoMode = true,
        )
        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var demoVm: PolslHubViewModel? = null
        try {
            DemoDataSeeder.seedDatabase(demoContainer.database)
            demoContainer.notificationHistory.reload()
            demoVm = PolslHubViewModel(container = demoContainer, externalScope = vmScope)
            val vm = demoVm

            withTimeout(5_000L) {
                vm.uiState.first {
                    it.activePlanLessons.isNotEmpty() &&
                        it.moodleAssignments.isNotEmpty() &&
                        it.mailMessages.size == 15
                }
            }

            // Background sync must be suppressed while demo mode is active.
            BackgroundSyncRegistry.triggerSync(SyncTrigger.PERIODIC_DAILY)
            assertEquals(0, bgSyncCalls, "Background sync must not fire while demo mode is active")

            // Simulated notifications carry concrete demo item IDs and resolve via openNotificationTarget.
            repeat(DemoDataSeeder.simulatedNotifications.size) {
                vm.simulateDemoNotification()
            }
            assertEquals(DemoDataSeeder.simulatedNotifications.size, realBridge.recordedNotifications.size)
            val planNotif = realBridge.recordedNotifications.first { it.channel == NotificationChannelKind.PLAN_CHANGES }
            assertEquals("demo-lesson-cur-so-l", planNotif.targetId)
            vm.openNotificationTarget(AppDestination.TIMETABLE, planNotif.targetId)
            assertEquals("demo-lesson-cur-so-l", vm.uiState.value.inspectedLesson?.id)

            val deadlineNotif = realBridge.recordedNotifications.first { it.channel == NotificationChannelKind.DEADLINES }
            assertEquals("a-2days", deadlineNotif.targetId)
            vm.openNotificationTarget(AppDestination.DEADLINES, deadlineNotif.targetId)
            assertEquals("a-2days", vm.uiState.value.inspectedAssignment?.id)

            val mailNotif = realBridge.recordedNotifications.first { it.channel == NotificationChannelKind.MAIL }
            assertEquals("m-04", mailNotif.targetId)
            vm.openNotificationTarget(AppDestination.MAIL, mailNotif.targetId)
            assertEquals("m-04", vm.uiState.value.selectedMailMessage?.id)

            // Logging out of Outlook in demo mode must NEVER clear real WebView cookies/session.
            vm.logoutOutlook()
            withTimeout(2_000L) { vm.uiState.first { !it.isOutlookLoggedIn } }
            assertEquals(0, webViewClearCalls, "Demo logout must not clear real Outlook WebView session")
        } finally {
            demoVm?.close()
            vmScope.cancel()
            demoContainer.close()
            DemoModeSession.isDemoActive = false

            // Real state must be completely untouched after leaving demo mode.
            assertEquals("real-usos-token", realSecrets.get(UsosOAuthClient.KEY_ACCESS_TOKEN))
            assertEquals(
                "Anna Real",
                realContainer.database.settingQueries.selectSetting(PolslHubViewModel.KEY_USOS_USER_NAME).executeAsOneOrNull(),
            )
            assertEquals(1, realContainer.notificationHistory.entries.value.size)
            assertEquals("Real grade", realContainer.notificationHistory.entries.value.first().title)

            // Background sync resumes once demo mode is exited.
            BackgroundSyncRegistry.triggerSync(SyncTrigger.PERIODIC_DAILY)
            assertEquals(1, bgSyncCalls, "Background sync should resume after exiting demo mode")

            realContainer.close()
            DemoModeSession.isDemoActive = prevDemoActive
            OutlookWebViewSession.onClearSession = prevClearHook
            BackgroundSyncRegistry.onBackgroundSync = prevBgSync
            if (prevProp == null) {
                System.clearProperty("POLSLHUB_DEMO")
            } else {
                System.setProperty("POLSLHUB_DEMO", prevProp)
            }
        }
    }
}
