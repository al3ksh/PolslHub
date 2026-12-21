package pl.polslhub.usos

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.db.createPolslHubDatabase
import pl.polslhub.demo.InMemorySecretStore
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.PlanKind
import pl.polslhub.model.SyncResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UsosRepositoryTest {

    private val tz = UsosApiClient.WARSAW_TIME_ZONE
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun loggedInSecrets(): InMemorySecretStore = InMemorySecretStore(
        mapOf(
            UsosOAuthClient.KEY_CONSUMER_KEY to "ck",
            UsosOAuthClient.KEY_CONSUMER_SECRET to "cs",
            UsosOAuthClient.KEY_ACCESS_TOKEN to "at",
            UsosOAuthClient.KEY_ACCESS_SECRET to "as",
        ),
    )

    @Test
    fun syncsSemesterSequentiallyPersistsDiffsAndPreservesOldPlanOn503() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var syncPhase = 1
        var nowMs = LocalDateTime.parse("2026-10-05T07:00:00").toInstant(tz).toEpochMilliseconds()
        val requestedTtStarts = mutableListOf<String>()

        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/terms/terms_index" -> {
                    if (syncPhase == 3) {
                        respond("Service Unavailable", HttpStatusCode.ServiceUnavailable)
                    } else {
                        respond(
                            content = """
                            [
                              {
                                "id": "2026/2027-Z",
                                "name": {"pl": "Semestr zimowy 2026/2027", "en": "Winter 2026/2027"},
                                "start_date": "2026-10-05",
                                "end_date": "2026-10-18",
                                "finish_date": "2026-10-18",
                                "order_key": 95.0,
                                "is_active": true
                              }
                            ]
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders,
                        )
                    }
                }
                "/services/tt/user" -> {
                    val start = request.url.parameters["start"] ?: ""
                    requestedTtStarts.add(start)
                    if (syncPhase == 3) {
                        respond("Service Unavailable", HttpStatusCode.ServiceUnavailable)
                    } else if (syncPhase == 1) {
                        when (start) {
                            "2026-10-05" -> respond(
                                content = """
                                [
                                  {
                                    "type": "classgroup",
                                    "start_time": "2026-10-05 10:00:00",
                                    "end_time": "2026-10-05 11:30:00",
                                    "name": {"pl": "Algorytmy - Wykład", "en": ""},
                                    "course_id": "RAU-ALG",
                                    "course_name": {"pl": "Algorytmy", "en": "Algorithms"},
                                    "classtype_name": {"pl": "Wykład", "en": "Lecture"},
                                    "group_number": 1,
                                    "building_name": {"pl": "AEiI", "en": ""},
                                    "room_number": "123",
                                    "lecturer_ids": [10],
                                    "unit_id": "u-alg",
                                    "frequency": "every_week"
                                  }
                                ]
                                """.trimIndent(),
                                status = HttpStatusCode.OK,
                                headers = jsonHeaders,
                            )
                            else -> respond(
                                content = """
                                [
                                  {
                                    "type": "classgroup",
                                    "start_time": "2026-10-12 10:00:00",
                                    "end_time": "2026-10-12 11:30:00",
                                    "name": {"pl": "Algorytmy - Wykład", "en": ""},
                                    "course_id": "RAU-ALG",
                                    "course_name": {"pl": "Algorytmy", "en": "Algorithms"},
                                    "classtype_name": {"pl": "Wykład", "en": "Lecture"},
                                    "group_number": 1,
                                    "building_name": {"pl": "AEiI", "en": ""},
                                    "room_number": "123",
                                    "lecturer_ids": [10],
                                    "unit_id": "u-alg",
                                    "frequency": "every_week"
                                  }
                                ]
                                """.trimIndent(),
                                status = HttpStatusCode.OK,
                                headers = jsonHeaders,
                            )
                        }
                    } else {
                        // Phase 2: Week 1 room changed 123 -> 204, Week 2 added lab
                        when (start) {
                            "2026-10-05" -> respond(
                                content = """
                                [
                                  {
                                    "type": "classgroup",
                                    "start_time": "2026-10-05 10:00:00",
                                    "end_time": "2026-10-05 11:30:00",
                                    "name": {"pl": "Algorytmy - Wykład", "en": ""},
                                    "course_id": "RAU-ALG",
                                    "course_name": {"pl": "Algorytmy", "en": "Algorithms"},
                                    "classtype_name": {"pl": "Wykład", "en": "Lecture"},
                                    "group_number": 1,
                                    "building_name": {"pl": "AEiI", "en": ""},
                                    "room_number": "204",
                                    "lecturer_ids": [10],
                                    "unit_id": "u-alg",
                                    "frequency": "every_week"
                                  }
                                ]
                                """.trimIndent(),
                                status = HttpStatusCode.OK,
                                headers = jsonHeaders,
                            )
                            else -> respond(
                                content = """
                                [
                                  {
                                    "type": "classgroup",
                                    "start_time": "2026-10-12 10:00:00",
                                    "end_time": "2026-10-12 11:30:00",
                                    "name": {"pl": "Algorytmy - Wykład", "en": ""},
                                    "course_id": "RAU-ALG",
                                    "course_name": {"pl": "Algorytmy", "en": "Algorithms"},
                                    "classtype_name": {"pl": "Wykład", "en": "Lecture"},
                                    "group_number": 1,
                                    "building_name": {"pl": "AEiI", "en": ""},
                                    "room_number": "123",
                                    "lecturer_ids": [10],
                                    "unit_id": "u-alg",
                                    "frequency": "every_week"
                                  },
                                  {
                                    "type": "classgroup2",
                                    "start_time": "2026-10-13 12:00:00",
                                    "end_time": "2026-10-13 13:30:00",
                                    "name": {"pl": "Bazy danych", "en": ""},
                                    "course_id": "RAU-BD",
                                    "course_name": {"pl": "Bazy danych", "en": "Databases"},
                                    "classtype_name": {"pl": "Laboratorium", "en": "Lab"},
                                    "group_number": 2,
                                    "building_name": {},
                                    "room_number": "",
                                    "lecturer_ids": [11],
                                    "unit_id": "u-bd"
                                  }
                                ]
                                """.trimIndent(),
                                status = HttpStatusCode.OK,
                                headers = jsonHeaders,
                            )
                        }
                    }
                }
                "/services/users/users" -> respond(
                    content = """
                    {
                      "10": {"id": "10", "first_name": "Jan", "last_name": "Kowalski", "titles": {"before": "dr inż.", "after": null}},
                      "11": {"id": "11", "first_name": "Anna", "last_name": "Nowak", "titles": {"before": "mgr", "after": null}}
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(1L, 1L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        val defaultPlan = repo.ensureDefaultPlan()
        assertEquals("Mój plan", defaultPlan.name)
        assertTrue(defaultPlan.isActive)

        // Phase 1: Initial semester sync (2 weeks: 2026-10-05 and 2026-10-12)
        val res1 = repo.syncActivePlan()
        assertIs<SyncResult.Success>(res1)
        assertEquals(2, res1.itemsUpdated)
        assertEquals(listOf("2026-10-05", "2026-10-12"), requestedTtStarts)

        val day1Lessons = repo.getLessonsForDay(defaultPlan.id, LocalDate(2026, 10, 5))
        assertEquals(1, day1Lessons.size)
        assertEquals("123", day1Lessons[0].room)
        assertEquals("dr inż. Jan Kowalski", day1Lessons[0].lecturers)
        assertEquals(0L, repo.getUnseenChangesCount()) // Initial sync does not spam changes

        // Phase 2: Re-sync with room change + added lab
        syncPhase = 2
        nowMs += 3_600_000L
        val res2 = repo.syncActivePlan()
        assertIs<SyncResult.Success>(res2)
        assertEquals(3, res2.itemsUpdated)
        assertEquals(2L, repo.getUnseenChangesCount())

        val changes = repo.getChangesByPlan(defaultPlan.id)
        assertTrue(changes.any { it.kind == ChangeKind.ROOM && it.summary.contains("123 → 204") })
        assertTrue(changes.any { it.kind == ChangeKind.ADDED && it.summary.contains("Bazy danych") })

        repo.markAllChangesSeen()
        assertEquals(0L, repo.getUnseenChangesCount())

        // Phase 3: 503 failure must leave existing 3 lessons & lastSyncedAt untouched!
        val syncedAtBeforeError = repo.getActivePlan()?.lastSyncedAtEpochMs
        assertNotNull(syncedAtBeforeError)
        syncPhase = 3
        nowMs += 3_600_000L
        val res3 = repo.syncActivePlan()
        assertIs<SyncResult.Error>(res3)
        assertTrue(res3.isNetworkOrServerError)

        assertEquals(3, repo.getLessonsForPlan(defaultPlan.id).size)
        assertEquals(syncedAtBeforeError, repo.getActivePlan()?.lastSyncedAtEpochMs)
        assertEquals("204", repo.getLessonsForDay(defaultPlan.id, LocalDate(2026, 10, 5))[0].room)
    }

    @Test
    fun syncsGradesWithCourseResolutionAndDetectsNewGrades() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var includeSecondGrade = false
        var nowMs = 1_790_000_000_000L

        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/terms/terms_index" -> respond(
                    content = """[{"id":"2026/2027-Z","name":{"pl":"Semestr zimowy 2026/2027","en":"Winter"},"order_key":95.0,"is_active":true}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/grades/latest" -> respond(
                    content = """
                    [
                      {
                        "value_symbol": "5.0",
                        "passes": true,
                        "value_description": {"pl": "bardzo dobry", "en": "very good"},
                        "exam_id": "EX-1",
                        "exam_session_number": 1,
                        "counts_into_average": true,
                        "grade_type_id": "2-5",
                        "date_modified": "2026-11-20 12:00:00",
                        "course_edition": {"course_id": "C-1", "course_name": {"pl": "Algorytmy", "en": "Algorithms"}, "term_id": "2026/2027-Z"}
                      }
                    ]
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/grades/terms2" -> {
                    val secondEntry = if (includeSecondGrade) {
                        """
                        ,
                        "C-2": {
                          "course_grades": [
                            {
                              "1": {
                                "value_symbol": "4.0",
                                "passes": true,
                                "value_description": {"pl": "dobry", "en": "good"},
                                "exam_id": "EX-2",
                                "exam_session_number": 1,
                                "counts_into_average": true,
                                "grade_type_id": "2-5",
                                "date_modified": "2026-11-28 15:00:00"
                              }
                            }
                          ],
                          "course_units_grades": {}
                        }
                        """.trimIndent()
                    } else {
                        ""
                    }
                    respond(
                        content = """
                        {
                          "2026/2027-Z": {
                            "C-1": {
                              "course_grades": [
                                {
                                  "1": {
                                    "value_symbol": "5.0",
                                    "passes": true,
                                    "value_description": {"pl": "bardzo dobry", "en": "very good"},
                                    "exam_id": "EX-1",
                                    "exam_session_number": 1,
                                    "counts_into_average": true,
                                    "grade_type_id": "2-5",
                                    "date_modified": "2026-11-20 12:00:00"
                                  }
                                }
                              ],
                              "course_units_grades": {}
                            }
                            $secondEntry
                          }
                        }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders,
                    )
                }
                "/services/courses/courses" -> respond(
                    content = """{"C-2":{"id":"C-2","name":{"pl":"Matematyka dyskretna","en":"Discrete Math"}}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        val first = repo.syncGrades()
        assertIs<SyncResult.Success>(first.syncResult)
        assertEquals(1, first.totalGradesCount)
        assertEquals(1, first.newGradesCount)
        assertEquals(1L, repo.getNewGradesCount())

        repo.markAllGradesSeen()
        assertEquals(0L, repo.getNewGradesCount())

        // Re-sync unchanged -> 0 new grades
        nowMs += 60_000L
        val second = repo.syncGrades()
        assertEquals(1, second.totalGradesCount)
        assertEquals(0, second.newGradesCount)

        // Add C-2 grade -> 1 new grade with resolved course name
        includeSecondGrade = true
        nowMs += 60_000L
        val third = repo.syncGrades()
        assertEquals(2, third.totalGradesCount)
        assertEquals(1, third.newGradesCount)

        val grades = repo.getGradesByTerm("2026/2027-Z")
        assertEquals(2, grades.size)
        val c2 = grades.first { it.courseId == "C-2" }
        assertEquals("Matematyka dyskretna", c2.courseName)
        assertTrue(c2.isNew)
    }

    @Test
    fun supportsMultiplePlansLecturerRoomGroupAndSwitching() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/terms/terms_index" -> respond(
                    content = """[{"id":"2026/2027-Z","start_date":"2026-10-05","end_date":"2026-10-05","is_active":true}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/tt/staff" -> respond(
                    content = """[{"type":"classgroup","start_time":"2026-10-05 08:00:00","end_time":"2026-10-05 09:30:00","course_id":"C1","course_name":{"pl":"Analiza"},"classtype_name":{"pl":"Wykład"},"group_number":1}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond("[]", HttpStatusCode.OK, headers = jsonHeaders)
            }
        }
        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth)

        val me = repo.ensureDefaultPlan()
        val lecturer = repo.addLecturerPlan("77", "dr Kowalski", activate = true)
        val room = repo.addRoomPlan("101", "Sala 104B", activate = false)
        val group = repo.addGroupPlan("u-1", 3, "Grupa 3", activate = false)

        assertEquals(lecturer.id, repo.getActivePlan()?.id)
        assertEquals(4, repo.getAllPlans().size)

        val syncRes = repo.syncActivePlan()
        assertIs<SyncResult.Success>(syncRes)
        assertEquals(1, repo.getLessonsForPlan(lecturer.id).size)

        repo.setActivePlan(me.id)
        assertEquals(PlanKind.ME, repo.getActivePlan()?.kind)

        repo.deletePlan(room.id)
        repo.deletePlan(group.id)
        assertEquals(2, repo.getAllPlans().size)
    }

    @Test
    fun excludesFuturePrecreatedActiveSemestersAndSyncsCurrentAndPastGradesEvenIfLatestFails() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        // 2026-11-28 12:00:00 Europe/Warsaw
        val nowMs = LocalDateTime.parse("2026-11-28T12:00:00").toInstant(tz).toEpochMilliseconds()
        val requestedTermIds = mutableListOf<String>()

        val polslRealStyleSemestersJson = """
            [
              {"id":"2029/2030-L","name":{"pl":"Semestr letni 2029/2030"},"start_date":"2030-02-23","end_date":"2030-09-30","order_key":105.0,"is_active":true},
              {"id":"2029/2030-Z","name":{"pl":"Semestr zimowy 2029/2030"},"start_date":"2029-10-01","end_date":"2030-02-22","order_key":104.0,"is_active":true},
              {"id":"2028/2029-L","name":{"pl":"Semestr letni 2028/2029"},"start_date":"2029-02-23","end_date":"2029-09-30","order_key":102.0,"is_active":true},
              {"id":"2028/2029-Z","name":{"pl":"Semestr zimowy 2028/2029"},"start_date":"2028-10-01","end_date":"2029-02-22","order_key":101.0,"is_active":true},
              {"id":"2027/2028-L","name":{"pl":"Semestr letni 2027/2028"},"start_date":"2028-02-23","end_date":"2028-09-30","order_key":99.0,"is_active":true},
              {"id":"2027/2028-Z","name":{"pl":"Semestr zimowy 2027/2028"},"start_date":"2027-10-01","end_date":"2028-02-22","order_key":98.0,"is_active":true},
              {"id":"2026/2027-L","name":{"pl":"Semestr letni 2026/2027"},"start_date":"2027-02-22","end_date":"2027-09-30","order_key":96.0,"is_active":true},
              {"id":"2026/2027-Z","name":{"pl":"Semestr zimowy 2026/2027"},"start_date":"2026-10-01","end_date":"2027-02-21","order_key":95.0,"is_active":true},
              {"id":"2025/2026-L","name":{"pl":"Semestr letni 2025/2026"},"start_date":"2026-02-23","end_date":"2026-09-30","order_key":93.0,"is_active":false},
              {"id":"2025/2026-Z","name":{"pl":"Semestr zimowy 2025/2026"},"start_date":"2025-10-01","end_date":"2026-02-22","order_key":92.0,"is_active":false}
            ]
        """.trimIndent()

        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/terms/terms_index" -> respond(
                    content = polslRealStyleSemestersJson,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/grades/latest" -> respond(
                    content = """{"message":"Temporary failure","error":"internal"}""",
                    status = HttpStatusCode.InternalServerError,
                    headers = jsonHeaders,
                )
                "/services/grades/terms2" -> {
                    val termParam = request.url.parameters["term_ids"].orEmpty()
                    requestedTermIds += termParam.split("|").filter { it.isNotBlank() }
                    respond(
                        content = """
                        {
                          "2026/2027-Z": {
                            "C-CURR": {
                              "course_grades": [
                                {
                                  "1": {
                                    "value_symbol": "4.5",
                                    "passes": true,
                                    "value_description": {"pl": "dobry plus"},
                                    "exam_id": "EX-CURR",
                                    "exam_session_number": 1,
                                    "date_modified": "2026-11-20 10:00:00"
                                  },
                                  "2": null
                                }
                              ],
                              "course_units_grades": {}
                            }
                          },
                          "2025/2026-L": {
                            "C-PAST": {
                              "course_grades": [],
                              "course_units_grades": {
                                "U-1": [
                                  {
                                    "1": {
                                      "value_symbol": "5.0",
                                      "passes": true,
                                      "value_description": {"pl": "bardzo dobry"},
                                      "exam_id": "EX-PAST",
                                      "exam_session_number": 1,
                                      "date_modified": "2026-06-25 14:00:00"
                                    }
                                  }
                                ]
                              }
                            }
                          },
                          "2025/2026-Z": null
                        }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders,
                    )
                }
                "/services/courses/courses" -> respond(
                    content = """
                    {
                      "C-CURR": {"id":"C-CURR","name":{"pl":"Sieci Komputerowe"}},
                      "C-PAST": {"id":"C-PAST","name":{"pl":"Analiza Matematyczna"}}
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        val result = repo.syncGrades()
        // Future semesters 2029/2030-L .. 2026/2027-L MUST be excluded; only started semesters fetched
        assertEquals(listOf("2026/2027-Z", "2025/2026-L", "2025/2026-Z"), requestedTermIds)

        // Even though /services/grades/latest returned 500, /services/grades/terms2 succeeded as Partial
        assertIs<SyncResult.Partial>(result.syncResult)
        assertEquals(2, result.totalGradesCount)

        val allStored = repo.getAllGrades()
        assertEquals(2, allStored.size)
        assertTrue(allStored.any { it.termId == "2026/2027-Z" && it.courseName == "Sieci Komputerowe" && it.valueSymbol == "4.5" })
        assertTrue(allStored.any { it.termId == "2025/2026-L" && it.courseName == "Analiza Matematyczna" && it.valueSymbol == "5.0" })
    }

    @Test
    fun syncGradesPersistsCourseEctsEvenWhenCourseNameAlreadyKnown() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val nowMs = 1_790_000_000_000L
        var requestedCourseIds: List<String> = emptyList()

        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/terms/terms_index" -> respond(
                    content = """[{"id":"2026/2027-Z","name":{"pl":"Semestr zimowy"},"order_key":95.0,"is_active":true}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/grades/latest" -> respond(
                    content = """
                    [
                      {
                        "value_symbol": "5.0",
                        "passes": true,
                        "exam_id": "EX-1",
                        "exam_session_number": 1,
                        "course_edition": {"course_id": "C-1", "course_name": {"pl": "Algorytmy"}, "term_id": "2026/2027-Z"}
                      }
                    ]
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/grades/terms2" -> respond(
                    content = """{"2026/2027-Z":{}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/courses/courses" -> {
                    requestedCourseIds = request.url.parameters["course_ids"].orEmpty().split("|").filter { it.isNotBlank() }
                    respond(
                        content = """{"C-1":{"id":"C-1","name":{"pl":"Algorytmy"},"ects_credits_simplified":6}}""",
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders,
                    )
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        val result = repo.syncGrades()
        assertIs<SyncResult.Success>(result.syncResult)
        assertEquals(listOf("C-1"), requestedCourseIds)
        val stored = repo.getAllGrades().single()
        assertEquals(6.0, stored.ects)
    }

    @Test
    fun syncCrstestsPersistsNodesAndPointsExcludesFutureTermsAndPreservesCacheOnFailure() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val nowMs = LocalDateTime.parse("2026-11-28T12:00:00").toInstant(tz).toEpochMilliseconds()
        var failNetwork = false

        val engine = MockEngine { request ->
            if (failNetwork) {
                return@MockEngine respond("Service Unavailable", HttpStatusCode.ServiceUnavailable)
            }
            when (request.url.encodedPath) {
                "/services/crstests/participant" -> respond(
                    content = """
                    {
                      "tests": {
                        "2029/2030-Z": [
                          {"node_id": 9999, "name": {"pl": "Future Test"}, "course_edition": {"course_id": "FUT", "course_name": {"pl": "Future"}, "term_id": "2029/2030-Z"}}
                        ],
                        "2026/2027-Z": [
                          {"node_id": 100, "name": {"pl": "Algorytmy - Lab"}, "course_edition": {"course_id": "INF-1", "course_name": {"pl": "Algorytmy"}, "term_id": "2026/2027-Z"}}
                        ]
                      },
                      "terms": {
                        "2029/2030-Z": {"id":"2029/2030-Z","name":{"pl":"Przyszły"},"start_date":"2029-10-01","order_key":104.0,"is_active":true},
                        "2026/2027-Z": {"id":"2026/2027-Z","name":{"pl":"Semestr zimowy 2026/2027"},"start_date":"2026-10-01","order_key":95.0,"is_active":true}
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/crstests/node2" -> respond(
                    content = """
                    {
                      "id": 100,
                      "parent_id": null,
                      "order": 0,
                      "name": {"pl": "Algorytmy - Lab"},
                      "type": "root",
                      "subnodes_deep": [
                        {
                          "id": 101,
                          "parent_id": 100,
                          "order": 1,
                          "name": {"pl": "Kolokwium 1"},
                          "type": "task",
                          "task_node_details": {"points_max": 20}
                        }
                      ]
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/crstests/user_points" -> respond(
                    content = """
                    [
                      {"node_id": 100, "points": 17.5, "comment": null, "last_changed": "2026-11-28 10:00:00"},
                      {"node_id": 101, "points": 17.5, "comment": "Dobra robota", "last_changed": "2026-11-28 10:00:00"}
                    ]
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        val res = repo.syncCrstests()
        assertIs<SyncResult.Success>(res.syncResult)
        assertEquals(false, res.missingScope)
        assertEquals(2, res.totalNodesCount)

        val nodes = repo.getAllTestNodes()
        assertEquals(2, nodes.size)
        assertTrue(nodes.none { it.termId == "2029/2030-Z" })
        val task = nodes.first { it.id == "101" }
        assertEquals("100", task.parentId)
        assertEquals(17.5, task.points)
        assertEquals(20.0, task.maxPoints)
        assertEquals("Dobra robota", task.comment)

        // Network failure preserves existing cached rows
        failNetwork = true
        val errRes = repo.syncCrstests()
        assertIs<SyncResult.Error>(errRes.syncResult)
        assertEquals(2, repo.getAllTestNodes().size)
    }

    @Test
    fun syncCrstestsHandlesScopeMissingWithoutClearingOAuthTokens() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val secrets = loggedInSecrets()
        val engine = MockEngine {
            respond(
                content = """{"message":"Scope crstests is missing","error":"method_forbidden","reason":"scope_missing","missing_scopes":["crstests"]}""",
                status = HttpStatusCode.BadRequest,
                headers = jsonHeaders,
            )
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, secrets)
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth)

        val res = repo.syncCrstests()
        assertTrue(res.missingScope)
        assertEquals(0, res.totalNodesCount)
        val authReq = assertIs<SyncResult.AuthRequired>(res.syncResult)
        assertEquals("usos_crstests", authReq.provider)
        // OAuth tokens MUST remain intact so the user isn't logged out
        assertTrue(oauth.isLoggedIn())
        assertNotNull(secrets.get(UsosOAuthClient.KEY_ACCESS_TOKEN))
    }

    @Test
    fun syncCrstestsQueriesUserPointsPerTreeEnrichesPrimaryOnlyNodesAndFetchesGrades() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val nowMs = LocalDateTime.parse("2026-11-28T12:00:00").toInstant(tz).toEpochMilliseconds()
        val userPointsCalls = mutableListOf<List<String>>()
        val userGradesCalls = mutableListOf<List<String>>()

        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/crstests/participant" -> respond(
                    content = """
                    {
                      "tests": {
                        "2026/2027-Z": {
                          "100": {"node_id": 100, "name": {"pl": "Algorytmy"}, "course_edition": {"course_id": "INF-1", "course_name": {"pl": "Algorytmy"}, "term_id": "2026/2027-Z"}},
                          "200": {"node_id": 200, "name": {"pl": "Fizyka"}, "course_edition": {"course_id": "FIZ-1", "course_name": {"pl": "Fizyka"}, "term_id": "2026/2027-Z"}}
                        }
                      },
                      "terms": {
                        "2026/2027-Z": {"id":"2026/2027-Z","name":{"pl":"Semestr zimowy 2026/2027"},"start_date":"2026-10-01","order_key":95.0,"is_active":true}
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/crstests/node2" -> {
                    val nodeId = request.url.parameters["node_id"]
                    val fields = request.url.parameters["fields"].orEmpty()
                    when {
                        fields.contains("task_node_details") && nodeId == "101" -> respond(
                            content = """{"id":101,"type":"task","task_node_details":{"points_max":30.0}}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders,
                        )
                        fields.contains("task_node_details") && nodeId == "201" -> respond(
                            content = """{"id":201,"type":"task","task_node_details":{"points_max":10.0}}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders,
                        )
                        nodeId == "100" -> respond(
                            content = """{"id":100,"parent_id":null,"order":0,"name":{"pl":"Algorytmy"},"type":"root","subnodes_deep":[{"id":101,"parent_id":100,"order":1,"name":{"pl":"Kolokwium 1"},"type":"task"},{"id":102,"parent_id":100,"order":2,"name":{"pl":"Ocena"},"type":"grade"}]}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders,
                        )
                        nodeId == "200" -> respond(
                            content = """{"id":200,"parent_id":null,"order":0,"name":{"pl":"Fizyka"},"type":"root","subnodes_deep":[{"id":201,"parent_id":200,"order":1,"name":{"pl":"Lab 1"},"type":"task"}]}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders,
                        )
                        else -> respond("Not found", HttpStatusCode.NotFound)
                    }
                }
                "/services/crstests/user_points" -> {
                    val ids = request.url.parameters["node_ids"].orEmpty().split("|").filter { it.isNotBlank() }
                    userPointsCalls.add(ids)
                    // Enforce live USOS rule: all node_ids must belong to a single tree
                    val hasTree1 = ids.any { it.startsWith("1") }
                    val hasTree2 = ids.any { it.startsWith("2") }
                    if (hasTree1 && hasTree2) {
                        respond("""{"message":"Nodes belong to different trees"}""", HttpStatusCode.BadRequest, jsonHeaders)
                    } else if (hasTree1) {
                        respond("""{"101":{"points":24.0,"comment":"Super"}}""", HttpStatusCode.OK, jsonHeaders)
                    } else {
                        respond("""{"201":{"points":9.0}}""", HttpStatusCode.OK, jsonHeaders)
                    }
                }
                "/services/crstests/user_grades" -> {
                    val ids = request.url.parameters["node_ids"].orEmpty().split("|").filter { it.isNotBlank() }
                    userGradesCalls.add(ids)
                    respond("""{"102":{"value_symbol":"4.5"}}""", HttpStatusCode.OK, jsonHeaders)
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        val res = repo.syncCrstests()
        assertIs<SyncResult.Success>(res.syncResult)
        assertEquals(2, userPointsCalls.size)
        assertEquals(listOf(listOf("102")), userGradesCalls)

        val nodesById = repo.getAllTestNodes().associateBy { it.id }
        assertEquals(24.0, nodesById["101"]?.points)
        assertEquals(30.0, nodesById["101"]?.maxPoints)
        assertEquals("4.5", nodesById["102"]?.gradeSymbol)
        assertEquals(9.0, nodesById["201"]?.points)
        assertEquals(10.0, nodesById["201"]?.maxPoints)
    }
    @Test
    fun windowedDailySyncFetchesOnlyComingWeekAndKeepsLaterLessons() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var room = "123"
        val nowMs = LocalDateTime.parse("2026-10-05T07:00:00").toInstant(tz).toEpochMilliseconds()
        val ttRequests = mutableListOf<String>()
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/terms/terms_index" -> respond(
                    content = """[{"id":"2026/2027-Z","name":{"pl":"Z","en":"W"},"start_date":"2026-10-05","end_date":"2026-10-18","finish_date":"2026-10-18","order_key":95.0,"is_active":true}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/tt/user" -> {
                    val start = request.url.parameters["start"] ?: ""
                    ttRequests.add("$start/${request.url.parameters["days"]}")
                    val body = if (start == "2026-10-05") "[{\"type\":\"classgroup\",\"start_time\":\"2026-10-05 10:00:00\",\"end_time\":\"2026-10-05 11:30:00\",\"name\":{\"pl\":\"Algorytmy - Wykład\",\"en\":\"\"},\"course_id\":\"RAU-ALG\",\"course_name\":{\"pl\":\"Algorytmy\",\"en\":\"Algorithms\"},\"classtype_name\":{\"pl\":\"Wykład\",\"en\":\"Lecture\"},\"group_number\":1,\"building_name\":{\"pl\":\"AEiI\",\"en\":\"\"},\"room_number\":\"${room}\",\"lecturer_ids\":[10],\"unit_id\":\"u-alg\",\"frequency\":\"every_week\"}]" else "[{\"type\":\"classgroup\",\"start_time\":\"2026-10-12 10:00:00\",\"end_time\":\"2026-10-12 11:30:00\",\"name\":{\"pl\":\"Algorytmy - Wykład\",\"en\":\"\"},\"course_id\":\"RAU-ALG\",\"course_name\":{\"pl\":\"Algorytmy\",\"en\":\"Algorithms\"},\"classtype_name\":{\"pl\":\"Wykład\",\"en\":\"Lecture\"},\"group_number\":1,\"building_name\":{\"pl\":\"AEiI\",\"en\":\"\"},\"room_number\":\"123\",\"lecturer_ids\":[10],\"unit_id\":\"u-alg\",\"frequency\":\"every_week\"}]"
                    respond(body, HttpStatusCode.OK, jsonHeaders)
                }
                "/services/users/users" -> respond(
                    content = """{"10":{"id":"10","first_name":"Jan","last_name":"Kowalski","titles":{"before":"dr inż.","after":null}}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }
        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(1L, 1L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })
        val plan = repo.ensureDefaultPlan()

        assertIs<SyncResult.Success>(repo.syncPlan(plan.id))
        assertEquals(2, repo.getLessonsForPlan(plan.id).size)

        room = "204"
        ttRequests.clear()
        val res = repo.syncPlan(plan.id, windowDays = 7)
        assertIs<SyncResult.Success>(res)
        // One timetable request for the coming week, no semester lookup.
        assertEquals(listOf("2026-10-05/7"), ttRequests)
        assertEquals(2, repo.getLessonsForPlan(plan.id).size)
        assertEquals("204", repo.getLessonsForDay(plan.id, LocalDate(2026, 10, 5))[0].room)
        assertEquals("123", repo.getLessonsForDay(plan.id, LocalDate(2026, 10, 12))[0].room)
        val changes = repo.getChangesByPlan(plan.id)
        assertEquals(1, changes.size)
        assertEquals(ChangeKind.ROOM, changes[0].kind)
    }

    @Test
    fun lightCheckRunsAtHourlySlotsWithQuietNight() {
        fun at(iso: String) = LocalDateTime.parse(iso).toInstant(tz).toEpochMilliseconds()
        fun next(iso: String) = pl.polslhub.platform.BackgroundSyncRegistry.millisUntilNextLightCheck(at(iso), jitterMs = 0L, backoffUntilMs = 0L)
        assertEquals(60L * 60_000L, next("2026-12-01T19:00:00"))
        assertEquals(30L * 60_000L, next("2026-12-01T19:30:00"))
        assertEquals(6L * 3_600_000L, next("2026-12-02T00:00:00"))
        assertEquals(30L * 60_000L, next("2026-12-01T07:30:00"))
    }

    @Test
    fun syncCrstestsPreservesStoredPointsAndGradesOnPartialApiFailure() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val nowMs = LocalDateTime.parse("2026-11-28T12:00:00").toInstant(tz).toEpochMilliseconds()
        var failPointsAndGrades = false

        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/crstests/participant" -> respond(
                    content = """
                    {
                      "tests": {
                        "2026/2027-Z": {
                          "100": {"node_id": 100, "name": {"pl": "Algorytmy"}, "course_edition": {"course_id": "INF-1", "course_name": {"pl": "Algorytmy"}, "term_id": "2026/2027-Z"}}
                        }
                      },
                      "terms": {
                        "2026/2027-Z": {"id":"2026/2027-Z","name":{"pl":"Semestr zimowy 2026/2027"},"start_date":"2026-10-01","order_key":95.0,"is_active":true}
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/crstests/node2" -> respond(
                    content = """{"id":100,"parent_id":null,"order":0,"name":{"pl":"Algorytmy"},"type":"root","subnodes_deep":[{"id":101,"parent_id":100,"order":1,"name":{"pl":"Kolokwium 1"},"type":"task","points_max":30.0},{"id":102,"parent_id":100,"order":2,"name":{"pl":"Ocena"},"type":"grade"}]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/crstests/user_points" -> if (failPointsAndGrades) {
                    respond("""{"message":"Bad request"}""", HttpStatusCode.BadRequest, jsonHeaders)
                } else {
                    respond("""{"101":{"points":24.0,"comment":"OK"}}""", HttpStatusCode.OK, jsonHeaders)
                }
                "/services/crstests/user_grades" -> if (failPointsAndGrades) {
                    respond("""{"message":"Bad request"}""", HttpStatusCode.BadRequest, jsonHeaders)
                } else {
                    respond("""{"102":{"value_symbol":"4.5","comment":"Zaliczone"}}""", HttpStatusCode.OK, jsonHeaders)
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        assertIs<SyncResult.Success>(repo.syncCrstests().syncResult)
        assertEquals(24.0, repo.getAllTestNodes().first { it.id == "101" }.points)
        assertEquals("4.5", repo.getAllTestNodes().first { it.id == "102" }.gradeSymbol)

        failPointsAndGrades = true
        val partialRes = repo.syncCrstests()
        assertIs<SyncResult.Partial>(partialRes.syncResult)
        val after = repo.getAllTestNodes().associateBy { it.id }
        assertEquals(24.0, after["101"]?.points)
        assertEquals("OK", after["101"]?.comment)
        assertEquals("4.5", after["102"]?.gradeSymbol)
        assertEquals("Zaliczone", after["102"]?.comment)
    }

    @Test
    fun lightCheckCrstestsPropagatesFailureForNewRootsAndOrdersTermsChronologically() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val nowMs = LocalDateTime.parse("2026-11-28T12:00:00").toInstant(tz).toEpochMilliseconds()

        // Seed 3 terms where alphabetical descending picks 2025/2026-Z over 2025/2026-L (wrong).
        for ((rootId, termId) in listOf("10" to "2025/2026-Z", "20" to "2025/2026-L", "30" to "2026/2027-Z")) {
            db.usosTestQueries.upsertTestNode(
                id = rootId,
                root_id = rootId,
                term_id = termId,
                term_name = termId,
                course_id = "C-$rootId",
                course_name = "Course $rootId",
                parent_id = null,
                node_order = 0L,
                name = "Root $rootId",
                node_type = "root",
                points = null,
                max_points = null,
                grade_symbol = null,
                comment = null,
                last_changed = null,
                fetched_at = nowMs,
            )
        }

        val queriedRoots = mutableListOf<String>()
        var failScopeOnNewRoot = false
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/crstests/participant" -> respond(
                    content = """
                    {
                      "tests": {
                        "2026/2027-Z": {
                          "99": {"node_id": 99, "name": {"pl": "Nowy"}, "course_edition": {"course_id": "NEW", "course_name": {"pl": "Nowy"}, "term_id": "2026/2027-Z"}}
                        }
                      },
                      "terms": {
                        "2026/2027-Z": {"id":"2026/2027-Z","name":{"pl":"Z"},"start_date":"2026-10-01","order_key":95.0,"is_active":true}
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "/services/crstests/node2" -> if (failScopeOnNewRoot) {
                    respond(
                        """{"message":"Scope crstests is missing","error":"method_forbidden","reason":"scope_missing","missing_scopes":["crstests"]}""",
                        HttpStatusCode.BadRequest,
                        jsonHeaders,
                    )
                } else {
                    respond("""{"id":99,"type":"root","name":{"pl":"Nowy"}}""", HttpStatusCode.OK, jsonHeaders)
                }
                "/services/crstests/user_points" -> {
                    val ids = request.url.parameters["node_ids"].orEmpty()
                    queriedRoots += ids
                    respond("{}", HttpStatusCode.OK, jsonHeaders)
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, loggedInSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))
        val repo = UsosRepository(db, api, oauth, clockMillis = { nowMs })

        val chronoRes = repo.lightCheckCrstests(discoverNewRoots = false)
        assertIs<SyncResult.Success>(chronoRes.syncResult)
        assertEquals(listOf("30", "20"), queriedRoots, "Chronological top-2 must pick 2026/2027-Z and 2025/2026-L")

        failScopeOnNewRoot = true
        val scopeRes = repo.lightCheckCrstests(discoverNewRoots = true)
        assertTrue(scopeRes.missingScope, "New-root scope failure must propagate instead of returning Success")
        assertIs<SyncResult.AuthRequired>(scopeRes.syncResult)
    }
}
