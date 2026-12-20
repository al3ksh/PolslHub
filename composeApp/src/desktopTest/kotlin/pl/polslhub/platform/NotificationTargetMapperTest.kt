package pl.polslhub.platform

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.MoodleAssignmentSource
import pl.polslhub.model.PlanKind
import pl.polslhub.ui.GradesTab
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.util.DateTimeFormatters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class NtSecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) { map[key] = value }
    override suspend fun delete(key: String) { map.remove(key) }
    override suspend fun clearAll() { map.clear() }
}

private class NtPlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class NtOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationTargetMapperTest {

    @Test
    fun mapsChannelsAndExtrasToDestinationsAndSubTargets() {
        assertEquals(
            NotificationNavTarget(AppDestination.TIMETABLE, "lesson-1", NotificationChannelKind.LESSONS),
            NotificationTargetMapper.targetForNotification(NotificationChannelKind.LESSONS, "lesson-1"),
        )
        assertEquals(
            NotificationNavTarget(AppDestination.TIMETABLE, "date:2026-12-22", NotificationChannelKind.PLAN_CHANGES),
            NotificationTargetMapper.targetForNotification(NotificationChannelKind.PLAN_CHANGES, "date:2026-12-22"),
        )
        assertEquals(
            NotificationNavTarget(AppDestination.GRADES, "usos", NotificationChannelKind.GRADES),
            NotificationTargetMapper.targetForNotification(NotificationChannelKind.GRADES, null),
        )
        assertEquals(
            NotificationNavTarget(AppDestination.GRADES, "tests", NotificationChannelKind.TESTS),
            NotificationTargetMapper.targetForNotification(NotificationChannelKind.TESTS, "grades"),
        )
        assertEquals(
            NotificationNavTarget(AppDestination.DEADLINES, "moodle1:assign:42", NotificationChannelKind.DEADLINES),
            NotificationTargetMapper.targetForNotification(NotificationChannelKind.DEADLINES, "moodle1:assign:42"),
        )
        assertEquals(
            NotificationNavTarget(AppDestination.MAIL, "msg-99", NotificationChannelKind.MAIL),
            NotificationTargetMapper.targetForNotification(NotificationChannelKind.MAIL, "msg-99"),
        )
    }

    @Test
    fun fromExtrasResolvesChannelFallbackCaseInsensitivityAndRejectsMissing() {
        assertNull(NotificationTargetMapper.fromExtras(null, null, null))
        assertNull(NotificationTargetMapper.fromExtras("", "  ", "id-1"))
        assertNull(NotificationTargetMapper.fromExtras("UNKNOWN_SCREEN", "UNKNOWN_CHANNEL", null))

        // Channel alone resolves destination when destination extra is omitted
        assertEquals(
            NotificationNavTarget(AppDestination.DEADLINES, "assign-7", NotificationChannelKind.DEADLINES),
            NotificationTargetMapper.fromExtras(null, "deadlines", " assign-7 "),
        )

        // Destination alone works for direct screen links like CHANGES or COURSES
        assertEquals(
            NotificationNavTarget(AppDestination.CHANGES, null, null),
            NotificationTargetMapper.fromExtras("changes", null, "   "),
        )
        assertEquals(
            NotificationNavTarget(AppDestination.COURSES, "rau:12", null),
            NotificationTargetMapper.fromExtras("COURSES", null, "rau:12"),
        )

        // Widget tap parses destination + date without marking unseen notifications seen
        assertEquals(
            NotificationNavTarget(AppDestination.TIMETABLE, "date:2026-12-21", null, markSeen = false),
            NotificationTargetMapper.fromExtras("TIMETABLE", null, "date:2026-12-21", markSeen = false),
        )
    }

    @Test
    fun formatEmptyDayDateLinePlacesRelativeDayInDateLine() {
        val today = LocalDate(2026, 12, 20)
        assertEquals("dziś · niedziela, 20 grudnia", DateTimeFormatters.formatEmptyDayDateLine(today, today))
        assertEquals(
            "jutro · poniedziałek, 21 grudnia",
            DateTimeFormatters.formatEmptyDayDateLine(LocalDate(2026, 12, 21), today),
        )
        assertEquals(
            "wczoraj · sobota, 19 grudnia",
            DateTimeFormatters.formatEmptyDayDateLine(LocalDate(2026, 12, 19), today),
        )
        assertEquals(
            "piątek, 18 grudnia",
            DateTimeFormatters.formatEmptyDayDateLine(LocalDate(2026, 12, 18), today),
        )
    }

