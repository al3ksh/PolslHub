package pl.polslhub.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopOAuthLoopbackTest {

    @Test
    fun loopbackServerReceivesTokenAndVerifierAndShutsDown() = runBlocking {
        val provider = DesktopOAuthCallbackProvider()
        assertTrue(provider.supportsCallbackUri)
        assertEquals("oob", provider.defaultCallbackUri)

        val handle = provider.startLocalCallbackServer()
        assertTrue(handle.callbackUrl.startsWith("http://127.0.0.1:"))
        assertTrue(handle.callbackUrl.endsWith("/cb"))

        val port = URI(handle.callbackUrl).port
        assertTrue(port > 0)

        val awaitDeferred = async(Dispatchers.IO) {
            handle.awaitCallback(timeoutMs = 10_000L)
        }

        val (statusCode, body) = withContext(Dispatchers.IO) {
            val callbackUri = URI("${handle.callbackUrl}?oauth_token=t1&oauth_verifier=v1").toURL()
            val conn = (callbackUri.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            try {
                val code = conn.responseCode
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                code to text
            } finally {
                conn.disconnect()
            }
        }

        assertEquals(200, statusCode)
        assertTrue(body.contains("Autoryzacja USOS zakończona"))

        val result = awaitDeferred.await()
        assertNotNull(result)
        assertEquals("t1", result.oauthToken)
        assertEquals("v1", result.oauthVerifier)

        // Verify the loopback server socket has shut down cleanly.
        val stillOpen = withContext(Dispatchers.IO) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 300)
                }
                true
            } catch (_: IOException) {
                false
            }
        }
        assertTrue(!stillOpen, "Expected loopback HTTP server on port $port to be closed")
    }

    @Test
    fun loopbackServerRejectsMissingParamsAndReturnsNullOnTimeout() = runBlocking {
        val provider = DesktopOAuthCallbackProvider()
        val handle = provider.startLocalCallbackServer()
        try {
            val statusCode = withContext(Dispatchers.IO) {
                val badUri = URI("${handle.callbackUrl}?oauth_token=only_token").toURL()
                val conn = (badUri.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                try {
                    conn.responseCode
                } finally {
                    conn.disconnect()
                }
            }
            assertEquals(400, statusCode)

            val result = handle.awaitCallback(timeoutMs = 100L)
            assertNull(result)
        } finally {
            handle.close()
        }
    }

    @Test
    fun oauth2LoopbackServerReceivesCodeAndStateAndShutsDown() = runBlocking {
        val provider = DesktopOAuthCallbackProvider()
        assertEquals("http://localhost", provider.defaultOAuth2RedirectUri)

        val handle = provider.startLocalOAuth2Server()
        assertTrue(handle.callbackUrl.startsWith("http://localhost:"))
        assertTrue(handle.callbackUrl.endsWith("/cb"))

        val port = URI(handle.callbackUrl).port
        assertTrue(port > 0)

        val awaitDeferred = async(Dispatchers.IO) {
            handle.awaitCallback(timeoutMs = 10_000L)
        }

        val (statusCode, body) = withContext(Dispatchers.IO) {
            val callbackUri = URI("http://127.0.0.1:$port/cb?code=auth_code_123&state=st_abc").toURL()
            val conn = (callbackUri.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            try {
                val code = conn.responseCode
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                code to text
            } finally {
                conn.disconnect()
            }
        }

        assertEquals(200, statusCode)
        assertTrue(body.contains("Autoryzacja Outlook zakończona"))

        val result = awaitDeferred.await()
        assertNotNull(result)
        assertEquals("auth_code_123", result.code)
        assertEquals("st_abc", result.state)
        assertNull(result.error)

        val stillOpen = withContext(Dispatchers.IO) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 300)
                }
                true
            } catch (_: IOException) {
                false
            }
        }
        assertTrue(!stillOpen, "Expected OAuth2 loopback HTTP server on port $port to be closed")
    }

    @Test
    fun oauth2LoopbackServerPropagatesAdminConsentErrorCallback() = runBlocking {
        val provider = DesktopOAuthCallbackProvider()
        val handle = provider.startLocalOAuth2Server()
        try {
            val port = URI(handle.callbackUrl).port
            val awaitDeferred = async(Dispatchers.IO) {
                handle.awaitCallback(timeoutMs = 10_000L)
            }

            val (statusCode, body) = withContext(Dispatchers.IO) {
                val callbackUri = URI(
                    "http://127.0.0.1:$port/cb?error=access_denied&error_description=AADSTS90094%20Admin%20consent%20required&state=st_err",
                ).toURL()
                val conn = (callbackUri.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                try {
                    val code = conn.responseCode
                    val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    code to text
                } finally {
                    conn.disconnect()
                }
            }

            assertEquals(200, statusCode)
            assertTrue(body.contains("Autoryzacja Outlook nie powiodła się"))
            assertTrue(body.contains("AADSTS90094"))

            val result = awaitDeferred.await()
            assertNotNull(result)
            assertNull(result.code)
            assertEquals("st_err", result.state)
            assertEquals("access_denied", result.error)
            assertEquals("AADSTS90094 Admin consent required", result.errorDescription)
        } finally {
            handle.close()
        }
    }
}
