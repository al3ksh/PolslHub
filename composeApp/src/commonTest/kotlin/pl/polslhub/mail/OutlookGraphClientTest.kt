package pl.polslhub.mail

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OutlookGraphClientTest {

    @Test
    fun fetchesProfileInboxMessagesAndStripsHtmlBodyWithRetries() = runTest {
        var messagesAttempts = 0
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            assertEquals("Bearer tok-123", request.headers[HttpHeaders.Authorization])

            when {
                path.endsWith("/v1.0/me") -> respond(
                    content = """
                        {
                          "displayName": "Jan Kowalski",
                          "mail": null,
                          "userPrincipalName": "jankow123@student.polsl.pl"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )

                path.endsWith("/v1.0/me/mailFolders/inbox/messages") -> {
                    messagesAttempts++
                    if (messagesAttempts == 1) {
                        respond(
                            content = "Service Unavailable",
                            status = HttpStatusCode.ServiceUnavailable,
                        )
                    } else {
                        respond(
                            content = """
                                {
                                  "value": [
                                    {
                                      "id": "AAMk1",
                                      "subject": "Wyniki kolokwium",
                                      "bodyPreview": "Dzień dobry,\n  wyniki są już dostępne.",
                                      "from": {
                                        "emailAddress": {
                                          "name": "dr Anna Nowak",
                                          "address": "anna.nowak@polsl.pl"
                                        }
                                      },
                                      "receivedDateTime": "2026-11-28T10:15:30Z",
                                      "isRead": false,
                                      "hasAttachments": true,
                                      "webLink": "https://outlook.office.com/owa/?ItemID=AAMk1",
                                      "importance": "high"
                                    },
                                    {
                                      "id": "AAMk2",
                                      "subject": null,
                                      "bodyPreview": "Krótka wiadomość",
                                      "from": null,
                                      "receivedDateTime": "2026-11-27T08:00:00Z",
                                      "isRead": true,
                                      "hasAttachments": false
                                    }
                                  ]
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    }
                }

                path.endsWith("/v1.0/me/messages/AAMk1") -> respond(
                    content = """
                        {
                          "id": "AAMk1",
                          "subject": "Wyniki kolokwium",
                          "body": {
                            "contentType": "html",
                            "content": "<html><head><style>body { color: red; }</style></head><body><p>Dzień dobry,</p><p>Wyniki &ndash; grupa 2:</p><ul><li>Zadanie 1 &amp; 2</li><li>Ocena: 5.0</li></ul><script>alert(1)</script></body></html>"
                          },
                          "from": {
                            "emailAddress": {
                              "name": "dr Anna Nowak",
                              "address": "anna.nowak@polsl.pl"
                            }
                          },
                          "receivedDateTime": "2026-11-28T10:15:30Z",
                          "isRead": false,
                          "hasAttachments": true,
                          "webLink": "https://outlook.office.com/owa/?ItemID=AAMk1"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )

                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val client = OutlookGraphClient(
            httpClient = HttpClient(engine),
            retryDelaysMs = listOf(0L, 0L),
        )

        val profile = client.getMe("tok-123")
        assertEquals("Jan Kowalski", profile.displayName)
        assertEquals("jankow123@student.polsl.pl", profile.resolvedEmail())

        val inbox = client.listInboxMessages("tok-123", top = 40)
        assertEquals(2, messagesAttempts)
        assertEquals(2, inbox.size)
        assertEquals("AAMk1", inbox[0].id)
        assertEquals("Wyniki kolokwium", inbox[0].subject)
        assertEquals("dr Anna Nowak", inbox[0].senderName)
        assertEquals("anna.nowak@polsl.pl", inbox[0].senderEmail)
        assertEquals("Dzień dobry, wyniki są już dostępne.", inbox[0].preview)
        assertFalse(inbox[0].isRead)
        assertTrue(inbox[0].hasAttachments)
        assertEquals("high", inbox[0].importance)

        assertEquals("(Brak tematu)", inbox[1].subject)
        assertEquals("Nieznany nadawca", inbox[1].senderName)
        assertTrue(inbox[1].isRead)

        val detailed = client.getMessageBody("tok-123", "AAMk1")
        val body = detailed.bodyText.orEmpty()
        assertFalse("color: red" in body)
        assertFalse("alert(1)" in body)
        assertTrue("Dzień dobry," in body)
        assertTrue("Wyniki – grupa 2:" in body)
        assertTrue("• Zadanie 1 & 2" in body)
        assertTrue("• Ocena: 5.0" in body)
    }

    @Test
    fun throwsAuthExpiredOn401() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":{"code":"InvalidAuthenticationToken","message":"Access token has expired."}}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = OutlookGraphClient(
            httpClient = HttpClient(engine),
            retryDelaysMs = emptyList(),
        )

        assertFailsWith<OutlookAuthExpiredException> {
            client.listInboxMessages("expired-token")
        }
    }
}
