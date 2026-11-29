package pl.polslhub.platform

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Desktop [OAuthCallbackProvider] supporting both `oob` PIN flow and a local HTTP loopback
 * callback server bound exclusively to `127.0.0.1:0` on `/cb`.
 */
class DesktopOAuthCallbackProvider : OAuthCallbackProvider {

    override val supportsCallbackUri: Boolean = true
    override val defaultCallbackUri: String = "oob"
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()

    override val defaultOAuth2RedirectUri: String = "http://localhost"
    override val incomingOAuth2Callbacks: Flow<OAuth2CallbackResult> = emptyFlow()

    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle =
        withContext(Dispatchers.IO) {
            val (server, executor, port) = createLoopbackServer("polslhub-oauth-loopback")
            val callbackUrl = "http://127.0.0.1:$port/cb"
            val resultDeferred = CompletableDeferred<OAuthCallbackResult?>()
            val closed = AtomicBoolean(false)

            fun closeInternal() {
                if (closed.compareAndSet(false, true)) {
                    if (!resultDeferred.isCompleted) {
                        resultDeferred.complete(null)
                    }
                    runCatching { server.stop(0) }
                    runCatching { executor.shutdownNow() }
                }
            }

            server.createContext("/cb") { exchange ->
                handleCallbackRequest(
                    exchange = exchange,
                    onSuccess = { callback ->
                        resultDeferred.complete(callback)
                    },
                )
            }
            server.start()

            object : LocalOAuthServerHandle {
                override val callbackUrl: String = callbackUrl

                override suspend fun awaitCallback(timeoutMs: Long): OAuthCallbackResult? {
                    return try {
                        withTimeoutOrNull(timeoutMs.coerceAtLeast(1L)) {
                            resultDeferred.await()
                        }
                    } finally {
                        close()
                    }
                }

                override fun close() {
                    closeInternal()
                }
            }
        }

    override suspend fun startLocalOAuth2Server(): LocalOAuth2ServerHandle =
        withContext(Dispatchers.IO) {
            val (server, executor, port) = createLoopbackServer("polslhub-oauth2-loopback")
            val callbackUrl = "http://localhost:$port/cb"
            val resultDeferred = CompletableDeferred<OAuth2CallbackResult?>()
            val closed = AtomicBoolean(false)

            fun closeInternal() {
                if (closed.compareAndSet(false, true)) {
                    if (!resultDeferred.isCompleted) {
                        resultDeferred.complete(null)
                    }
                    runCatching { server.stop(0) }
                    runCatching { executor.shutdownNow() }
                }
            }

            server.createContext("/cb") { exchange ->
                handleOAuth2CallbackRequest(
                    exchange = exchange,
                    onResult = { callback ->
                        resultDeferred.complete(callback)
                    },
                )
            }
            server.start()

            object : LocalOAuth2ServerHandle {
                override val callbackUrl: String = callbackUrl

                override suspend fun awaitCallback(timeoutMs: Long): OAuth2CallbackResult? {
                    return try {
                        withTimeoutOrNull(timeoutMs.coerceAtLeast(1L)) {
                            resultDeferred.await()
                        }
                    } finally {
                        close()
                    }
                }

                override fun close() {
                    closeInternal()
                }
            }
        }