    @Test
    fun requestCodesAreUniqueAndAvoidWidgetCodes() {
        val codes = listOf(
            NotificationTargetMapper.requestCodeFor(1001, NotificationChannelKind.PLAN_CHANGES, null),
            NotificationTargetMapper.requestCodeFor(1002, NotificationChannelKind.GRADES, "usos"),
            NotificationTargetMapper.requestCodeFor(1005, NotificationChannelKind.TESTS, "tests"),
            NotificationTargetMapper.requestCodeFor(1003, NotificationChannelKind.DEADLINES, "a1"),
            NotificationTargetMapper.requestCodeFor(1003, NotificationChannelKind.DEADLINES, "a2"),
            NotificationTargetMapper.requestCodeFor(20_000, NotificationChannelKind.LESSONS, "l1"),
            NotificationTargetMapper.requestCodeFor(20_001, NotificationChannelKind.LESSONS, "l2"),
        )
        assertEquals(codes.size, codes.toSet().size)
        assertNotEquals(
            NotificationTargetMapper.requestCodeFor(1004, NotificationChannelKind.MAIL, "m1"),
            NotificationTargetMapper.requestCodeFor(1004, NotificationChannelKind.MAIL, "m2"),
        )
        codes.forEach { code -> assertTrue(code !in 0..10) }
    }

    @Test
    fun viewModelRoutesTargetsToTabsItemsDatesAndMarksRelatedNotificationsSeen() = runBlocking {
        val http = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = NtSecretStore(),
            platformBridge = NtPlatformBridge(),
            fileSaver = NtPlatformBridge(),
            oauthCallbackProvider = NtOAuthCallbackProvider(),
            customHttpClient = http,
        )
        val nowMs = 1_797_850_000_000L
        val targetDayStartMs = 1_798_020_000_000L // different day from nowMs
        val expectedLessonDate = DateTimeFormatters.toLocalDate(targetDayStartMs)
        val db = container.database

        try {
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = nowMs,
            )
            db.planQueries.upsertLesson(
                id = "lesson-target",
                plan_id = "me",
                course_id = "c1",
                course_name = "Algorytmy",
                class_type = "lab",
                group_no = 1L,
                start_epoch_ms = targetDayStartMs,
                end_epoch_ms = targetDayStartMs + 5_400_000L,
                room = "4001",
                building = "AEiI",
                lecturers = "dr Nowak",
                unit_id = null,
                fetched_at = nowMs,
            )
            db.planQueries.insertPlanChange(
                plan_id = "me",
                kind = ChangeKind.MOVED.dbValue,
                summary = "Algorytmy: przeniesiono",
                before_json = null,
                after_json = null,
                detected_at = nowMs,
                seen = 0L,
            )
            db.moodleQueries.upsertMoodleInstance(
                id = "rau",
                slug = "rau",
                display_name = "RAU",
                base_url = "https://platforma.polsl.pl/rau",
                user_id = 1L,
                full_name = "Jan",
                username = "jan",
                last_synced_at = nowMs,
            )
            db.moodleQueries.upsertMoodleAssignment(
                id = "rau:assign:77",
                instance_id = "rau",
                course_id = 10L,
                course_name = "Bazy Danych",
                assignment_id = 77L,
                name = "Projekt ER",
                description = null,
                due_epoch_ms = nowMs + 3_600_000L,
                cutoff_epoch_ms = null,
                submitted = 0L,
                url = null,
                source = MoodleAssignmentSource.ASSIGN.dbValue,
                fetched_at = nowMs,
            )
            db.mailQueries.upsertMailMessage(
                id = "mail-55",
                folder = "inbox",
                subject = "Konsultacje",
                sender_name = "Sekretariat",
                sender_email = "sekretariat@polsl.pl",
                preview = "Zapraszamy",
                body_text = "Zapraszamy",
                received_epoch_ms = nowMs,
                is_read = 0L,
                has_attachments = 0L,
                web_link = null,
                importance = "normal",
                fetched_at = nowMs,
            )

