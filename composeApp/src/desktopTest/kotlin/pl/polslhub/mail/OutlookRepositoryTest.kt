package pl.polslhub.mail

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.db.createPolslHubDatabase
import pl.polslhub.model.SyncResult
import pl.polslhub.platform.SecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class RepoTestSecretStore : SecretStore {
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

class OutlookRepositoryTest {

    @Test
    fun completeLoginSyncsInboxCachesBodiesAndWipesOnLogout() = runBlocking<Unit> {
        var nowMs = 1_700_000_000_000L
        var bodyFetchCount = 0
        var inboxSyncCount = 0
        var force401Once = false

        val engine = MockEngine { request ->
            val url = request.url.toString()
            when {
                url.contains("/oauth2/v2.0/token") -> {
                    val bodyText = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()
                    val isRefresh = "grant_type=refresh_token" in bodyText
                    respond(
                        content = """
                            {
                              "token_type": "Bearer",
                              "expires_in": 3600,
                              "access_token": "${if (isRefresh) "access-refreshed" else "access-initial"}",
                              "refresh_token": "refresh-tok"
                            }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                url.contains("/v1.0/me?") -> respond(
                    content = """
                        {
                          "displayName": "Anna Studentka",
                          "mail": "anna@student.polsl.pl",
                          "userPrincipalName": "anna@student.polsl.pl"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )

                url.contains("/v1.0/me/mailFolders/inbox/messages") -> {
                    if (force401Once) {
                        force401Once = false
                        respond(
                            content = """{"error":{"code":"InvalidAuthenticationToken","message":"Expired"}}""",
                            status = HttpStatusCode.Unauthorized,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    } else {
                        inboxSyncCount++
                        respond(
                            content = """
                                {
                                  "value": [
                                    {
                                      "id": "msg-1",
                                      "subject": "Plan na semestr",
                                      "bodyPreview": "Sprawdź załącznik",
                                      "from": { "emailAddress": { "name": "Dziekanat", "address": "dziekanat@polsl.pl" } },
                                      "receivedDateTime": "2026-11-28T12:00:00Z",
                                      "isRead": false,
                                      "hasAttachments": true,
                                      "webLink": "https://outlook.office.com/mail/id/msg-1",
                                      "importance": "high"
                                    },
                                    {
                                      "id": "msg-2",
                                      "subject": "Biblioteka",
                                      "bodyPreview": "Przypomnienie o zwrocie",
                                      "from": { "emailAddress": { "name": "Biblioteka PŚ", "address": "bib@polsl.pl" } },
                                      "receivedDateTime": "2026-11-27T09:30:00Z",
                                      "isRead": true,
                                      "hasAttachments": false,
                                      "importance": "normal"
                                    }
                                  ]
                                }
                            """.trimIndent(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    }
                }

                url.contains("/v1.0/me/messages/msg-1") -> {
                    bodyFetchCount++
                    respond(
                        content = """
                            {
                              "id": "msg-1",
                              "subject": "Plan na semestr",
                              "body": { "contentType": "html", "content": "<p>Pełna treść ogłoszenia.</p>" },
                              "from": { "emailAddress": { "name": "Dziekanat", "address": "dziekanat@polsl.pl" } },
                              "receivedDateTime": "2026-11-28T12:00:00Z",
                              "isRead": false,
                              "hasAttachments": true
                            }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val httpClient = HttpClient(engine)
        val secretStore = RepoTestSecretStore()
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val authClient = OutlookAuthClient(httpClient, secretStore, clockMillis = { nowMs })
        val graphClient = OutlookGraphClient(httpClient, retryDelaysMs = listOf(0L, 0L), clockMillis = { nowMs })
        val repo = OutlookRepository(
            database = db,
            authClient = authClient,
            graphClient = graphClient,
            clockMillis = { nowMs },
            queryContext = Dispatchers.Unconfined,
        )

        val loginResult = repo.completeOAuthLogin(
            clientId = "client-xyz",
            code = "code-123",
            redirectUri = "http://localhost:4321/cb",
            codeVerifier = "verifier-xyz",
        )
        assertTrue(loginResult is SyncResult.Success)
        assertEquals(2, loginResult.itemsUpdated)
        assertTrue(repo.isLoggedIn())
        assertEquals("anna@student.polsl.pl", repo.getAccountEmail())
        assertEquals("Anna Studentka", repo.getAccountName())

        // Offline SQLite read & flows
        val inbox = repo.getInboxMessages()
        assertEquals(listOf("msg-1", "msg-2"), inbox.map { it.id })
        assertEquals(1L, repo.observeUnreadCount().first())
        assertEquals(2, repo.observeInboxMessages().first().size)
        assertNull(repo.getMessageById("msg-1")?.bodyText)

        // Fetch body once -> cached in SQLite
        val bodyRes1 = repo.fetchMessageBody("msg-1")
        assertTrue(bodyRes1.isSuccess)
        assertEquals("Pełna treść ogłoszenia.", bodyRes1.getOrNull()?.bodyText)
        assertEquals(1, bodyFetchCount)

        // Second fetch reads directly from SQLite cache (no extra HTTP call)
        val bodyRes2 = repo.fetchMessageBody("msg-1")
        assertTrue(bodyRes2.isSuccess)
        assertEquals("Pełna treść ogłoszenia.", bodyRes2.getOrNull()?.bodyText)
        assertEquals(1, bodyFetchCount)

        // Re-sync after 401 -> refreshes token once and preserves cached bodyText!
        force401Once = true
        nowMs += 10_000L
        val resyncResult = repo.syncInbox()
        assertTrue(resyncResult is SyncResult.Success)
        assertEquals(2, inboxSyncCount)
        assertEquals("Pełna treść ogłoszenia.", repo.getMessageById("msg-1")?.bodyText)
        assertEquals("access-refreshed", secretStore.get(OutlookAuthClient.KEY_ACCESS_TOKEN))

        // Logout wipes tokens, account info, and mail_message table
        repo.logout()
        assertFalse(repo.isLoggedIn())
        assertNull(repo.getAccountEmail())
        assertNull(repo.getAccountName())
        assertTrue(repo.getInboxMessages().isEmpty())
        assertEquals(0L, repo.observeUnreadCount().first())
        assertNotNull(repo.getClientId())
    }
}
