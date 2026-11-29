package pl.polslhub.moodle

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.db.createPolslHubDatabase
import pl.polslhub.model.MoodleAssignmentSource
import pl.polslhub.model.SyncResult
import pl.polslhub.platform.SecretStore
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeSecretStore : SecretStore {
    val entries = linkedMapOf<String, String>()

    override suspend fun get(key: String): String? = entries[key]

    override suspend fun put(key: String, value: String) {
        entries[key] = value
    }

    override suspend fun delete(key: String) {
        entries.remove(key)
    }

    override suspend fun clearAll() {
        entries.clear()
    }
}

class MoodleRepositoryTest {

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun createSuccessMockEngine(
        courseContentsCalls: MutableList<Long> = mutableListOf(),
        fileBytes: ByteArray = "PDF_CONTENT".encodeToByteArray(),
    ): MockEngine = MockEngine { request ->
        val url = request.url.toString()
        if (url.contains("pluginfile.php")) {
            return@MockEngine respond(
                content = fileBytes,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/pdf"),
            )
        }
        if (url.endsWith("/login/token.php")) {
            return@MockEngine respond(
                content = """{"token":"moodle_tok_xyz","privatetoken":null}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }
        val form = (request.body as FormDataContent).formData
        val payload = when (form["wsfunction"]) {
            "core_webservice_get_site_info" -> """
                {
                  "userid": 42,
                  "username": "jkowalski",
                  "fullname": "Jan Kowalski",
                  "sitename": "Platforma AEiI"
                }
            """.trimIndent()

            "core_enrol_get_users_courses" -> """
                [
                  {
                    "id": 101,
                    "shortname": "AISD",
                    "fullname": "Algorytmy i struktury danych",
                    "visible": 1
                  }
                ]
            """.trimIndent()

            "core_calendar_get_action_events_by_timesort" -> """
                {
                  "events": [
                    {
                      "id": 999,
                      "name": "Laboratorium 3 - oddanie",
                      "description": "<p>Oddaj ZIP</p>",
                      "modulename": "assign",
                      "instance": 456,
                      "timesort": 1764629940,
                      "url": "https://platforma.polsl.pl/rau/mod/assign/view.php?id=789",
                      "course": { "id": 101, "fullname": "Algorytmy i struktury danych", "shortname": "AISD" }
                    },
                    {
                      "id": 1000,
                      "name": "Laboratorium 4",
                      "modulename": "assign",
                      "instance": null,
                      "timesort": 1764650000,
                      "course": { "id": 101, "fullname": "Algorytmy i struktury danych", "shortname": "AISD" }
                    },
                    {
                      "id": 1001,
                      "name": "Quiz powtórkowy",
                      "modulename": "quiz",
                      "instance": 88,
                      "timesort": 1764635000,
                      "course": { "id": 101, "fullname": "Algorytmy i struktury danych", "shortname": "AISD" }
                    }
                  ],
                  "firstid": 999,
                  "lastid": 1001
                }
            """.trimIndent()

            "mod_assign_get_assignments" -> """
                {
                  "courses": [
                    {
                      "id": 101,
                      "fullname": "Algorytmy i struktury danych",
                      "shortname": "AISD",
                      "assignments": [
                        {
                          "id": 456,
                          "cmid": 789,
                          "course": 101,
                          "name": "Laboratorium 3",
                          "intro": "<p>Implementacja drzewa</p>",
                          "duedate": 1764629940,
                          "cutoffdate": 1764716340
                        },
                        {
                          "id": 457,
                          "cmid": 790,
                          "course": 101,
                          "name": "Laboratorium 4",
                          "intro": "<p>Grafy</p>",
                          "duedate": 1764650000,
                          "cutoffdate": 0
                        }
                      ]
                    }
                  ],
                  "warnings": []
                }
            """.trimIndent()

            "gradereport_user_get_grade_items" -> """
                {
                  "usergrades": [
                    {
                      "courseid": 101,
                      "userid": 42,
                      "gradeitems": [
                        {
                          "id": 555,
                          "itemname": "Kolokwium 1",
                          "itemtype": "mod",
                          "graderaw": 18.5,
                          "gradeformatted": "18,50",
                          "grademax": 20.0,
                          "percentageformatted": "92,50 %",
                          "feedback": "<p>Bardzo dobrze</p>"
                        }
                      ]
                    }
                  ],
                  "warnings": []
                }
            """.trimIndent()

            "core_course_get_contents" -> {
                val cid = form["courseid"]!!.toLong()
                courseContentsCalls += cid
                """
                [
                  {
                    "id": 2001,
                    "name": "Wykłady",
                    "section": 1,
                    "modules": [
                      {
                        "id": 789,
                        "url": "https://platforma.polsl.pl/rau/mod/resource/view.php?id=789",
                        "name": "Wykład 01",
                        "modname": "resource",
                        "contents": [
                          {
                            "type": "file",
                            "filename": "wyklad01.pdf",
                            "filesize": 1024,
                            "fileurl": "https://platforma.polsl.pl/rau/webservice/pluginfile.php/123/mod_resource/content/1/wyklad01.pdf?forcedownload=1",
                            "mimetype": "application/pdf"
                          }
                        ]
                      }
                    ]
                  }
                ]
                """.trimIndent()
            }

            else -> error("Unexpected wsfunction: ${form["wsfunction"]}")
        }
        respond(content = payload, status = HttpStatusCode.OK, headers = jsonHeaders())
    }

    @Test
    fun loginStoresOnlyTokenNeverPasswordAndSyncPersistsDeduplicatedOfflineData() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val secrets = FakeSecretStore()
        val fixedNowMs = 1_764_600_000_000L // just before the mock due timestamps
        val contentsCalls = mutableListOf<Long>()
        val apiClient = MoodleApiClient(
            httpClient = HttpClient(createSuccessMockEngine(contentsCalls)),
            retryDelaysMs = listOf(1L, 1L),
        )
        val repo = MoodleRepository(db, apiClient, secrets, clockEpochMs = { fixedNowMs })

        val secretPassword = "SuperSecretPassword!2026"
        val loginRes = repo.loginAndSaveInstance(
            slug = "rau",
            displayName = "Wydział Automatyki, Elektroniki i Informatyki",
            baseUrl = "https://platforma.polsl.pl/rau/",
            username = "jkowalski",
            password = secretPassword,
        )
        assertTrue(loginRes.isSuccess)
        val instance = loginRes.getOrThrow()
        assertEquals("rau", instance.id)
        assertEquals(42L, instance.userId)
        assertEquals("Jan Kowalski", instance.fullName)

        // Password must NEVER be persisted in SecretStore or DB
        assertEquals(mapOf("moodle_token_rau" to "moodle_tok_xyz"), secrets.entries)
        assertFalse(secrets.entries.values.any { it.contains(secretPassword) })

        val syncRes = repo.syncInstance("rau", includeCourseContents = true)
        assertIs<SyncResult.Success>(syncRes)
        assertEquals(listOf(101L), contentsCalls)

        // Courses
        val courses = repo.getCourses("rau")
        assertEquals(1, courses.size)
        assertEquals("Algorytmy i struktury danych", courses.first().fullName)

        // Deduplicated assignments: Lab 3 (matched by assignId 456), Quiz (calendar), Lab 4 (matched by course+name+due) = 3 total!
        val allAssignments = repo.getUpcomingAssignments(fixedNowMs)
        assertEquals(3, allAssignments.size)
        val lab3 = allAssignments.first { it.name == "Laboratorium 3" }
        assertEquals(MoodleAssignmentSource.ASSIGN, lab3.source)
        assertEquals("Implementacja drzewa", lab3.description)
        assertEquals(1764629940_000L, lab3.dueEpochMs)

        val lab4 = allAssignments.first { it.name == "Laboratorium 4" }
        assertEquals(MoodleAssignmentSource.ASSIGN, lab4.source)

        val quiz = allAssignments.first { it.name == "Quiz powtórkowy" }
        assertEquals(MoodleAssignmentSource.CALENDAR, quiz.source)

        // 24h notification query & range query (for USOS timetable overlay)
        val dueWithin24h = repo.getAssignmentsDueWithin24h(fixedNowMs)
        assertEquals(3, dueWithin24h.size)
        val inNarrowRange = repo.getAssignmentsInRange(1764629000_000L, 1764636000_000L)
        assertEquals(2, inNarrowRange.size)

        // Grades
        val grades = repo.getGrades("rau", 101L)
        assertEquals(1, grades.size)
        assertEquals("Kolokwium 1", grades.first().itemName)
        assertEquals("Bardzo dobrze", grades.first().feedback)

        // Course modules + file download
        val modules = repo.getCourseModules("rau", 101L)
        assertEquals(1, modules.size)
        assertEquals("wyklad01.pdf", modules.first().fileName)

        val fileDownload = repo.downloadCourseFile("rau", modules.first().fileUrl!!)
        assertTrue(fileDownload.isSuccess)
        assertContentEquals("PDF_CONTENT".encodeToByteArray(), fileDownload.getOrThrow())

        // Logout wipes token and all DB rows for instance
        repo.logoutAndRemoveInstance("rau")
        assertNull(secrets.get("moodle_token_rau"))
        assertTrue(repo.getInstances().isEmpty())
        assertTrue(repo.getCourses("rau").isEmpty())
        assertTrue(repo.getAllAssignments("rau").isEmpty())
        assertTrue(repo.getGrades("rau").isEmpty())
        assertTrue(repo.getCourseModules("rau", 101L).isEmpty())
    }

    @Test
    fun invalidTokenReturnsAuthRequiredAndNetworkFailurePreservesOfflineCache() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val secrets = FakeSecretStore()
        var mode = "ok"

        val engine = MockEngine { request ->
            val url = request.url.toString()
            if (url.endsWith("/login/token.php")) {
                return@MockEngine respond(
                    content = """{"token":"tok1","privatetoken":null}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
            val form = (request.body as FormDataContent).formData
            val ws = form["wsfunction"]
            if (mode == "invalidtoken" && ws != "core_webservice_get_site_info") {
                return@MockEngine respond(
                    content = """{"exception":"core\\exception\\moodle_exception","errorcode":"invalidtoken","message":"Invalid token"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
            if (mode == "error503") {
                return@MockEngine respond("Unavailable", status = HttpStatusCode.ServiceUnavailable)
            }

            val payload = when (ws) {
                "core_webservice_get_site_info" -> """{"userid":42,"username":"jk","fullname":"Jan K","sitename":"RAU"}"""
                "core_enrol_get_users_courses" -> """[{"id":101,"shortname":"AISD","fullname":"Algorytmy","visible":1}]"""
                "core_calendar_get_action_events_by_timesort" -> """{"events":[],"firstid":null,"lastid":null}"""
                "mod_assign_get_assignments" -> """{"courses":[{"id":101,"fullname":"Algorytmy","shortname":"AISD","assignments":[{"id":1,"cmid":2,"course":101,"name":"Lab 1","duedate":1764629940}]}]}"""
                "gradereport_user_get_grade_items" -> """{"usergrades":[{"courseid":101,"userid":42,"gradeitems":[{"id":5,"itemname":"Lab 1","gradeformatted":"5.0","graderaw":5.0,"grademax":5.0}]}]}"""
                "core_course_get_contents" -> """[{"id":1,"name":"S1","section":1,"modules":[{"id":9,"name":"Plik","modname":"resource","contents":[]}]}]"""
                else -> error("Unexpected $ws")
            }
            respond(content = payload, status = HttpStatusCode.OK, headers = jsonHeaders())
        }

        val apiClient = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L, 1L))
        val repo = MoodleRepository(db, apiClient, secrets, clockEpochMs = { 1_764_600_000_000L })

        repo.loginAndSaveInstance("rau", "RAU", "rau", "jk", "pass").getOrThrow()
        assertIs<SyncResult.Success>(repo.syncInstance("rau", includeCourseContents = true))
        assertEquals(1, repo.getCourses("rau").size)
        assertEquals(1, repo.getAllAssignments("rau").size)
        assertEquals(1, repo.getGrades("rau").size)
        assertEquals(1, repo.getCourseModules("rau", 101L).size)

        // 1. invalidtoken -> AuthRequired, cached data preserved
        mode = "invalidtoken"
        val authRes = repo.syncInstance("rau")
        assertIs<SyncResult.AuthRequired>(authRes)
        assertEquals("moodle:rau", authRes.provider)
        assertEquals(1, repo.getCourses("rau").size)
        assertEquals(1, repo.getAllAssignments("rau").size)

        // 2. 503 network/server error -> Error, cached data preserved
        mode = "error503"
        val errRes = repo.syncInstance("rau")
        assertIs<SyncResult.Error>(errRes)
        assertTrue(errRes.isNetworkOrServerError)
        assertEquals(1, repo.getCourses("rau").size)
        assertEquals(1, repo.getAllAssignments("rau").size)
        assertEquals(1, repo.getGrades("rau").size)
        assertEquals(1, repo.getCourseModules("rau", 101L).size)
    }

    @Test
    fun syncAllInstancesSkipsContentsByDefaultAndSyncCourseContentsLoadsOnDemand() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val secrets = FakeSecretStore()
        val contentsCalls = mutableListOf<Long>()
        val apiClient = MoodleApiClient(
            httpClient = HttpClient(createSuccessMockEngine(contentsCalls)),
            retryDelaysMs = listOf(1L, 1L),
        )
        val repo = MoodleRepository(db, apiClient, secrets, clockEpochMs = { 1_764_600_000_000L })

        repo.loginAndSaveInstance("rau", "RAU", "rau", "jk", "pass").getOrThrow()

        val allRes = repo.syncAllInstances(includeCourseContents = false)
        assertIs<SyncResult.Success>(allRes)
        assertTrue(contentsCalls.isEmpty())
        assertTrue(repo.getCourseModules("rau", 101L).isEmpty())

        val onDemandRes = repo.syncCourseContents("rau", 101L)
        assertIs<SyncResult.Success>(onDemandRes)
        assertEquals(listOf(101L), contentsCalls)
        assertEquals(1, repo.getCourseModules("rau", 101L).size)
    }

    @Test
    fun syncCourseContentsPreservesMeaningfulSectionSummaryHtmlAndSkipsBlankMarkup() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val secrets = FakeSecretStore()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            if (url.endsWith("/login/token.php")) {
                return@MockEngine respond(
                    content = """{"token":"tok_sum","privatetoken":null}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
            val form = (request.body as FormDataContent).formData
            val payload = when (form["wsfunction"]) {
                "core_webservice_get_site_info" -> """{"userid":42,"username":"jk","fullname":"Jan K","sitename":"RAU"}"""
                "core_enrol_get_users_courses" -> """[{"id":101,"shortname":"TUC","fullname":"Teoria Układów Cyfrowych","visible":1}]"""
                "core_course_get_contents" -> """
                    [
                      {
                        "id": 10,
                        "name": "Ogłoszenia",
                        "section": 0,
                        "summary": "<p><br></p>",
                        "modules": []
                      },
                      {
                        "id": 11,
                        "name": "Laboratorium",
                        "section": 1,
                        "summary": "<p><strong>Harmonogram:</strong></p><table><tr><th>Termin</th><th>Ćwiczenie</th></tr><tr><td>1.10.2026</td><td>Wprowadzenie 1</td></tr></table>",
                        "modules": [
                          {
                            "id": 500,
                            "name": "Regulamin TUC",
                            "modname": "resource",
                            "description": "<p>Zasady <strong>zaliczenia</strong></p>",
                            "contents": [
                              {
                                "type": "file",
                                "filename": "Regulamin.pdf",
                                "filesize": 584704,
                                "fileurl": "https://platforma.polsl.pl/rau/webservice/pluginfile.php/1/Regulamin.pdf",
                                "mimetype": "application/pdf"
                              }
                            ]
                          }
                        ]
                      }
                    ]
                """.trimIndent()
                else -> "{}"
            }
            respond(content = payload, status = HttpStatusCode.OK, headers = jsonHeaders())
        }

        val apiClient = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L, 1L))
        val repo = MoodleRepository(db, apiClient, secrets, clockEpochMs = { 1_764_600_000_000L })
        repo.loginAndSaveInstance("rau", "RAU", "rau", "jk", "pass").getOrThrow()

        val res = repo.syncCourseContents("rau", 101L)
        assertIs<SyncResult.Success>(res)
        assertTrue(repo.isCourseHtmlCacheCurrent("rau", 101L))

        val modules = repo.getCourseModules("rau", 101L)
        assertEquals(2, modules.size)

        val summary = modules[0]
        assertEquals(MoodleRepository.MOD_TYPE_SECTION_SUMMARY, summary.modType)
        assertEquals(-1L, summary.moduleId)
        assertEquals("Laboratorium", summary.sectionName)
        assertTrue(summary.description?.contains("<table>") == true)

        val fileMod = modules[1]
        assertEquals(500L, fileMod.moduleId)
        assertTrue(fileMod.description?.contains("<strong>zaliczenia</strong>") == true)
    }

    @Test
    fun syncCourseContentsPreservesRawHtmlFromLabelNameWhenDescriptionBlank() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val secrets = FakeSecretStore()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            if (url.endsWith("/login/token.php")) {
                return@MockEngine respond(
                    content = """{"token":"tok_lbl","privatetoken":null}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
            val form = (request.body as FormDataContent).formData
            val payload = when (form["wsfunction"]) {
                "core_course_get_contents" -> """
                    [
                      {
                        "id": 12,
                        "name": "Laboratorium",
                        "section": 1,
                        "modules": [
                          {
                            "id": 601,
                            "name": "<table><tbody><tr><td><p>Termin</p></td><td><p>Ćwiczenie</p></td></tr><tr><td><p>1.10.2026</p></td><td><p>Wprowadzenie 1</p></td></tr></tbody></table>",
                            "modname": "label",
                            "description": null,
                            "contents": []
                          }
                        ]
                      }
                    ]
                """.trimIndent()
                else -> "{}"
            }
            respond(content = payload, status = HttpStatusCode.OK, headers = jsonHeaders())
        }

        val apiClient = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L, 1L))
        val repo = MoodleRepository(db, apiClient, secrets, clockEpochMs = { 1_764_600_000_000L })
        db.moodleQueries.upsertMoodleInstance(
            id = "rau",
            slug = "rau",
            display_name = "RAU",
            base_url = "https://platforma.polsl.pl/rau",
            user_id = 42L,
            full_name = "Jan K",
            username = "jk",
            last_synced_at = null,
        )
        secrets.put(MoodleRepository.tokenKey("rau"), "tok_lbl")

        assertFalse(repo.isCourseHtmlCacheCurrent("rau", 101L))
        val res = repo.syncCourseContents("rau", 101L)
        assertIs<SyncResult.Success>(res)
        assertTrue(repo.isCourseHtmlCacheCurrent("rau", 101L))

        val labelMod = repo.getCourseModules("rau", 101L).single()
        assertEquals("label", labelMod.modType)
        assertTrue(labelMod.description?.contains("<table>") == true)
    }
}