            container.notificationHistory.record(
                channel = NotificationChannelKind.DEADLINES,
                title = "Termin",
                body = "Projekt ER",
                timestampMs = nowMs,
                target = "deadlines",
            )
            container.notificationHistory.record(
                channel = NotificationChannelKind.TESTS,
                title = "Sprawdzian",
                body = "Nowy wynik",
                timestampMs = nowMs,
                target = "grades",
            )
            container.notificationHistory.record(
                channel = NotificationChannelKind.PLAN_CHANGES,
                title = "Zmiana w planie",
                body = "Przeniesiono",
                timestampMs = nowMs,
                target = "timetable",
            )
            container.notificationHistory.record(
                channel = NotificationChannelKind.MAIL,
                title = "Mail",
                body = "Konsultacje",
                timestampMs = nowMs,
                target = "mail",
            )

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(container = container, clockMillis = { nowMs }, externalScope = vmScope)
            try {
                withTimeout(5_000L) {
                    vm.uiState.first {
                        it.activePlanLessons.isNotEmpty() &&
                            it.moodleAssignments.isNotEmpty() &&
                            it.mailMessages.isNotEmpty()
                    }
                }

                // 1. Deadlines notification opens DEADLINES + inspects the assignment + marks DEADLINES seen
                vm.openNotificationTarget(AppDestination.DEADLINES, "rau:assign:77", NotificationChannelKind.DEADLINES)
                assertEquals(AppDestination.DEADLINES, vm.uiState.value.currentDestination)
                assertEquals("rau:assign:77", vm.uiState.value.inspectedAssignment?.id)
                assertTrue(
                    container.notificationHistory.entries.value
                        .first { it.channel == NotificationChannelKind.DEADLINES.name }.seen,
                )
                assertEquals(3, vm.uiState.value.unseenNotificationsCount)

                // 2. Crstests notification opens GRADES on GradesTab.TESTS and clears stale assignment sheet
                vm.openNotificationTarget(AppDestination.GRADES, "tests", NotificationChannelKind.TESTS)
                assertEquals(AppDestination.GRADES, vm.uiState.value.currentDestination)
                assertEquals(GradesTab.TESTS, vm.uiState.value.gradesTab)
                assertNull(vm.uiState.value.inspectedAssignment)
                assertTrue(
                    container.notificationHistory.entries.value
                        .first { it.channel == NotificationChannelKind.TESTS.name }.seen,
                )

                // 3. USOS grades notification switches back to GradesTab.USOS
                vm.openNotificationTarget(AppDestination.GRADES, "usos", NotificationChannelKind.GRADES)
                assertEquals(GradesTab.USOS, vm.uiState.value.gradesTab)

                // 4. Widget tap switches to TIMETABLE + target date without marking unseen plan changes seen
                val widgetDate = LocalDate(2026, 12, 23)
                vm.openNotificationTarget(
                    destination = AppDestination.TIMETABLE,
                    itemId = "date:$widgetDate",
                    channel = null,
                    markSeen = false,
                )
                assertEquals(AppDestination.TIMETABLE, vm.uiState.value.currentDestination)
                assertEquals(widgetDate, vm.uiState.value.selectedDate)
                assertNull(vm.uiState.value.inspectedLesson)
                assertEquals(1, vm.uiState.value.unseenChangesCount)
                assertTrue(
                    !container.notificationHistory.entries.value
                        .first { it.channel == NotificationChannelKind.PLAN_CHANGES.name }.seen,
                )

                // 5. Lesson reminder opens TIMETABLE on that lesson's date and inspects the lesson
                vm.openNotificationTarget(AppDestination.TIMETABLE, "lesson-target", NotificationChannelKind.LESSONS)
                assertEquals(AppDestination.TIMETABLE, vm.uiState.value.currentDestination)
                assertEquals(expectedLessonDate, vm.uiState.value.selectedDate)
                assertEquals("lesson-target", vm.uiState.value.inspectedLesson?.id)

                // 6. Switching to Mail clears stale inspectedLesson and selects the message
                vm.openNotificationTarget(AppDestination.MAIL, "mail-55", NotificationChannelKind.MAIL)
                assertEquals(AppDestination.MAIL, vm.uiState.value.currentDestination)
                assertNull(vm.uiState.value.inspectedLesson)
                assertNotNull(vm.uiState.value.selectedMailMessage)
                assertEquals("mail-55", vm.uiState.value.selectedMailMessage?.id)

                // 7. Plan change date target selects the day, clears inspected lesson, marks plan changes seen
                val dateTarget = LocalDate(2026, 12, 24)
                vm.openNotificationTarget(AppDestination.TIMETABLE, "date:$dateTarget", NotificationChannelKind.PLAN_CHANGES)
                assertEquals(dateTarget, vm.uiState.value.selectedDate)
                assertNull(vm.uiState.value.inspectedLesson)
                assertEquals(0, container.usosRepository.getAllChanges().count { !it.seen })
                withTimeout(2_000L) {
                    vm.uiState.first { it.unseenChangesCount == 0 }
                }
                assertEquals(0, vm.uiState.value.unseenNotificationsCount)
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            container.close()
        }
    }

    @Test
    fun coldStartPlanChangeNotificationMarksUnseenChangesSeenBeforeFlowEmits() = runBlocking {
        val http = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = NtSecretStore(),
            platformBridge = NtPlatformBridge(),
            fileSaver = NtPlatformBridge(),
            oauthCallbackProvider = NtOAuthCallbackProvider(),
            customHttpClient = http,
        )
        val nowMs = 1_797_850_000_000L
        val db = container.database
        try {
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = nowMs,
            )
            db.planQueries.insertPlanChange(
                plan_id = "me",
                kind = ChangeKind.MOVED.dbValue,
                summary = "Fizyka: przeniesiono",
                before_json = null,
                after_json = null,
                detected_at = nowMs,
                seen = 0L,
            )
            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val vm = PolslHubViewModel(container = container, clockMillis = { nowMs }, externalScope = vmScope)
            try {
                // Invoke immediately on cold start before DB flows populate uiState
                vm.openNotificationTarget(
                    destination = AppDestination.TIMETABLE,
                    itemId = "date:2026-12-24",
                    channel = NotificationChannelKind.PLAN_CHANGES,
                )
                assertEquals(0, container.usosRepository.getAllChanges().count { !it.seen })
                assertEquals(LocalDate(2026, 12, 24), vm.uiState.value.selectedDate)
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            container.close()
        }
    }
}
