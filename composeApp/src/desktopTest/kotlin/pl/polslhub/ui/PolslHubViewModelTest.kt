package pl.polslhub.ui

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
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.app.ThemePreference
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.mail.OutlookAuthClient
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.MoodleCourse
import pl.polslhub.model.PlanKind
import pl.polslhub.moodle.MoodleRepository
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.usos.UsosOAuthClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class TestSecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) {
        map[key] = value
    }

    override suspend fun delete(key: String) {
        map.remove(key)
    }

    override suspend fun clearAll() {
        map.clear()
    }
}

private class TestPlatformBridge : PlatformBridge, FileSaver {
    var scheduledHours: Long? = null
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) {
        scheduledHours = intervalHours
    }

    override fun cancelBackgroundSync() {
        scheduledHours = null
    }

    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class TestOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

@OptIn(ExperimentalCoroutinesApi::class)
class PolslHubViewModelTest {

    private fun createTestContainer(): Pair<AppContainer, TestPlatformBridge> {
        val bridge = TestPlatformBridge()
        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine {
                addHandler { respond("{}", HttpStatusCode.OK) }
            }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = TestSecretStore(),
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = TestOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        return container to bridge
    }

    @Test
    fun loadsOfflineDatabaseStateSwitchesPlansPersistsThemeAndMarksSeen() = runBlocking {
        val (container, bridge) = createTestContainer()
        val db = container.database
        val fixedNowMs = 1_795_850_000_000L

        try {
            // Seed offline plans & lessons
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = fixedNowMs - 60_000L,
            )
            db.planQueries.upsertPlan(
                id = "lecturer:42",
                name = "dr Jan Kowalski",
                kind = PlanKind.LECTURER.dbValue,
                source = "42",
                is_active = 0L,
                last_synced_at = fixedNowMs - 120_000L,
            )

            db.planQueries.upsertLesson(
                id = "l1",
                plan_id = "me",
                course_id = "INF101",
                course_name = "Algorytmy i Struktury Danych",
                class_type = "Wykład",
                group_no = 1L,
                start_epoch_ms = fixedNowMs + 3_600_000L,
                end_epoch_ms = fixedNowMs + 9_000_000L,
                room = "102",
                building = "Wydział AEiI",
                lecturers = "dr Jan Kowalski",
                unit_id = "u1",
                fetched_at = fixedNowMs,
            )
            db.planQueries.upsertLesson(
                id = "l2",
                plan_id = "lecturer:42",
                course_id = "INF202",
                course_name = "Programowanie Obiektowe",
                class_type = "Laboratorium",
                group_no = 2L,
                start_epoch_ms = fixedNowMs + 7_200_000L,
                end_epoch_ms = fixedNowMs + 12_600_000L,
                room = "305",
                building = "Centrum Edukacyjne",
                lecturers = "dr Jan Kowalski",
                unit_id = "u2",
                fetched_at = fixedNowMs,
            )

            // Seed unseen plan changes on active plan
            db.planQueries.insertPlanChange(
                plan_id = "me",
                kind = ChangeKind.ROOM.dbValue,
                summary = "Algorytmy: zmiana sali 101 -> 102",
                before_json = null,
                after_json = null,
                detected_at = fixedNowMs - 10_000L,
                seen = 0L,
            )
            db.planQueries.insertPlanChange(
                plan_id = "me",
                kind = ChangeKind.ADDED.dbValue,
                summary = "Dodano konsultacje",
                before_json = null,
                after_json = null,
                detected_at = fixedNowMs - 5_000L,
                seen = 0L,
            )

            // Seed USOS grades
            db.usosGradeQueries.upsertUsosGrade(
                id = "g1",
                term_id = "2026/2027-Z",
                term_name = "Semestr zimowy 2026/2027",
                course_id = "INF101",
                course_name = "Algorytmy i Struktury Danych",
                exam_session_number = 1L,
                value_symbol = "5.0",
                value_description = "bardzo dobry",
                passes = 1L,
                comment = null,
                date_modified = "2026-11-28",
                is_new = 1L,
                fetched_at = fixedNowMs,
                ects = null,
            )

            // Seed Moodle data
            db.moodleQueries.upsertMoodleInstance(
                id = "rau",
                slug = "rau",
                display_name = "Wydział Automatyki, Elektroniki i Informatyki",
                base_url = "https://platforma.polsl.pl/rau",
                user_id = 77L,
                full_name = "Student Testowy",
                username = "st123",
                last_synced_at = fixedNowMs,
            )
            db.moodleQueries.upsertMoodleCourse(
                id = "rau:10",
                instance_id = "rau",
                course_id = 10L,
                short_name = "ASD",
                full_name = "Algorytmy i Struktury Danych",
                visible = 1L,
                fetched_at = fixedNowMs,
            )
            db.moodleQueries.upsertMoodleAssignment(
                id = "rau:assign:99",
                instance_id = "rau",
                course_id = 10L,
                course_name = "Algorytmy i Struktury Danych",
                assignment_id = 99L,
                name = "Lab 4: Grafy",
                description = "Implementacja BFS i DFS",
                due_epoch_ms = fixedNowMs + 86_400_000L * 3L,
                cutoff_epoch_ms = null,
                submitted = 0L,
                url = "https://platforma.polsl.pl/rau/mod/assign/view.php?id=99",
                source = "assign",
                fetched_at = fixedNowMs,
            )

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(
                container = container,
                clockMillis = { fixedNowMs },
                externalScope = vmScope,
            )

            try {
                // 1. Offline SQLDelight state loads cleanly
                val loadedState = withTimeout(3_000L) {
                    vm.uiState.first {
                        it.plans.size == 2 &&
                            it.activePlanLessons.size == 1 &&
                            it.moodleCourses.size == 1 &&
                            it.moodleAssignments.size == 1
                    }
                }
                assertEquals("me", loadedState.activePlan?.id)
                assertEquals("Algorytmy i Struktury Danych", loadedState.activePlanLessons.single().courseName)
                assertEquals(2, loadedState.unseenChangesCount)
                assertEquals(1, loadedState.newUsosGradesCount)
                assertEquals(ThemePreset.OBSIDIAN, loadedState.themePreset)

                // 2. Plan switching updates activePlan and lessons reactively
                vm.selectActivePlan("lecturer:42")
                val switchedState = withTimeout(3_000L) {
                    vm.uiState.first {
                        it.activePlan?.id == "lecturer:42" &&
                            it.activePlanLessons.any { l -> l.id == "l2" }
                    }
                }
                assertEquals("Programowanie Obiektowe", switchedState.activePlanLessons.single().courseName)

                // Switch back to "me" to verify changes seen actions
                vm.selectActivePlan("me")
                withTimeout(3_000L) {
                    vm.uiState.first { it.activePlan?.id == "me" && it.changes.size == 2 }
                }

                // 3. Mark single change seen, then mark all seen
                val firstChangeId = vm.uiState.value.changes.first().id
                vm.markChangeSeen(firstChangeId)
                val afterOneSeen = withTimeout(3_000L) {
                    vm.uiState.first { it.unseenChangesCount == 1 }
                }
                assertEquals(1, afterOneSeen.unseenChangesCount)

                vm.markAllChangesSeen()
                val afterAllSeen = withTimeout(3_000L) {
                    vm.uiState.first { it.unseenChangesCount == 0 }
                }
                assertEquals(0, afterAllSeen.unseenChangesCount)

                // 4. Mark USOS grades seen
                vm.markAllUsosGradesSeen()
                val afterGradesSeen = withTimeout(3_000L) {
                    vm.uiState.first { it.newUsosGradesCount == 0 }
                }
                assertEquals(0, afterGradesSeen.newUsosGradesCount)

                // 5. Theme mode + accent persistence & legacy DB migration + sync interval update
                assertEquals(2, ThemePreset.entries.size)
                assertEquals(ThemePreset.LIGHT, ThemePreset.fromDb("sunset"))
                assertEquals(ThemePreset.OBSIDIAN, ThemePreset.fromDb("aurora"))
                assertEquals(ThemePreset.OBSIDIAN, ThemePreset.fromDb(null))
                assertEquals(
                    ThemePreference(ThemeMode.LIGHT, ThemeAccent.ORANGE),
                    ThemePreference.migrateFromLegacyPreset("sunset"),
                )
                assertEquals(
                    ThemePreference(ThemeMode.DARK, ThemeAccent.MONO),
                    ThemePreference.migrateFromLegacyPreset("graphite"),
                )
                assertEquals(
                    ThemePreference(ThemeMode.SYSTEM, ThemeAccent.BLUE),
                    ThemePreference.migrateFromLegacyPreset(null),
                )

                for (mode in ThemeMode.entries) {
                    vm.setThemeMode(mode)
                    assertEquals(mode, vm.uiState.value.themeMode)
                    assertEquals(mode, container.getThemePreference().mode)
                }
                for (accent in ThemeAccent.entries) {
                    vm.setThemeAccent(accent)
                    assertEquals(accent, vm.uiState.value.themeAccent)
                    assertEquals(accent, container.getThemePreference().accent)
                }
                vm.setThemeMode(ThemeMode.SYSTEM)
                vm.setSystemDark(false)
                assertEquals(ThemePreset.LIGHT, vm.uiState.value.themePreset)
                vm.setSystemDark(true)
                assertEquals(ThemePreset.OBSIDIAN, vm.uiState.value.themePreset)

                // Back-navigation from Settings returns to previous student tab
                vm.selectDestination(AppDestination.MAIL)
                vm.selectDestination(AppDestination.SETTINGS)
                assertEquals(AppDestination.SETTINGS, vm.uiState.value.currentDestination)
                vm.goBackFromSettings()
                assertEquals(AppDestination.MAIL, vm.uiState.value.currentDestination)

                vm.setThemePreset(ThemePreset.LIGHT)
                vm.setThemeAccent(ThemeAccent.GREEN)

                // Responsive schedule default unless explicitly toggled
                vm.applyResponsiveDefaultScheduleMode(isWide = true)
                assertEquals(ScheduleViewMode.WEEK, vm.uiState.value.scheduleMode)
                vm.selectScheduleMode(ScheduleViewMode.DAY)
                vm.applyResponsiveDefaultScheduleMode(isWide = true)
                assertEquals(ScheduleViewMode.DAY, vm.uiState.value.scheduleMode)
                assertEquals("DAY", container.getScheduleViewModeName())
                vm.selectScheduleMode(ScheduleViewMode.WEEK, persist = false)
                assertEquals("DAY", container.getScheduleViewModeName())
                vm.selectScheduleMode(ScheduleViewMode.DAY)

                vm.setSyncIntervalDays(3)
                assertEquals(3, vm.uiState.value.syncIntervalDays)
                assertEquals(72L, bridge.scheduledHours)

                // 6. New ViewModel instance reading same container sees persisted theme
                val vm2 = PolslHubViewModel(
                    container = container,
                    clockMillis = { fixedNowMs },
                    externalScope = vmScope,
                )
                assertNotNull(vm2)
                assertEquals(ThemePreset.LIGHT, vm2.uiState.value.themePreset)
                assertEquals(ThemeMode.LIGHT, vm2.uiState.value.themeMode)
                assertEquals(ThemeAccent.GREEN, vm2.uiState.value.themeAccent)
                assertTrue(vm2.uiState.value.syncIntervalDays == 3)
                vm2.close()
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            container.close()
        }
    }

