package pl.polslhub.mail

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import pl.polslhub.platform.OAuth2CallbackResult
import pl.polslhub.platform.SecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class InMemoryMailSecretStore : SecretStore {
    val data = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = data[key]
    override suspend fun put(key: String, value: String) {
        data[key] = value
    }

    override suspend fun delete(key: String) {
        data.remove(key)
    }

    override suspend fun clearAll() {
        data.clear()
    }
}

class OutlookAuthClientTest {

    @Test
    fun buildsAuthorizeUrlWithMinimalScopesAndPkceParams() {
        val client = OutlookAuthClient(
            httpClient = HttpClient(MockEngine) { engine { addHandler { respond("{}") } } },
            secretStore = InMemoryMailSecretStore(),
        )
        val url = client.buildAuthorizeUrl(
            clientId = "app-client-123",
            redirectUri = "http://localhost:54321/cb",
            codeChallenge = "challenge-xyz",
            state = "state-999",
            loginHint = "jan@student.polsl.pl",
        )

        assertTrue(url.startsWith("https://login.microsoftonline.com/${OutlookAuthClient.DEFAULT_TENANT_ID}/oauth2/v2.0/authorize?"))
        assertTrue("client_id=app-client-123" in url)
        assertTrue("code_challenge=challenge-xyz" in url)
        assertTrue("code_challenge_method=S256" in url)
        assertTrue("state=state-999" in url)
        assertTrue("login_hint=jan%40student.polsl.pl" in url)
        assertTrue("Mail.Read" in url)
        assertTrue("User.Read" in url)
        assertTrue("offline_access" in url)
        assertFalse("Mail.Send" in url)
    }

    @Test
    fun exchangesCodeAndSilentlyRefreshesWithin60SecondsOfExpiry() = runTest {
        var nowMs = 1_700_000_000_000L
        val secretStore = InMemoryMailSecretStore()
        val grantTypesSeen = mutableListOf<String>()

        val engine = MockEngine { request ->
            val bodyText = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()
            if ("grant_type=authorization_code" in bodyText) {
                grantTypesSeen += "authorization_code"
                respond(
                    content = """
                        {
                          "token_type": "Bearer",
                          "scope": "User.Read Mail.Read",
                          "expires_in": 3600,
                          "access_token": "access-1",
                          "refresh_token": "refresh-1"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            } else {
                grantTypesSeen += "refresh_token"
                respond(
                    content = """
                        {
                          "token_type": "Bearer",
                          "expires_in": 3600,
                          "access_token": "access-2",
                          "refresh_token": "refresh-2"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        val client = OutlookAuthClient(
            httpClient = HttpClient(engine),
            secretStore = secretStore,
            clockMillis = { nowMs },
        )

        val tokenSet = client.exchangeCodeForTokens(
            clientId = "client-1",
            code = "auth-code",
            redirectUri = "http://localhost:5555/cb",
            codeVerifier = "verifier-1",
        )
        assertEquals("access-1", tokenSet.accessToken)
        assertEquals("client-1", client.getClientId())
        assertTrue(client.isLoggedIn())
        assertEquals("access-1", client.getValidAccessToken())
        assertEquals(listOf("authorization_code"), grantTypesSeen)

        // Advance time to 50 seconds before expiry -> triggers silent refresh
        nowMs += 3_550_000L
        assertEquals("access-2", client.getValidAccessToken())
        assertEquals(listOf("authorization_code", "refresh_token"), grantTypesSeen)
        assertEquals("refresh-2", secretStore.get(OutlookAuthClient.KEY_REFRESH_TOKEN))

        client.logout(clearClientId = false)
        assertFalse(client.isLoggedIn())
        assertEquals("client-1", client.getClientId())
        assertNull(secretStore.get(OutlookAuthClient.KEY_ACCESS_TOKEN))
        assertNull(secretStore.get(OutlookAuthClient.KEY_REFRESH_TOKEN))
    }

    @Test
    fun detectsAdminConsentRequiredFromTokenErrorAndCallback() = runTest {
        val secretStore = InMemoryMailSecretStore()
        val engine = MockEngine {
            respond(
                content = """
                    {
                      "error": "invalid_grant",
                      "error_description": "AADSTS90094: This operation can only be performed by an administrator. Sign out and sign in with an administrator account.",
                      "error_codes": [90094]
                    }
                """.trimIndent(),
                status = HttpStatusCode.BadRequest,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val client = OutlookAuthClient(
            httpClient = HttpClient(engine),
            secretStore = secretStore,
        )

        val tokenEx = assertFailsWith<OutlookAdminConsentRequiredException> {
            client.exchangeCodeForTokens(
                clientId = "client-1",
                code = "code-1",
                redirectUri = "polslhub://outlook-oauth",
                codeVerifier = "verifier-1",
            )
        }
        assertTrue("AADSTS90094" in tokenEx.details)

        val callbackEx = assertFailsWith<OutlookAdminConsentRequiredException> {
            client.extractAuthorizationCode(
                OAuth2CallbackResult(
                    code = null,
                    state = "st",
                    error = "access_denied",
                    errorDescription = "AADSTS65001: The user or administrator has not consented to use the application.",
                ),
                expectedState = "st",
            )
        }
        assertNotNull(callbackEx.message)
        assertTrue("AADSTS65001" in callbackEx.details)
    }
}
