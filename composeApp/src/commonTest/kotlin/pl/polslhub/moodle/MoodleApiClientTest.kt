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
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MoodleApiClientTest {

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    @Test
    fun loginSuccessAndErrorHandling() = runTest {
        val engine = MockEngine { request ->
            val url = request.url.toString()
            assertEquals("https://platforma.polsl.pl/rau/login/token.php", url)
            val form = (request.body as FormDataContent).formData
            assertEquals("moodle_mobile_app", form["service"])

            if (form["username"] == "jan" && form["password"] == "secret") {
                respond(
                    content = """{"token":"tok_abc_123","privatetoken":null}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            } else {
                respond(
                    content = """
                        {
                          "error": "Nieprawidłowa nazwa użytkownika lub hasło",
                          "errorcode": "invalidlogin",
                          "stacktrace": null
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        }

        val client = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L, 1L))
        val ok = client.login("rau", "jan", "secret")
        assertEquals("tok_abc_123", ok.token)

        val err = assertFailsWith<MoodleAuthException> {
            client.login("https://platforma.polsl.pl/rau/", "jan", "wrong")
        }
        assertEquals("invalidlogin", err.errorCode)
        assertTrue(err.message!!.contains("Nieprawidłowa"))
    }

    @Test
    fun invalidTokenAndAccessExceptionThrowMoodleInvalidTokenException() = runTest {
        var callCount = 0
        val engine = MockEngine {
            callCount++
            val code = if (callCount == 1) "invalidtoken" else "accessexception"
            respond(
                content = """
                    {
                      "exception": "core\\exception\\moodle_exception",
                      "errorcode": "$code",
                      "message": "Nieprawidłowy token - token nieodnaleziony"
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }

        val client = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L, 1L))
        val ex1 = assertFailsWith<MoodleInvalidTokenException> {
            client.getSiteInfo("https://platforma.polsl.pl/rau", "bad_tok")
        }
        assertEquals("invalidtoken", ex1.errorCode)

        val ex2 = assertFailsWith<MoodleInvalidTokenException> {
            client.getUserCourses("https://platforma.polsl.pl/rau", "bad_tok", 1L)
        }
        assertEquals("accessexception", ex2.errorCode)
    }

    @Test
    fun siteInfoCoursesCalendarPaginationAssignmentsGradesAndContentsParseCleanly() = runTest {
        val recordedForms = mutableListOf<Map<String, String>>()
        val engine = MockEngine { request ->
            val form = (request.body as FormDataContent).formData
            val paramMap = form.names().associateWith { form[it].orEmpty() }
            recordedForms += paramMap

            val payload = when (paramMap["wsfunction"]) {
                "core_webservice_get_site_info" -> """
                    {
                      "sitename": "Platforma Zdalnej Edukacji AEiI",
                      "username": "jkowalski",
                      "fullname": "Jan Kowalski",
                      "userid": 12345,
                      "unknown_future_field": true
                    }
                """.trimIndent()

                "core_enrol_get_users_courses" -> """
                    [
                      {
                        "id": 101,
                        "shortname": "AISD-26Z",
                        "fullname": "Algorytmy i struktury danych",
                        "visible": 1
                      },
                      {
                        "id": 102,
                        "shortname": "BD-26Z"
                      }
                    ]
                """.trimIndent()

                "core_calendar_get_action_events_by_timesort" -> {
                    if (paramMap["aftereventid"] == null) {
                        """
                        {
                          "events": [
                            {
                              "id": 900,
                              "name": "Lab 1",
                              "description": "<p>Oddanie<br/>kodu &amp; raportu</p>",
                              "modulename": "assign",
                              "instance": 456,
                              "timesort": 1764629940,
                              "course": { "id": 101, "fullname": "Algorytmy i struktury danych", "shortname": "AISD-26Z" },
                              "action": { "name": "Dodaj", "url": "https://platforma.polsl.pl/rau/mod/assign/view.php?id=789", "itemcount": 1, "actionable": true }
                            }
                          ],
                          "firstid": 900,
                          "lastid": 900
                        }
                        """.trimIndent()
                    } else {
                        """
                        {
                          "events": [
                            {
                              "id": 901,
                              "name": "Quiz 1",
                              "modulename": "quiz",
                              "timesort": 1764700000
                            }
                          ],
                          "firstid": 901,
                          "lastid": 901
                        }
                        """.trimIndent()
                    }
                }

                "mod_assign_get_assignments" -> """
                    {
                      "courses": [
                        {
                          "id": 101,
                          "fullname": "Algorytmy i struktury danych",
                          "shortname": "AISD-26Z",
                          "assignments": [
                            {
                              "id": 456,
                              "cmid": 789,
                              "course": 101,
                              "name": "Lab 1",
                              "intro": "<p>Opis zadania</p>",
                              "duedate": 1764629940,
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
                          "userid": 12345,
                          "gradeitems": [
                            {
                              "id": 555,
                              "itemname": "Kolokwium 1",
                              "itemtype": "mod",
                              "graderaw": 18.5,
                              "gradeformatted": "18,50",
                              "grademax": 20.0,
                              "percentageformatted": "92,50 %",
                              "feedback": "<p>Świetna robota &ndash; zaliczone</p>"
                            },
                            {
                              "id": 556,
                              "itemname": null,
                              "itemtype": "course",
                              "graderaw": null,
                              "gradeformatted": "-"
                            }
                          ]
                        }
                      ],
                      "warnings": []
                    }
                """.trimIndent()

                "core_course_get_contents" -> """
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
                                "filesize": 1048576,
                                "fileurl": "https://platforma.polsl.pl/rau/webservice/pluginfile.php/123/mod_resource/content/1/wyklad01.pdf?forcedownload=1",
                                "mimetype": "application/pdf"
                              }
                            ]
                          }
                        ]
                      }
                    ]
                """.trimIndent()

                else -> error("Unexpected wsfunction: ${paramMap["wsfunction"]}")
            }

            respond(content = payload, status = HttpStatusCode.OK, headers = jsonHeaders())
        }

        val client = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L, 1L))
        val base = "https://platforma.polsl.pl/rau"
        val token = "tok123"

        val siteInfo = client.getSiteInfo(base, token)
        assertEquals(12345L, siteInfo.userid)
        assertEquals("Jan Kowalski", siteInfo.fullname)

        val courses = client.getUserCourses(base, token, 12345L)
        assertEquals(2, courses.size)
        assertEquals("", courses[1].fullname) // missing optional field defaults cleanly

        // limitNum = 1 triggers 2nd page via aftereventid = 900, then stops when 2nd page returns size 1? Wait: limit=1 returns 1==limit, wait:
        // Wait: if limit=1 and page 2 has 1 event with lastid=901, loop would fetch page 3 unless we test limitNum = 2 or stop.
        // Here page 1 has size 1 == limitNum(1), page 2 has size 1 == limitNum(1) -> would request page 3!
        // Let's verify using getActionEventsByTimesortPage for explicit page test or 2nd page empty!
        val page1 = client.getActionEventsByTimesortPage(base, token, timesortFromSec = 1764000000L, limitNum = 1)
        assertEquals(1, page1.events.size)
        assertEquals(900L, page1.lastid)
        val page2 = client.getActionEventsByTimesortPage(base, token, timesortFromSec = 1764000000L, limitNum = 1, afterEventId = page1.lastid)
        assertEquals(1, page2.events.size)
        assertEquals(901L, page2.events.first().id)

        // Multi-page auto-pagination via getActionEventsByTimesort
        var pagCalls = 0
        val pagEngine = MockEngine { request ->
            pagCalls++
            val form = (request.body as FormDataContent).formData
            val body = if (form["aftereventid"] == null) {
                """
                {
                  "events": [
                    { "id": 1, "name": "E1", "timesort": 1764600000 },
                    { "id": 2, "name": "E2", "timesort": 1764600100 }
                  ],
                  "firstid": 1,
                  "lastid": 2
                }
                """.trimIndent()
            } else {
                assertEquals("2", form["aftereventid"])
                """
                {
                  "events": [
                    { "id": 3, "name": "E3", "timesort": 1764600200 }
                  ],
                  "firstid": 3,
                  "lastid": 3
                }
                """.trimIndent()
            }
            respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders())
        }
        val paginated = MoodleApiClient(HttpClient(pagEngine), retryDelaysMs = listOf(1L, 1L))
            .getActionEventsByTimesort(base, token, timesortFromSec = 1764000000L, limitNum = 2)
        assertEquals(2, pagCalls)
        assertEquals(listOf(1L, 2L, 3L), paginated.map { it.id })

        val assigns = client.getAssignments(base, token, listOf(101L, 102L))
        val assignForm = recordedForms.last()
        assertEquals("101", assignForm["courseids[0]"])
        assertEquals("102", assignForm["courseids[1]"])
        assertEquals(1, assigns.courses.size)
        assertEquals("Lab 1", assigns.courses.first().assignments.first().name)

        val grades = client.getGradeItems(base, token, 101L, 12345L)
        assertEquals(2, grades.size)
        assertEquals(18.5, grades[0].graderaw)
        assertNull(grades[1].itemname)

        val sections = client.getCourseContents(base, token, 101L)
        assertEquals(1, sections.size)
        assertEquals("wyklad01.pdf", sections[0].modules[0].contents[0].filename)

        assertEquals(
            "Oddanie\nkodu & raportu",
            MoodleApiClient.stripHtml("<p>Oddanie<br/>kodu &amp; raportu</p>"),
        )
        assertEquals(
            "\uD83D\uDE00 \uD83D\uDE00 &#xD800; &#55296; &#x110000; A",
            MoodleApiClient.stripHtml("<p>&#x1F600; &#128512; &#xD800; &#55296; &#x110000; &#65;</p>"),
        )
    }

    @Test
    fun downloadFileAppendsTokenSafelyAndValidatesHost() = runTest {
        val requestedUrls = mutableListOf<String>()
        val expectedBytes = byteArrayOf(1, 2, 3, 4)
        val engine = MockEngine { request ->
            requestedUrls += request.url.toString()
            respond(
                content = expectedBytes,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/pdf"),
            )
        }

        val client = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L, 1L))
        val urlWithQuery = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/123/a.pdf?forcedownload=1"
        val urlPlain = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/123/b.pdf"

        val bytes1 = client.downloadFile(urlWithQuery, "my tok")
        val bytes2 = client.downloadFile(urlPlain, "tok2")
        assertContentEquals(expectedBytes, bytes1)
        assertContentEquals(expectedBytes, bytes2)
        assertEquals("$urlWithQuery&token=my%20tok", requestedUrls[0])
        assertEquals("$urlPlain?token=tok2", requestedUrls[1])

        assertFailsWith<IllegalArgumentException> {
            client.downloadFile("https://evil.com/a.pdf", "tok")
        }
    }

    @Test
    fun retriesTransient5xxTwiceAndSucceedsOrThrowsAfterExhaustion() = runTest {
        var attempts = 0
        val engineSuccess = MockEngine {
            attempts++
            if (attempts < 3) {
                respond("Server error", status = HttpStatusCode.ServiceUnavailable)
            } else {
                respond(
                    content = """{"userid":7,"username":"u","fullname":"U","sitename":"RAU"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        }
        val client = MoodleApiClient(HttpClient(engineSuccess), retryDelaysMs = listOf(1L, 1L))
        val info = client.getSiteInfo("rau", "tok")
        assertEquals(7L, info.userid)
        assertEquals(3, attempts)

        var failAttempts = 0
        val engineFail = MockEngine {
            failAttempts++
            respond("Bad Gateway", status = HttpStatusCode.BadGateway)
        }
        val failingClient = MoodleApiClient(HttpClient(engineFail), retryDelaysMs = listOf(1L, 1L))
        val ex = assertFailsWith<MoodleApiException> {
            failingClient.getSiteInfo("rau", "tok")
        }
        assertEquals(502, ex.httpStatus)
        assertEquals(3, failAttempts)
    }

    @Test
    fun networkOrSslExceptionsIncludeSafeReasonWithoutLeakingSecrets() = runTest {
        class FakeSSLHandshakeException(msg: String) : Exception(msg)
        class FakeSocketTimeoutException(msg: String) : Exception(msg)

        val engine = MockEngine {
            throw RuntimeException("super_secret_pw_123")
        }
        val client = MoodleApiClient(HttpClient(engine), retryDelaysMs = listOf(1L))
        val thrown = assertFailsWith<MoodleApiException> {
            client.login("rau2", "student", "super_secret_pw_123")
        }
        val msg = thrown.message.orEmpty()
        assertTrue(msg.contains("RuntimeException"), "Expected safe class name in: $msg")
        assertTrue(!msg.contains("super_secret_pw_123"), "Must never leak password in: $msg")

        val sslHint = MoodleApiClient.formatSafeConnectionError(
            Exception("wrapper", FakeSSLHandshakeException("PKIX path building failed for secret_tok_999")),
        )
        assertEquals("błąd certyfikatu SSL (FakeSSLHandshakeException)", sslHint)

        val timeoutHint = MoodleApiClient.formatSafeConnectionError(
            FakeSocketTimeoutException("timeout with token=secret"),
        )
        assertEquals("przekroczono czas połączenia (FakeSocketTimeoutException)", timeoutHint)
    }
}
