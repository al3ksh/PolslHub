package pl.polslhub.mail

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.encodeURLParameter
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.polslhub.moodle.MoodleApiClient

@Serializable
data class OutlookUserProfile(
    val displayName: String? = null,
    val mail: String? = null,
    val userPrincipalName: String? = null,
) {
    fun resolvedEmail(): String? =
        mail?.trim()?.takeIf { it.isNotEmpty() }
            ?: userPrincipalName?.trim()?.takeIf { it.isNotEmpty() }
}

data class OutlookGraphMessageItem(
    val id: String,
    val subject: String,
    val senderName: String,
    val senderEmail: String,
    val preview: String,
    val bodyText: String? = null,
    val receivedEpochMs: Long,
    val isRead: Boolean,
    val hasAttachments: Boolean,
    val webLink: String? = null,
    val importance: String = "normal",
)

@Serializable
internal data class GraphMessagesEnvelopeDto(
    val value: List<GraphMessageDto> = emptyList(),
)

@Serializable
internal data class GraphMessageDto(
    val id: String = "",
    val subject: String? = null,
    val bodyPreview: String? = null,
    val body: GraphItemBodyDto? = null,
    val from: GraphRecipientDto? = null,
    val receivedDateTime: String? = null,
    val isRead: Boolean = false,
    val hasAttachments: Boolean = false,
    val webLink: String? = null,
    val importance: String? = null,
)

@Serializable
internal data class GraphItemBodyDto(
    val contentType: String? = null,
    val content: String? = null,
)

@Serializable
internal data class GraphRecipientDto(
    val emailAddress: GraphEmailAddressDto? = null,
)

@Serializable
internal data class GraphEmailAddressDto(
    val name: String? = null,
    val address: String? = null,
)

/**
 * Microsoft Graph v1.0 read-only REST client for Outlook mail (`User.Read`, `Mail.Read`).
 *
 * Strictly communicates only with `https://graph.microsoft.com/v1.0/`, uses resilient JSON
 * decoding, retries transient 5xx/network failures twice, and never logs bearer tokens.
 */