    @Test
    fun refreshGradesSurfacesUsosSyncErrorsInBanner() = runBlocking {
        val bridge = TestPlatformBridge()
        val secrets = TestSecretStore().apply {
            put(UsosOAuthClient.KEY_CONSUMER_KEY, "ck")
            put(UsosOAuthClient.KEY_CONSUMER_SECRET, "cs")
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "at")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "as")
        }
        val failingHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine {
                addHandler {
                    respond(
                        content = """{"message":"Grades scope denied","error":"method_forbidden","reason":"scope_missing"}""",
                        status = HttpStatusCode.BadRequest,
                    )
                }
            }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secrets,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = TestOAuthCallbackProvider(),
            customHttpClient = failingHttp,
        )
        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(
            container = container,
            clockMillis = { 1_795_850_000_000L },
            externalScope = vmScope,
        )
        try {
            vm.selectGradesTab(GradesTab.USOS)
            vm.refreshGrades()
            val errorState = withTimeout(3_000L) {
                vm.uiState.first { it.banner != null }
            }
            val banner = errorState.banner
            assertNotNull(banner)
            assertTrue(banner.isError)
            assertEquals("usos", banner.authRequiredProvider)
            assertTrue(banner.text.contains("Grades scope denied"))
        } finally {
            vm.close()
            vmScope.cancel()
            container.close()
        }
    }

    @Test
    fun selectCourseRefreshesStalePreV4CacheOnceAndMarksCacheVersionCurrent() = runBlocking {
        val bridge = TestPlatformBridge()
        val secrets = TestSecretStore().apply {
            put(MoodleRepository.tokenKey("rau"), "moodle_tok_123")
        }
        var getContentsCalls = 0
        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine {
                addHandler {
                    getContentsCalls++
                    respond(
                        content = """
                            [
                              {
                                "id": 11,
                                "name": "Laboratorium",
                                "section": 1,
                                "summary": "<table><tbody><tr><td><p>Termin</p></td><td><p>Ćwiczenie</p></td></tr><tr><td><p>1.10.2026</p></td><td><p>Wprowadzenie 1</p></td></tr></tbody></table>",
                                "modules": []
                              }
                            ]
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                    )
                }
            }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secrets,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = TestOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        val db = container.database
        val nowMs = 1_795_850_000_000L
        db.moodleQueries.upsertMoodleInstance(
            id = "rau",
            slug = "rau",
            display_name = "RAU",
            base_url = "https://platforma.polsl.pl/rau",
            user_id = 1L,
            full_name = "Student",
            username = "st",
            last_synced_at = nowMs,
        )
        db.moodleQueries.upsertMoodleCourse(
            id = "rau:55",
            instance_id = "rau",
            course_id = 55L,
            short_name = "TUC",
            full_name = "Teoria Układów Cyfrowych",
            visible = 1L,
            fetched_at = nowMs,
        )
        // Seed stale v3 flattened cache row without moodle_html_cache_v = 2
        db.moodleQueries.upsertMoodleCourseModule(
            id = "rau:55:section:11:summary",
            instance_id = "rau",
            course_id = 55L,
            section_id = 11L,
            section_name = "Laboratorium",
            section_position = 1L,
            module_id = -1L,
            module_name = "Laboratorium",
            mod_type = MoodleRepository.MOD_TYPE_SECTION_SUMMARY,
            description = "Termin\nĆwiczenie\n1.10.2026\nWprowadzenie 1",
            url = null,
            file_name = null,
            file_url = null,
            file_size = null,
            mime_type = null,
            fetched_at = nowMs,
        )

        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(
            container = container,
            clockMillis = { nowMs },
            externalScope = vmScope,
        )
        val course = MoodleCourse(
            id = "rau:55",
            instanceId = "rau",
            courseId = 55L,
            shortName = "TUC",
            fullName = "Teoria Układów Cyfrowych",
            visible = true,
            fetchedAtEpochMs = nowMs,
        )

        try {
            vm.selectCourse(course)
            val refreshed = withTimeout(3_000L) {
                vm.uiState.first { state ->
                    state.modulesByCourseKey["rau:55"]
                        ?.firstOrNull()
                        ?.description
                        ?.contains("<table>") == true
                }
            }
            assertEquals(1, getContentsCalls)
            assertTrue(container.moodleRepository.isCourseHtmlCacheCurrent("rau", 55L))
            assertTrue(
                refreshed.modulesByCourseKey["rau:55"]?.firstOrNull()?.description?.contains("<table>") == true,
            )

            // Re-selecting the same course uses the upgraded v2 cache without re-fetching
            vm.selectCourse(null)
            vm.selectCourse(course)
            assertEquals(1, getContentsCalls)
        } finally {
            vm.close()
            vmScope.cancel()
            container.close()
        }
    }

    @Test
    fun splitLecturersSeparatesPeopleButKeepsTrailingTitles() {
        assertEquals(
            listOf("Prof. dr hab. Marek Sikora", "Dr hab. inż. Marcin Michalak"),
            PolslHubViewModel.splitLecturers("Prof. dr hab. Marek Sikora, Dr hab. inż. Marcin Michalak"),
        )
        assertEquals(
            listOf("dr hab. inż. Jan Kowalski, prof. PŚ", "mgr Anna Zielińska"),
            PolslHubViewModel.splitLecturers("dr hab. inż. Jan Kowalski, prof. PŚ, mgr Anna Zielińska"),
        )
        assertEquals("Marek Sikora", PolslHubViewModel.lecturerPlainName("Prof. dr hab. Marek Sikora"))
        assertEquals("Michalak", PolslHubViewModel.extractFirstLecturerSurname("Dr hab. inż. Marcin Michalak"))
    }

    @Test
    fun openLecturerPlanLookupExtractsFirstSurnameOpensLecturerTabAndAutoSearches() = runBlocking {
        assertEquals("Nowak", PolslHubViewModel.extractFirstLecturerSurname("dr hab. inż. Marek Nowak"))
        assertEquals("Kowalski", PolslHubViewModel.extractFirstLecturerSurname("dr hab. inż. Jan Kowalski, prof. PŚ"))
        assertEquals("Wiśniewski", PolslHubViewModel.extractFirstLecturerSurname("dr inż. Piotr Wiśniewski, mgr Anna Zielińska"))

        val bridge = TestPlatformBridge()
        val secrets = TestSecretStore().apply {
            put(UsosOAuthClient.KEY_CONSUMER_KEY, "ck")
            put(UsosOAuthClient.KEY_CONSUMER_SECRET, "cs")
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "at")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "as")
        }
        var lastQuery: String? = null
        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine {
                addHandler { request ->
                    if (request.url.encodedPath.contains("users/search")) {
                        lastQuery = request.url.parameters["query"]
                        respond(
                            content = """{"items":[{"user":{"id":"108","first_name":"Marek","last_name":"Nowak","titles":{"before":"dr hab. inż."}},"match":"Marek Nowak"}],"next_page":false}""",
                            status = HttpStatusCode.OK,
                        )
                    } else {
                        respond("{}", HttpStatusCode.OK)
                    }
                }
            }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secrets,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = TestOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(
            container = container,
            clockMillis = { 1_795_850_000_000L },
            externalScope = vmScope,
        )
        try {
            vm.selectAddPlanTab(AddPlanTab.ROOM)
            vm.inspectLesson(
                pl.polslhub.model.Lesson(
                    id = "l1",
                    planId = "me",
                    courseId = "INF101",
                    courseName = "Algorytmy",
                    classType = "Wykład",
                    groupNo = 1,
                    startEpochMs = 1_795_850_000_000L,
                    endEpochMs = 1_795_855_400_000L,
                    room = "102",
                    building = "AEiI",
                    lecturers = "dr hab. inż. Marek Nowak, dr inż. Piotr Wiśniewski",
                    fetchedAtEpochMs = 1_795_850_000_000L,
                ),
            )
            assertNotNull(vm.uiState.value.inspectedLesson)

            vm.openLecturerPlanLookup("dr hab. inż. Marek Nowak, dr inż. Piotr Wiśniewski")

            val resultState = withTimeout(3_000L) {
                vm.uiState.first { !it.isSearchingTeachers && it.teacherResults.isNotEmpty() }
            }
            assertNull(resultState.inspectedLesson)
            assertTrue(resultState.showAddPlanDialog)
            assertEquals(AddPlanTab.LECTURER, resultState.addPlanTab)
            assertEquals("Nowak", resultState.teacherQuery)
            assertEquals("Nowak", lastQuery)
            assertFalse(resultState.isSearchingTeachers)
            assertEquals("108", resultState.teacherResults.single().userId)
        } finally {
            vm.close()
            vmScope.cancel()
            container.close()
        }
    }

    @Test
    fun notesCrstestsScopeMissingRoomLookupAndCommandPaletteWorkEndToEnd() = runBlocking {
        val bridge = TestPlatformBridge()
        val secrets = TestSecretStore().apply {
            put(UsosOAuthClient.KEY_CONSUMER_KEY, "ck")
            put(UsosOAuthClient.KEY_CONSUMER_SECRET, "cs")
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "at")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "as")
        }
        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine {
                addHandler { request ->
                    val path = request.url.encodedPath
                    when {
                        path.contains("crstests/participant") -> respond(
                            content = """{"message":"Missing scope","error":"method_forbidden","reason":"scope_missing","missing_scopes":["crstests"]}""",
                            status = HttpStatusCode.BadRequest,
                        )
                        path.contains("geo/building_index") -> respond(
                            content = """[{"id":"B1","name":{"pl":"Wydział AEiI","en":"AEiI"}},{"id":"B2","name":{"pl":"Centrum Edukacyjne","en":"CE"}}]""",
                            status = HttpStatusCode.OK,
                        )
                        path.contains("geo/building2") -> respond(
                            content = """{"id":"B1","name":{"pl":"Wydział AEiI","en":"AEiI"},"rooms":[{"id":"R102","number":"102","type":"lab","capacity":24}]}""",
                            status = HttpStatusCode.OK,
                        )
                        path.contains("terms2/terms") -> respond("[]", HttpStatusCode.OK)
                        path.contains("tt/student") -> respond("[]", HttpStatusCode.OK)
                        path.contains("grades/latest") -> respond("[]", HttpStatusCode.OK)
                        path.contains("services/users/user") -> respond("""{"id":"1","first_name":"Jan","last_name":"Kowalski"}""", HttpStatusCode.OK)
                        else -> respond("{}", HttpStatusCode.OK)
                    }
                }
            }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secrets,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = TestOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        val db = container.database
        val nowMs = 1_795_850_000_000L
        db.usosTestQueries.upsertTestNode(
            id = "node_1",
            root_id = "root_1",
            term_id = "2026/2027-Z",
            term_name = "Semestr zimowy 2026/2027",
            course_id = "INF101",
            course_name = "Algorytmy",
            parent_id = "root_1",
            node_order = 1L,
            name = "Kolokwium 1",
            node_type = "task",
            points = 18.0,
            max_points = 20.0,
            grade_symbol = null,
            comment = "Dobry wynik",
            last_changed = "2026-11-25",
            fetched_at = nowMs,
        )

        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(
            container = container,
            clockMillis = { nowMs },
            externalScope = vmScope,
        )
        try {
            // 1. Test nodes observed reactively
            val initial = withTimeout(3_000L) {
                vm.uiState.first { it.usosTestNodes.size == 1 }
            }
            assertEquals("Kolokwium 1", initial.usosTestNodes.single().name)

            // 2. Notes CRUD + pin + sync config
            vm.saveNote(
                title = "Notatka AiSD",
                body = "Powtórzyć drzewa AVL",
                lessonId = "l1",
                courseId = "INF101",
                courseName = "Algorytmy",
                pinned = false,
            )
            val withNote = withTimeout(3_000L) {
                vm.uiState.first { it.notes.size == 1 }
            }
            val noteId = withNote.notes.single().id
            vm.toggleNotePin(noteId)
            val pinnedNote = withTimeout(3_000L) {
                vm.uiState.first { it.notes.singleOrNull()?.pinned == true }
            }
            assertTrue(pinnedNote.notes.single().pinned)

            vm.saveNotesSyncConfig(NotesSyncMode.DISABLED, "", null)
            assertEquals(NotesSyncMode.DISABLED, vm.uiState.value.notesSyncConfig.mode)

            vm.deleteNote(noteId)
            withTimeout(3_000L) {
                vm.uiState.first { it.notes.isEmpty() }
            }

            // 3. crstests missing scope is recorded without breaking USOS login or sync
            vm.selectGradesTab(GradesTab.TESTS)
            vm.refreshCrstests()
            val afterTests = withTimeout(3_000L) {
                vm.uiState.first { !it.isSyncing && it.crstestsScopeMissing }
            }
            assertTrue(afterTests.crstestsScopeMissing)
            assertTrue(afterTests.isUsosLoggedIn)

            // 4. Room plan lookup opens ROOM tab with initialRoomSearchQuery and loads matching building
            vm.openRoomPlanLookup("102", "Wydział AEiI")
            val roomState = withTimeout(3_000L) {
                vm.uiState.first {
                    it.showAddPlanDialog &&
                        it.addPlanTab == AddPlanTab.ROOM &&
                        it.buildingRooms.isNotEmpty()
                }
            }
            assertEquals("102", roomState.initialRoomSearchQuery)
            assertEquals("B1", roomState.selectedBuildingId)
            assertEquals("102", roomState.buildingRooms.single().number)
            vm.dismissAddPlanDialog()
            assertNull(vm.uiState.value.initialRoomSearchQuery)

            // 5. Command palette & Notes back navigation
            vm.openCommandPalette()
            assertTrue(vm.uiState.value.showCommandPalette)
            vm.closeCommandPalette()
            assertFalse(vm.uiState.value.showCommandPalette)

            vm.selectDestination(AppDestination.COURSES)
            vm.selectDestination(AppDestination.NOTES)
            assertEquals(AppDestination.NOTES, vm.uiState.value.currentDestination)
            vm.goBackFromNotes()
            assertEquals(AppDestination.COURSES, vm.uiState.value.currentDestination)
        } finally {
            vm.close()
            vmScope.cancel()
            container.close()
        }
    }

    @Test
    fun syncCoordinatorPersistsLightFullAndFailureStatusIntoUiState() = runBlocking {
        val bridge = TestPlatformBridge()
        val secrets = TestSecretStore().apply {
            put(UsosOAuthClient.KEY_CONSUMER_KEY, "ck")
            put(UsosOAuthClient.KEY_CONSUMER_SECRET, "cs")
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "at")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "as")
        }
        var failNext = false
        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine {
                addHandler { request ->
                    if (failNext) {
                        respond("error", HttpStatusCode.InternalServerError)
                    } else {
                        val path = request.url.encodedPath
                        when {
                            path.contains("terms/terms_index") -> respond("[]", HttpStatusCode.OK)
                            path.contains("tt/user") -> respond("[]", HttpStatusCode.OK)
                            path.contains("grades/latest") -> respond("[]", HttpStatusCode.OK)
                            path.contains("grades/terms2") -> respond("{}", HttpStatusCode.OK)
                            path.contains("crstests/participant") -> respond("""{"tests":{},"terms":{}}""", HttpStatusCode.OK)
                            else -> respond("{}", HttpStatusCode.OK)
                        }
                    }
                }
            }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secrets,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = TestOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(
            container = container,
            clockMillis = { 1_795_850_000_000L },
            externalScope = vmScope,
        )
        try {
            assertNull(vm.uiState.value.lastLightSyncAtEpochMs)
            assertNull(vm.uiState.value.lastFullSyncAtEpochMs)
            assertFalse(vm.uiState.value.lastBackgroundSyncFailed)

            // 1. Light check updates light timestamp only
            container.syncCoordinator.syncAll(pl.polslhub.platform.SyncTrigger.PERIODIC_DAILY)
            val afterLight = withTimeout(3_000L) {
                vm.uiState.first { it.lastLightSyncAtEpochMs != null }
            }
            val lightTs = afterLight.lastLightSyncAtEpochMs
            assertNotNull(lightTs)
            assertNull(afterLight.lastFullSyncAtEpochMs)
            assertFalse(afterLight.lastBackgroundSyncFailed)

            // 2. Background error preserves previous timestamp and marks failure
            failNext = true
            container.syncCoordinator.syncAll(pl.polslhub.platform.SyncTrigger.PERIODIC_DAILY)
            val afterFail = withTimeout(3_000L) {
                vm.uiState.first { it.lastBackgroundSyncFailed }
            }
            assertEquals(lightTs, afterFail.lastLightSyncAtEpochMs)
            assertNull(afterFail.lastFullSyncAtEpochMs)

            // 3. Full periodic sync succeeds, updates both timestamps, and clears failure flag
            failNext = false
            container.syncCoordinator.syncAll(pl.polslhub.platform.SyncTrigger.PERIODIC_SCHEDULE)
            val afterFull = withTimeout(3_000L) {
                vm.uiState.first { it.lastFullSyncAtEpochMs != null && !it.lastBackgroundSyncFailed }
            }
            assertNotNull(afterFull.lastFullSyncAtEpochMs)
            assertNotNull(afterFull.lastLightSyncAtEpochMs)
            assertEquals(afterFull.lastFullSyncAtEpochMs, container.getSyncStatus().lastFullSyncAtEpochMs)
        } finally {
            vm.close()
            vmScope.cancel()
            container.close()
        }
    }
}
