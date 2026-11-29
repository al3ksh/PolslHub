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
import pl.polslhub.platform.SecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FakeSecretStore(
    initial: Map<String, String> = emptyMap(),
) : SecretStore {
    private val map = LinkedHashMap<String, String>(initial)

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

class UsosApiClientTest {

    private fun defaultSecrets(): FakeSecretStore = FakeSecretStore(
        mapOf(
            UsosOAuthClient.KEY_CONSUMER_KEY to "test_consumer_key",
            UsosOAuthClient.KEY_CONSUMER_SECRET to "test_consumer_secret",
            UsosOAuthClient.KEY_ACCESS_TOKEN to "test_access_token",
            UsosOAuthClient.KEY_ACCESS_SECRET to "test_access_secret",
        ),
    )

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    @Test
    fun parsesRealisticTimetableWithEmptyBuildingRoomAndExamEntry() = runTest {
        val engine = MockEngine { request ->
            assertEquals("usosapi.polsl.pl", request.url.host)
            assertEquals("/services/tt/user", request.url.encodedPath)
            assertTrue(request.headers[HttpHeaders.Authorization]?.startsWith("OAuth ") == true)

            respond(
                content = """
                [
                  {
                    "type": "classgroup",
                    "start_time": "2026-10-05 08:15:00",
                    "end_time": "2026-10-05 09:45:00",
                    "name": {"pl": "Algorytmy i struktury danych - Wykład", "en": "Algorithms - Lecture"},
                    "course_id": "RAU-INF-101",
                    "course_name": {"pl": "Algorytmy i struktury danych", "en": "Algorithms"},
                    "classtype_name": {"pl": "Wykład", "en": "Lecture"},
                    "group_number": 1,
                    "building_id": "AEI",
                    "building_name": {"pl": "Wydział AEiI", "en": ""},
                    "room_id": "123",
                    "room_number": "123",
                    "lecturer_ids": [101, 102],
                    "unit_id": "u-101",
                    "frequency": "every_week"
                  },
                  {
                    "type": "classgroup2",
                    "start_time": "2026-10-05 10:00:00",
                    "end_time": "2026-10-05 11:30:00",
                    "name": {"pl": "Bazy danych - Laboratorium", "en": ""},
                    "course_id": "RAU-INF-202",
                    "course_name": {"pl": "Bazy danych", "en": "Databases"},
                    "classtype_name": {"pl": "Laboratorium", "en": "Lab"},
                    "group_number": 3,
                    "building_name": {},
                    "room_number": "",
                    "lecturer_ids": [],
                    "unit_id": "u-202"
                  },
                  {
                    "type": "exam",
                    "start_time": "2027-02-01 09:00:00",
                    "end_time": "2027-02-01 11:00:00",
                    "name": {"pl": "Egzamin z Algorytmów", "en": "Algorithms Exam"},
                    "course_id": "RAU-INF-101",
                    "course_name": {"pl": "Algorytmy i struktury danych", "en": "Algorithms"},
                    "group_number": 1,
                    "slot_number": 1,
                    "building_name": {"pl": "Centrum Nowych Technologii", "en": ""},
                    "room_number": "A"
                  }
                ]
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, defaultSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))

        val items = api.getUserTimetable(LocalDate(2026, 10, 5), days = 7)
        assertEquals(3, items.size)

        assertEquals("classgroup", items[0].type)
        assertEquals(listOf(101, 102), items[0].lecturerIds)
        assertEquals("Wydział AEiI", items[0].buildingName?.localized())

        // Empty {} building_name and "" room_number handled safely
        assertEquals("classgroup2", items[1].type)
        assertNull(items[1].frequency)
        assertNull(items[1].buildingName?.localized())
        assertEquals("", items[1].roomNumber)

        // Exam without classtype_name or lecturer_ids
        assertEquals("exam", items[2].type)
        assertNull(items[2].classtypeName)
        assertNull(items[2].lecturerIds)
    }

    @Test
    fun retriesTwiceOn5xxAndSucceedsOnThirdAttempt() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            if (calls < 3) {
                respond("Service Unavailable", HttpStatusCode.ServiceUnavailable)
            } else {
                respond(
                    content = """[{"id":"2026/2027-Z","name":{"pl":"Semestr zimowy","en":"Winter"},"start_date":"2026-10-01","end_date":"2027-02-28","finish_date":"2027-02-28","order_key":95.0,"is_active":true}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, defaultSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(1L, 1L))

        val terms = api.getTermsIndex(activeOnly = true)
        assertEquals(3, calls)
        assertEquals(1, terms.size)
        assertEquals(95.0, terms[0].orderKey)
    }

    @Test
    fun throwsNetworkExceptionAfterExhausting5xxRetries() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            respond("Bad Gateway", HttpStatusCode.BadGateway)
        }
        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, defaultSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(1L, 1L))

        assertFailsWith<UsosNetworkException> {
            api.getUserTimetable(LocalDate(2026, 10, 5), 7)
        }
        assertEquals(3, calls)
    }

    @Test
    fun mapsHttp401AndHttp400UserMissingToUsosAuthExpiredException() = runTest {
        val engine401 = MockEngine {
            respond(
                content = """{"message":"Invalid token","error":"invalid_token"}""",
                status = HttpStatusCode.Unauthorized,
                headers = jsonHeaders(),
            )
        }
        val http401 = HttpClient(engine401)
        val api401 = UsosApiClient(http401, UsosOAuthClient(http401, defaultSecrets()), retryDelaysMs = listOf(0L, 0L))
        assertFailsWith<UsosAuthExpiredException> {
            api401.getCurrentUser()
        }

        val engine400 = MockEngine {
            respond(
                content = """{"message":"Access to method denied. Access token is required.","error":"method_forbidden","reason":"user_missing"}""",
                status = HttpStatusCode.BadRequest,
                headers = jsonHeaders(),
            )
        }
        val http400 = HttpClient(engine400)
        val api400 = UsosApiClient(http400, UsosOAuthClient(http400, FakeSecretStore(mapOf(
            UsosOAuthClient.KEY_CONSUMER_KEY to "k",
            UsosOAuthClient.KEY_CONSUMER_SECRET to "s",
        ))), retryDelaysMs = listOf(0L, 0L))

        val ex = assertFailsWith<UsosAuthExpiredException> {
            api400.getUserTimetable(LocalDate(2026, 10, 5), 7)
        }
        assertEquals("user_missing", ex.reason)
    }

    @Test
    fun parsesGradesTerms2AndSearchesTeachersAndBuildings() = runTest {
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/grades/terms2" -> respond(
                    content = """
                    {
                      "2026/2027-Z": {
                        "RAU-INF-101": {
                          "course_grades": [
                            {
                              "1": {
                                "value_symbol": "4.5",
                                "passes": true,
                                "value_description": {"pl": "dobry plus", "en": "good plus"},
                                "exam_id": "12345",
                                "exam_session_number": 1,
                                "counts_into_average": true,
                                "comment": null,
                                "grade_type_id": "2-5",
                                "date_modified": "2027-02-05 14:20:00",
                                "date_acquisition": "2027-02-05 14:20:00"
                              },
                              "2": null
                            }
                          ],
                          "course_units_grades": {}
                        }
                      },
                      "UNKNOWN_TERM": null
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/users/search2" -> respond(
                    content = """{"items":[{"user":{"id":"77","first_name":"Jan","last_name":"Kowalski","titles":{"before":"dr hab. inż.","after":"prof. PŚ"}},"match":"dr hab. inż. <b>Jan Kowalski</b>, prof. PŚ"}],"next_page":false}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/geo/building_index" -> respond(
                    content = """[{"id":"AEI","name":{"pl":"Wydział AEiI","en":"AEI"}}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/geo/building2" -> respond(
                    content = """{"id":"AEI","name":{"pl":"Wydział AEiI","en":"AEI"},"rooms":[{"id":"101","number":"104B","type":"D","capacity":30}]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, defaultSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))

        val grades = api.getGradesByTerms(listOf("2026/2027-Z", "UNKNOWN_TERM"))
        assertNull(grades["UNKNOWN_TERM"])
        val courseBlock = grades["2026/2027-Z"]?.get("RAU-INF-101")
        assertNotNull(courseBlock)
        assertEquals("4.5", courseBlock.courseGrades[0]["1"]?.valueSymbol)
        assertNull(courseBlock.courseGrades[0]["2"])

        val teachers = api.searchTeachers("Kowalski")
        assertEquals(1, teachers.size)
        assertEquals("77", teachers[0].userId)
        assertEquals("dr hab. inż. Jan Kowalski, prof. PŚ", teachers[0].displayName)
        assertEquals("dr hab. inż. Jan Kowalski, prof. PŚ", teachers[0].matchText)

        val buildings = api.getBuildingIndex()
        assertEquals("AEI", buildings[0].id)
        val b2 = api.getBuildingWithRooms("AEI")
        assertEquals("104B", b2.rooms[0].number)
    }

    @Test
    fun parsesGradesTerms2WithUsosStringBooleanFlags() = runTest {
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/grades/terms2" -> respond(
                    content = """
                    {
                      "2025/2026-L": {
                        "InfKAu>SI2ALGSTDA19": {
                          "course_grades": [
                            {
                              "1": {
                                "value_symbol": "5.0",
                                "passes": true,
                                "value_description": {"pl": "bardzo dobry", "en": "very good"},
                                "exam_id": "99001",
                                "exam_session_number": 1,
                                "counts_into_average": "T",
                                "comment": null
                              }
                            },
                            {
                              "1": {
                                "value_symbol": "zal",
                                "passes": "T",
                                "exam_id": "99002",
                                "exam_session_number": 1,
                                "counts_into_average": "N"
                              }
                            },
                            {
                              "1": {
                                "value_symbol": "2.0",
                                "passes": "N",
                                "exam_id": "99003",
                                "exam_session_number": 1,
                                "counts_into_average": null
                              }
                            }
                          ],
                          "course_units_grades": {
                            "u-1": [
                              {
                                "1": {
                                  "value_symbol": "4.0",
                                  "passes": 1,
                                  "exam_id": "99004",
                                  "counts_into_average": "1"
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, defaultSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))

        val grades = api.getGradesByTerms(listOf("2025/2026-L"))
        val block = grades["2025/2026-L"]?.get("InfKAu>SI2ALGSTDA19")
        assertNotNull(block)
        assertEquals(3, block.courseGrades.size)

        val g1 = block.courseGrades[0]["1"]
        assertNotNull(g1)
        assertEquals(true, g1.passes)
        assertEquals(true, g1.countsIntoAverage)

        val g2 = block.courseGrades[1]["1"]
        assertNotNull(g2)
        assertEquals(true, g2.passes)
        assertEquals(false, g2.countsIntoAverage)

        val g3 = block.courseGrades[2]["1"]
        assertNotNull(g3)
        assertEquals(false, g3.passes)
        assertNull(g3.countsIntoAverage)

        val u1 = block.courseUnitsGrades["u-1"]?.firstOrNull()?.get("1")
        assertNotNull(u1)
        assertEquals(true, u1.passes)
        assertEquals(true, u1.countsIntoAverage)
    }

    @Test
    fun oauthFlowExchangesTokensStoresInSecretStoreAndLogsOut() = runTest {
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/oauth/request_token" -> respond(
                    content = "oauth_token=req_tok&oauth_token_secret=req_sec&oauth_callback_confirmed=true",
                    status = HttpStatusCode.OK,
                )
                "/services/oauth/access_token" -> respond(
                    content = "oauth_token=acc_tok&oauth_token_secret=acc_sec",
                    status = HttpStatusCode.OK,
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val secrets = FakeSecretStore(
            mapOf(
                UsosOAuthClient.KEY_CONSUMER_KEY to "ck",
                UsosOAuthClient.KEY_CONSUMER_SECRET to "cs",
            ),
        )
        val oauth = UsosOAuthClient(HttpClient(engine), secrets)

        val req = oauth.fetchRequestToken(UsosOAuthClient.CALLBACK_OOB)
        assertEquals("req_tok", req.requestToken)
        assertEquals("req_sec", req.requestTokenSecret)
        assertTrue(req.callbackConfirmed)
        assertEquals(
            "https://usosapi.polsl.pl/services/oauth/authorize?oauth_token=req_tok",
            req.authorizeUrl,
        )

        val acc = oauth.exchangeAccessToken(req.requestToken, req.requestTokenSecret, "123456")
        assertEquals("acc_tok", acc.accessToken)
        assertEquals("acc_sec", acc.accessTokenSecret)
        assertTrue(oauth.isLoggedIn())

        oauth.logout(revokeOnServer = false)
        assertEquals(false, oauth.isLoggedIn())
    }

    @Test
    fun mapsHttp400ScopeMissingToUsosScopeMissingExceptionWithoutAuthExpired() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"message":"Missing scope crstests","error":"method_forbidden","reason":"scope_missing","missing_scopes":["crstests"]}""",
                status = HttpStatusCode.BadRequest,
                headers = jsonHeaders(),
            )
        }
        val http = HttpClient(engine)
        val api = UsosApiClient(http, UsosOAuthClient(http, defaultSecrets()), retryDelaysMs = listOf(0L, 0L))

        val ex = assertFailsWith<UsosScopeMissingException> {
            api.getCrstestsParticipant()
        }
        assertFalse(ex is UsosAuthExpiredException)
        assertEquals("scope_missing", ex.reason)
        assertEquals(listOf("crstests"), ex.missingScopes)
    }

    @Test
    fun parsesCourseEctsCreditsSimplifiedWithIntFloatStringAndNull() = runTest {
        var requestedFields: String? = null
        val engine = MockEngine { request ->
            requestedFields = request.url.parameters["fields"]
            when (request.url.encodedPath) {
                "/services/courses/courses" -> respond(
                    content = """
                    {
                      "C-INT": {"id":"C-INT","name":{"pl":"Matematyka"},"ects_credits_simplified":6},
                      "C-FLOAT": {"id":"C-FLOAT","name":{"pl":"Fizyka"},"ects_credits_simplified":4.5},
                      "C-STR": {"id":"C-STR","name":{"pl":"WF"},"ects_credits_simplified":"1.5"},
                      "C-NULL": {"id":"C-NULL","name":{"pl":"BHP"},"ects_credits_simplified":null}
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/courses/course" -> respond(
                    content = """{"id":"C-INT","name":{"pl":"Matematyka"},"ects_credits_simplified":6}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }
        val http = HttpClient(engine)
        val api = UsosApiClient(http, UsosOAuthClient(http, defaultSecrets()), retryDelaysMs = listOf(0L, 0L))

        val courses = api.getCoursesByIds(listOf("C-INT", "C-FLOAT", "C-STR", "C-NULL"))
        assertEquals("id|name|ects_credits_simplified", requestedFields)
        assertEquals(6.0, courses["C-INT"]?.ectsCreditsSimplified)
        assertEquals(4.5, courses["C-FLOAT"]?.ectsCreditsSimplified)
        assertEquals(1.5, courses["C-STR"]?.ectsCreditsSimplified)
        assertNull(courses["C-NULL"]?.ectsCreditsSimplified)

        val single = api.getCourse("C-INT")
        assertEquals("id|name|ects_credits_simplified", requestedFields)
        assertEquals(6.0, single?.ectsCreditsSimplified)
    }

    @Test
    fun parsesCrstestsParticipantNode2AndBatchesUserPoints() = runTest {
        val userPointsBatchSizes = mutableListOf<Int>()
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/crstests/participant" -> respond(
                    content = """
                    {
                      "tests": {
                        "2026/2027-Z": [
                          {
                            "node_id": 1001,
                            "name": {"pl": "Algorytmy - Lab", "en": "Algorithms - Lab"},
                            "course_edition": {"course_id": "INF-101", "course_name": {"pl": "Algorytmy"}, "term_id": "2026/2027-Z"}
                          }
                        ]
                      },
                      "terms": {
                        "2026/2027-Z": {"id":"2026/2027-Z","name":{"pl":"Semestr zimowy 2026/2027"},"start_date":"2026-10-01","order_key":95.0,"is_active":true}
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/crstests/node2" -> respond(
                    content = """
                    {
                      "id": 1001,
                      "parent_id": null,
                      "order": 0,
                      "name": {"pl": "Algorytmy - Lab"},
                      "type": "root",
                      "subnodes_deep": [
                        {
                          "id": 1002,
                          "parent_id": 1001,
                          "order": 1,
                          "name": "Kolokwia",
                          "type": "folder",
                          "folder_node_details": {"points_max": 40, "unexpected_nested": {"a": [1, 2, 3]}}
                        },
                        {
                          "id": 1003,
                          "parent_id": 1002,
                          "order": 1,
                          "name": {"pl": "Kolokwium 1"},
                          "type": "task",
                          "task_node_details": {"points_max": 20.5, "students_points": {"extra": true}}
                        },
                        {
                          "id": 1004,
                          "parent_id": 1001,
                          "order": 2,
                          "name": {"pl": "Ocena końcowa"},
                          "type": "grade",
                          "grade_node_details": {"grade_type": {"id": "2-5"}, "grade": {"value_symbol": "5.0"}}
                        }
                      ]
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/crstests/user_points" -> {
                    val ids = request.url.parameters["node_ids"].orEmpty().split("|").filter { it.isNotBlank() }
                    userPointsBatchSizes.add(ids.size)
                    respond(
                        content = """[{"node_id":1003,"points":18.5,"comment":"Super","last_changed":"2026-11-28 12:00:00"}]""",
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders(),
                    )
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, defaultSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))

        val participant = api.getCrstestsParticipant()
        assertEquals("1001", participant.tests["2026/2027-Z"]?.firstOrNull()?.resolvedRootId())
        assertEquals("Semestr zimowy 2026/2027", participant.terms["2026/2027-Z"]?.name?.localized())

        val tree = api.getCrstestsNodeTree("1001")
        assertEquals(3, tree.subnodesDeep.size)
        assertEquals(40.0, tree.subnodesDeep[0].resolvedMaxPoints())
        assertEquals("Kolokwia", tree.subnodesDeep[0].name?.localized())
        assertEquals(20.5, tree.subnodesDeep[1].resolvedMaxPoints())
        assertEquals("5.0", tree.subnodesDeep[2].resolvedGradeSymbol())

        val manyIds = (1..75).map { "n-$it" }
        val points = api.getCrstestsUserPoints(manyIds)
        assertEquals(listOf(50, 25), userPointsBatchSizes)
        assertEquals(2, points.size)
        assertEquals("1003", points[0].resolvedNodeId())
        assertEquals(18.5, points[0].points)
        assertEquals(UsosOAuthClient.REQUIRED_SCOPES, "studies|grades|crstests|offline_access")
    }

    @Test
    fun parsesLiveUsos731CrstestsMapKeyedShapesAndStringNumerics() = runTest {
        var pointsCallCount = 0
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/crstests/participant" -> respond(
                    content = """
                    {
                      "tests": {
                        "2025/2026-Z": {
                          "86035": {
                            "node_id": 86035,
                            "name": {"pl": "Algorytmy i struktury danych", "en": "Algorithms"},
                            "course_edition": {
                              "course_id": "INF-202",
                              "course_name": {"pl": "Algorytmy i struktury danych"},
                              "term_id": "2025/2026-Z"
                            }
                          },
                          "86099": {
                            "name": "Bazy danych"
                          }
                        },
                        "2024/2025-L": {},
                        "2024/2025-Z": [],
                        "2023/2024-Z": null
                      },
                      "terms": {
                        "2025/2026-Z": {
                          "id": "2025/2026-Z",
                          "name": {"pl": "Semestr zimowy 2025/2026"},
                          "start_date": "2025-10-01",
                          "order_key": "94.0",
                          "is_active": "T"
                        }
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/crstests/node2" -> respond(
                    content = """
                    {
                      "id": "86035",
                      "parent_id": null,
                      "order": "0",
                      "name": {"pl": "Algorytmy - Laboratorium"},
                      "type": "root",
                      "subnodes_deep": {
                        "86036": {
                          "id": 86036,
                          "parent_id": "86035",
                          "order": 1,
                          "name": {"pl": "Zadanie 1"},
                          "type": "task",
                          "task_node_details": {"points_max": "15.0", "points_min": "7,5"}
                        },
                        "86037": {
                          "parent_id": 86035,
                          "order": "2",
                          "name": "Ocena",
                          "type": "grade",
                          "grade_node_details": {"grade_type_id": "2-5", "value_symbol": "4.5"}
                        }
                      }
                    }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
                "/services/crstests/user_points" -> {
                    pointsCallCount++
                    val body = when (pointsCallCount) {
                        1 -> """{"86036":{"points":"12.5","comment":"OK","last_changed":"2026-11-29 10:00:00"},"86037":null}"""
                        2 -> """{}"""
                        else -> """[{"node_id":"86036","points":12.5,"grade_symbol":"5.0"}]"""
                    }
                    respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders())
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val oauth = UsosOAuthClient(http, defaultSecrets())
        val api = UsosApiClient(http, oauth, retryDelaysMs = listOf(0L, 0L))

        val participant = api.getCrstestsParticipant()
        val winterTests = participant.tests["2025/2026-Z"].orEmpty()
        assertEquals(2, winterTests.size)
        assertEquals("86035", winterTests[0].resolvedRootId())
        assertEquals("INF-202", winterTests[0].courseEdition?.courseId)
        assertEquals("86099", winterTests[1].resolvedRootId())
        assertEquals("Bazy danych", winterTests[1].name?.localized())
        assertTrue(participant.tests["2024/2025-L"].orEmpty().isEmpty())
        assertTrue(participant.tests["2024/2025-Z"].orEmpty().isEmpty())
        assertTrue(participant.tests["2023/2024-Z"].orEmpty().isEmpty())
        assertEquals(94.0, participant.terms["2025/2026-Z"]?.orderKey)
        assertTrue(participant.terms["2025/2026-Z"]?.isActive == true)

        val tree = api.getCrstestsNodeTree("86035")
        assertEquals("86035", tree.resolvedId())
        assertEquals(2, tree.subnodesDeep.size)
        assertEquals("86036", tree.subnodesDeep[0].resolvedId())
        assertEquals("86035", tree.subnodesDeep[0].resolvedParentId())
        assertEquals(15.0, tree.subnodesDeep[0].resolvedMaxPoints())
        assertEquals(7.5, tree.subnodesDeep[0].resolvedMinPoints())
        assertEquals("86037", tree.subnodesDeep[1].resolvedId())
        assertEquals(2, tree.subnodesDeep[1].order)
        assertEquals("2-5", tree.subnodesDeep[1].resolvedGradeTypeId())
        assertEquals("4.5", tree.subnodesDeep[1].resolvedGradeSymbol())

        val pointsFromMap = api.getCrstestsUserPoints(listOf("86036", "86037"))
        assertEquals(1, pointsFromMap.size)
        assertEquals("86036", pointsFromMap[0].resolvedNodeId())
        assertEquals(12.5, pointsFromMap[0].points)
        assertEquals("OK", pointsFromMap[0].comment)

        val emptyPoints = api.getCrstestsUserPoints(listOf("86038"))
        assertTrue(emptyPoints.isEmpty())

        val pointsFromArray = api.getCrstestsUserPoints(listOf("86036"))
        assertEquals(1, pointsFromArray.size)
        assertEquals("86036", pointsFromArray[0].resolvedNodeId())
        assertEquals(12.5, pointsFromArray[0].points)
        assertEquals("5.0", pointsFromArray[0].resolvedGradeSymbol())
    }

    @Test
    fun crstestsNode2TreeQueryRequestsOnlyPrimarySubfieldsInsideSubnodesDeep() = runTest {
        val seenNodeFields = mutableListOf<String>()
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/services/crstests/node2" -> {
                    val fields = request.url.parameters["fields"].orEmpty()
                    seenNodeFields.add(fields)
                    // Simulate live USOS 7.3.1 strict primary-only check inside subnodes_deep[...]
                    val subMatch = Regex("""subnodes_deep\[([^\]]*)]""").find(fields)
                    val subFields = subMatch?.groupValues?.get(1).orEmpty().split("|").filter { it.isNotBlank() }
                    val disallowed = subFields.filter {
                        it in setOf("task_node_details", "folder_node_details", "grade_node_details", "subnodes", "subnodes_deep", "stats", "students_points")
                    }
                    if (disallowed.isNotEmpty()) {
                        respond(
                            content = """{"message":"Field ${disallowed.first()} from method services/crstests/node2 is not valid. Only primary fields are allowed."}""",
                            status = HttpStatusCode.BadRequest,
                            headers = jsonHeaders(),
                        )
                    } else if (fields.contains("task_node_details")) {
                        respond(
                            content = """{"id":86036,"type":"task","task_node_details":{"points_max":25.0}}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders(),
                        )
                    } else {
                        respond(
                            content = """{"id":86035,"parent_id":null,"order":0,"name":{"pl":"Lab"},"type":"root","subnodes_deep":[{"id":86036,"parent_id":86035,"order":1,"name":{"pl":"Zad 1"},"type":"task"}]}""",
                            status = HttpStatusCode.OK,
                            headers = jsonHeaders(),
                        )
                    }
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val http = HttpClient(engine)
        val api = UsosApiClient(http, UsosOAuthClient(http, defaultSecrets()), retryDelaysMs = listOf(0L, 0L))

        val tree = api.getCrstestsNodeTree("86035")
        assertEquals("86035", tree.resolvedId())
        assertEquals(1, tree.subnodesDeep.size)
        assertNull(tree.subnodesDeep[0].resolvedMaxPoints())

        val detail = api.getCrstestsNodeDetails("86036")
        assertEquals(25.0, detail.resolvedMaxPoints())
        assertEquals(2, seenNodeFields.size)
        assertFalse(seenNodeFields[0].contains("task_node_details"))
        assertTrue(seenNodeFields[1].contains("task_node_details"))
    }
}