class OutlookGraphClient(
    private val httpClient: HttpClient,
    private val retryDelaysMs: List<Long> = DEFAULT_RETRY_DELAYS_MS,
    private val clockMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun getMe(accessToken: String): OutlookUserProfile {
        val url = "$GRAPH_BASE_URL/me?${selectQuery("displayName,mail,userPrincipalName")}"
        val bodyText = executeGetWithRetry(url, accessToken)
        return decodePayload<OutlookUserProfile>(bodyText, "/me")
    }

    suspend fun listInboxMessages(
        accessToken: String,
        top: Int = 40,
    ): List<OutlookGraphMessageItem> {
        val boundedTop = top.coerceIn(1, 100)
        val query = listOf(
            "\$top" to boundedTop.toString(),
            "\$orderby" to "receivedDateTime desc",
            "\$select" to "id,subject,bodyPreview,from,receivedDateTime,isRead,hasAttachments,webLink,importance",
        ).joinToString("&") { (k, v) -> "$k=${v.encodeURLParameter()}" }
        val url = "$GRAPH_BASE_URL/me/mailFolders/inbox/messages?$query"
        val bodyText = executeGetWithRetry(url, accessToken)
        val envelope = decodePayload<GraphMessagesEnvelopeDto>(bodyText, "/me/mailFolders/inbox/messages")
        return envelope.value.mapNotNull { dto ->
            if (dto.id.isBlank()) null else dto.toDomain(includeBody = false)
        }
    }

    suspend fun getMessageBody(
        accessToken: String,
        messageId: String,
    ): OutlookGraphMessageItem {
        val cleanId = messageId.trim()
        require(cleanId.isNotEmpty()) { "Wymagany jest identyfikator wiadomości (messageId)." }
        val query = selectQuery("id,subject,body,from,receivedDateTime,isRead,hasAttachments,webLink,importance")
        val url = "$GRAPH_BASE_URL/me/messages/${cleanId.encodeURLPathPart()}?$query"
        val bodyText = executeGetWithRetry(url, accessToken)
        val dto = decodePayload<GraphMessageDto>(bodyText, "/me/messages/{id}")
        if (dto.id.isBlank()) {
            throw OutlookApiException("Odpowiedź Microsoft Graph nie zawiera identyfikatora wiadomości.")
        }
        return dto.toDomain(includeBody = true)
    }

    private fun GraphMessageDto.toDomain(includeBody: Boolean): OutlookGraphMessageItem {
        val senderEmail = from?.emailAddress?.address?.trim().orEmpty()
        val senderName = from?.emailAddress?.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: senderEmail.ifEmpty { "Nieznany nadawca" }
        val normalizedSubject = subject?.trim()?.takeIf { it.isNotEmpty() } ?: "(Brak tematu)"
        val normalizedPreview = bodyPreview
            ?.replace("\r\n", " ")
            ?.replace('\n', ' ')
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            .orEmpty()
        val receivedMs = receivedDateTime
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { raw -> runCatching { Instant.parse(raw).toEpochMilliseconds() }.getOrNull() }
            ?: clockMillis()
        val parsedBody = if (includeBody) {
            htmlToPlainText(body?.content, body?.contentType)
        } else {
            null
        }
        val normalizedImportance = importance?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: "normal"

        return OutlookGraphMessageItem(
            id = id.trim(),
            subject = normalizedSubject,
            senderName = senderName,
            senderEmail = senderEmail,
            preview = normalizedPreview,
            bodyText = parsedBody,
            receivedEpochMs = receivedMs,
            isRead = isRead,
            hasAttachments = hasAttachments,
            webLink = webLink?.trim()?.takeIf { it.isNotEmpty() },
            importance = normalizedImportance,
        )
    }

    private suspend fun executeGetWithRetry(
        url: String,
        accessToken: String,
    ): String {
        require(url.startsWith("$GRAPH_BASE_URL/")) {
            "Dozwolone są wyłącznie zapytania do $GRAPH_BASE_URL/."
        }
        if (accessToken.isBlank()) {
            throw OutlookAuthExpiredException("Brak tokenu dostępu Outlook.")
        }

        var lastError: Throwable? = null
        var lastStatus: Int? = null

        for (attempt in 0..retryDelaysMs.size) {
            try {
                val response: HttpResponse = httpClient.get(url) {
                    header(HttpHeaders.Authorization, "Bearer $accessToken")
                    header(HttpHeaders.Accept, "application/json")
                }
                val status = response.status.value
                val body = response.bodyAsText()
                when {
                    status in 200..299 -> return body
                    status == 401 -> {
                        throw OutlookAuthExpiredException("Sesja Microsoft Graph wygasła (HTTP 401).")
                    }
                    status in 500..599 -> {
                        lastStatus = status
                        if (attempt < retryDelaysMs.size) {
                            delay(retryDelaysMs[attempt])
                            continue
                        }
                        throw OutlookApiException(
                            message = "Serwer poczty Microsoft Graph zwrócił błąd HTTP $status.",
                            httpStatus = status,
                        )
                    }
                    else -> {
                        throw parseGraphError(status, body)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutlookException) {
                throw e
            } catch (e: IllegalArgumentException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                if (attempt < retryDelaysMs.size) {
                    delay(retryDelaysMs[attempt])
                    continue
                }
            }
        }

        throw OutlookApiException(
            message = "Nie udało się połączyć z Microsoft Graph${lastStatus?.let { " (HTTP $it)" } ?: ""}.",
            httpStatus = lastStatus,
            cause = lastError,
        )
    }

    private fun parseGraphError(httpStatus: Int, bodyText: String): OutlookException {
        val root = runCatching { json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
        val errorObj = runCatching { root?.get("error")?.jsonObject }.getOrNull()
        val code = errorObj?.get("code")?.jsonPrimitive?.contentOrNull
        val message = errorObj?.get("message")?.jsonPrimitive?.contentOrNull

        if (httpStatus == 403) {
            val classified = OutlookAuthClient.classifyOAuthError(
                error = code,
                errorDescription = message,
                rawBody = bodyText,
                httpStatus = httpStatus,
            )
            if (classified is OutlookAdminConsentRequiredException) {
                return classified
            }
        }

        return OutlookApiException(
            message = message?.takeIf { it.isNotBlank() }
                ?: "Błąd Microsoft Graph (HTTP $httpStatus).",
            httpStatus = httpStatus,
            errorCode = code,
        )
    }

    private inline fun <reified T> decodePayload(bodyText: String, endpoint: String): T {
        if (bodyText.isBlank()) {
            throw OutlookApiException("Pusta odpowiedź z Microsoft Graph ($endpoint).")
        }
        return try {
            json.decodeFromString<T>(bodyText)
        } catch (e: SerializationException) {
            throw OutlookApiException("Nie udało się sparsować odpowiedzi Microsoft Graph ($endpoint).", cause = e)
        } catch (e: IllegalArgumentException) {
            throw OutlookApiException("Niepoprawne dane Microsoft Graph ($endpoint).", cause = e)
        }
    }

    private fun selectQuery(fields: String): String = "\$select=${fields.encodeURLParameter()}"

    companion object {
        const val GRAPH_BASE_URL: String = "https://graph.microsoft.com/v1.0"
        val DEFAULT_RETRY_DELAYS_MS: List<Long> = listOf(1_500L, 3_500L)

        /**
         * Converts Microsoft Graph message body (`html` or `text`) into readable plain text.
         * Returns `""` when the fetched body has no visible text so offline caching knows it was fetched.
         */
        fun htmlToPlainText(rawContent: String?, contentType: String? = "html"): String {
            if (rawContent.isNullOrBlank()) return ""
            if (contentType.equals("text", ignoreCase = true)) {
                return rawContent
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .trim()
            }

            val withoutInvisibleBlocks = rawContent
                .replace(Regex("(?is)<head\\b[^>]*>.*?</head>"), "")
                .replace(Regex("(?is)<style\\b[^>]*>.*?</style>"), "")
                .replace(Regex("(?is)<script\\b[^>]*>.*?</script>"), "")
                .replace(Regex("(?s)<!--.*?-->"), "")
                .replace(Regex("(?i)</(td|th)>"), " ")

            return MoodleApiClient.stripHtml(withoutInvisibleBlocks).orEmpty()
        }
    }
}