    private fun createLoopbackServer(threadName: String): Triple<HttpServer, java.util.concurrent.ExecutorService, Int> {
        val loopbackAddress = InetAddress.getByName("127.0.0.1")
        val server = HttpServer.create(InetSocketAddress(loopbackAddress, 0), 0)
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, threadName).apply { isDaemon = true }
        }
        server.executor = executor
        return Triple(server, executor, server.address.port)
    }

    private fun handleCallbackRequest(
        exchange: HttpExchange,
        onSuccess: (OAuthCallbackResult) -> Unit,
    ) {
        try {
            val params = parseQueryParams(exchange.requestURI.rawQuery)
            val oauthToken = params["oauth_token"]?.trim().orEmpty()
            val oauthVerifier = params["oauth_verifier"]?.trim().orEmpty()

            if (oauthToken.isNotEmpty() && oauthVerifier.isNotEmpty()) {
                writeHtmlResponse(
                    exchange = exchange,
                    statusCode = 200,
                    html = buildCardHtml(
                        pageTitle = "PolslHub — Autoryzacja USOS",
                        heading = "Autoryzacja USOS zakończona — możesz wrócić do aplikacji PolslHub",
                        body = "To okno przeglądarki możesz bezpiecznie zamknąć.",
                    ),
                )
                onSuccess(OAuthCallbackResult(oauthToken = oauthToken, oauthVerifier = oauthVerifier))
            } else {
                writeHtmlResponse(
                    exchange = exchange,
                    statusCode = 400,
                    html = buildCardHtml(
                        pageTitle = "PolslHub — Błąd autoryzacji",
                        heading = "Brak parametrów autoryzacji USOS",
                        body = "Nie otrzymano tokenu lub kodu weryfikacyjnego. Wróć do aplikacji PolslHub i spróbuj ponownie.",
                        isError = true,
                    ),
                )
            }
        } catch (_: Exception) {
            runCatching { exchange.close() }
        } finally {
            runCatching { exchange.close() }
        }
    }

    private fun handleOAuth2CallbackRequest(
        exchange: HttpExchange,
        onResult: (OAuth2CallbackResult) -> Unit,
    ) {
        try {
            val params = parseQueryParams(exchange.requestURI.rawQuery)
            val code = params["code"]?.trim()?.takeIf { it.isNotEmpty() }
            val state = params["state"]?.trim()?.takeIf { it.isNotEmpty() }
            val error = params["error"]?.trim()?.takeIf { it.isNotEmpty() }
            val errorDescription = params["error_description"]?.trim()?.takeIf { it.isNotEmpty() }

            when {
                code != null -> {
                    writeHtmlResponse(
                        exchange = exchange,
                        statusCode = 200,
                        html = buildCardHtml(
                            pageTitle = "PolslHub — Autoryzacja Outlook",
                            heading = "Autoryzacja Outlook zakończona — możesz wrócić do aplikacji PolslHub",
                            body = "Połączenie z pocztą studencką jest gotowe. To okno przeglądarki możesz zamknąć.",
                        ),
                    )
                    onResult(OAuth2CallbackResult(code = code, state = state))
                }
                error != null -> {
                    val detail = escapeHtml(errorDescription ?: error)
                    writeHtmlResponse(
                        exchange = exchange,
                        statusCode = 200,
                        html = buildCardHtml(
                            pageTitle = "PolslHub — Błąd autoryzacji Outlook",
                            heading = "Autoryzacja Outlook nie powiodła się",
                            body = "Szczegóły: $detail. Wróć do aplikacji PolslHub, aby zobaczyć instrukcję.",
                            isError = true,
                        ),
                    )
                    onResult(
                        OAuth2CallbackResult(
                            code = null,
                            state = state,
                            error = error,
                            errorDescription = errorDescription,
                        ),
                    )
                }
                else -> {
                    writeHtmlResponse(
                        exchange = exchange,
                        statusCode = 400,
                        html = buildCardHtml(
                            pageTitle = "PolslHub — Błąd autoryzacji Outlook",
                            heading = "Brak parametrów autoryzacji Outlook",
                            body = "Nie otrzymano kodu autoryzacyjnego ani opisu błędu. Wróć do aplikacji PolslHub i spróbuj ponownie.",
                            isError = true,
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            runCatching { exchange.close() }
        } finally {
            runCatching { exchange.close() }
        }
    }

    private fun writeHtmlResponse(exchange: HttpExchange, statusCode: Int, html: String) {
        val bytes = html.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "text/html; charset=utf-8")
        exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
            val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
            val key = URLDecoder.decode(rawKey, StandardCharsets.UTF_8)
            val value = URLDecoder.decode(rawVal, StandardCharsets.UTF_8)
            result[key] = value
        }
        return result
    }

    private fun escapeHtml(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    private fun buildCardHtml(
        pageTitle: String,
        heading: String,
        body: String,
        isError: Boolean = false,
    ): String {
        val badgeBg = if (isError) "rgba(225, 29, 72, 0.12)" else "rgba(3, 129, 254, 0.12)"
        val badgeColor = if (isError) "#be123c" else "#0381fe"
        return """
            <!doctype html>
            <html lang="pl">
            <head>
              <meta charset="utf-8" />
              <title>$pageTitle</title>
              <style>
                body {
                  font-family: "Segoe UI", system-ui, -apple-system, sans-serif;
                  background: #f2f6fc;
                  color: #0e1624;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  min-height: 100vh;
                  margin: 0;
                }
                .card {
                  background: rgba(255,255,255,0.94);
                  border-radius: 24px;
                  padding: 32px 36px;
                  box-shadow: 0 12px 32px rgba(3,129,254,0.10);
                  max-width: 460px;
                  text-align: center;
                }
                .badge {
                  display: inline-block;
                  background: $badgeBg;
                  color: $badgeColor;
                  font-weight: 600;
                  border-radius: 999px;
                  padding: 6px 14px;
                  font-size: 13px;
                  margin-bottom: 16px;
                }
                h1 { font-size: 20px; margin: 0 0 10px; }
                p { color: #526075; font-size: 14px; margin: 0; line-height: 1.5; word-break: break-word; }
              </style>
            </head>
            <body>
              <div class="card">
                <div class="badge">PolslHub</div>
                <h1>$heading</h1>
                <p>$body</p>
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
