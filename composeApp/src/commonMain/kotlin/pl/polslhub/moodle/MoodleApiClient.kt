package pl.polslhub.moodle

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import pl.polslhub.platform.createPolslHttpClient

open class MoodleException(
    message: String,
    val errorCode: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

class MoodleAuthException(
    message: String,
    errorCode: String? = null,
) : MoodleException(message, errorCode)

class MoodleInvalidTokenException(
    message: String,
    errorCode: String? = null,
) : MoodleException(message, errorCode)

class MoodleApiException(
    message: String,
    errorCode: String? = null,
    val httpStatus: Int? = null,
    cause: Throwable? = null,
) : MoodleException(message, errorCode, cause)

class MoodleParseException(
    message: String,
    cause: Throwable? = null,
) : MoodleException(message, cause = cause)

@Serializable
data class MoodleLoginResponse(
    val token: String = "",
    @SerialName("privatetoken")
    val privateToken: String? = null,
)

@Serializable
data class MoodleSiteInfo(
    val userid: Long = 0L,
    val username: String = "",
    val firstname: String = "",
    val lastname: String = "",
    val fullname: String = "",
    val sitename: String = "",
    val siteurl: String = "",
    val lang: String = "pl",
)

@Serializable
data class MoodleCourseDto(
    val id: Long = 0L,
    val shortname: String = "",
    val fullname: String = "",
    val displayname: String? = null,
    val visible: Int = 1,
    val summary: String? = null,
    val startdate: Long? = null,
    val enddate: Long? = null,
    val hidden: Boolean? = null,
)

@Serializable
data class MoodleActionEventsResponse(
    val events: List<MoodleCalendarEventDto> = emptyList(),
    val firstid: Long? = null,
    val lastid: Long? = null,
)

@Serializable
data class MoodleCalendarEventDto(
    val id: Long = 0L,
    val name: String = "",
    val description: String? = null,
    val modulename: String? = null,
    val instance: Long? = null,
    val eventtype: String? = null,
    val timestart: Long = 0L,
    val timesort: Long = 0L,
    val timeduration: Long = 0L,
    val visible: Int = 1,
    val url: String? = null,
    val course: MoodleEventCourseDto? = null,
    val action: MoodleEventActionDto? = null,
)

@Serializable
data class MoodleEventCourseDto(
    val id: Long = 0L,
    val fullname: String = "",
    val shortname: String = "",
)

@Serializable
data class MoodleEventActionDto(
    val name: String = "",
    val url: String? = null,
    val itemcount: Int = 0,
    val actionable: Boolean = false,
)

@Serializable
data class MoodleAssignmentsResponse(
    val courses: List<MoodleCourseAssignmentsDto> = emptyList(),
    val warnings: List<MoodleWarningDto> = emptyList(),
)

@Serializable
data class MoodleCourseAssignmentsDto(
    val id: Long = 0L,
    val fullname: String = "",
    val shortname: String = "",
    val timemodified: Long? = null,
    val assignments: List<MoodleAssignmentDto> = emptyList(),
)

@Serializable
data class MoodleAssignmentDto(
    val id: Long = 0L,
    val cmid: Long? = null,
    val course: Long = 0L,
    val name: String = "",
    val intro: String? = null,
    val duedate: Long = 0L,
    val cutoffdate: Long = 0L,
    val allowsubmissionsfromdate: Long = 0L,
    val timemodified: Long = 0L,
    val grade: Double? = null,
)

@Serializable
data class MoodleGradeReportResponse(
    val usergrades: List<MoodleUserGradesDto> = emptyList(),
    val warnings: List<MoodleWarningDto> = emptyList(),
)

@Serializable
data class MoodleUserGradesDto(
    val courseid: Long = 0L,
    val userid: Long = 0L,
    val userfullname: String? = null,
    val gradeitems: List<MoodleGradeItemDto> = emptyList(),
)

@Serializable
data class MoodleGradeItemDto(
    val id: Long = 0L,
    val itemname: String? = null,
    val itemtype: String? = null,
    val itemmodule: String? = null,
    val iteminstance: Long? = null,
    val graderaw: Double? = null,
    val gradeformatted: String? = null,
    val grademin: Double? = null,
    val grademax: Double? = null,
    val percentageformatted: String? = null,
    val feedback: String? = null,
    val gradedategraded: Long? = null,
)

@Serializable
data class MoodleCourseSectionDto(
    val id: Long = 0L,
    val name: String = "",
    val visible: Int = 1,
    val summary: String? = null,
    val section: Int = 0,
    val modules: List<MoodleCourseModuleDto> = emptyList(),
)

@Serializable
data class MoodleCourseModuleDto(
    val id: Long = 0L,
    val url: String? = null,
    val name: String = "",
    val instance: Long? = null,
    val modname: String = "",
    val modplural: String? = null,
    val description: String? = null,
    val visible: Int = 1,
    val contents: List<MoodleModuleContentDto> = emptyList(),
)

@Serializable
data class MoodleModuleContentDto(
    val type: String = "",
    val filename: String = "",
    val filepath: String? = null,
    val filesize: Long? = null,
    val fileurl: String? = null,
    val timemodified: Long? = null,
    val mimetype: String? = null,
)

@Serializable
data class MoodleWarningDto(
    val item: String? = null,
    val itemid: Long? = null,
    val warningcode: String? = null,
    val message: String? = null,
)

/**
 * Ktor REST client for Polsl Moodle instances (`https://platforma.polsl.pl/<slug>/...`).
 *
 * Security & resilience rules:
 * - Strictly targets `platforma.polsl.pl` only.
 * - Never logs usernames, passwords, or tokens.
 * - Detects Moodle HTTP 200 error payloads (`login/token.php` and `webservice/rest/server.php`).
 * - Retries transient 5xx / timeout / network errors twice (default 2_000ms, 5_000ms).
 */
class MoodleApiClient(
    private val httpClient: HttpClient = defaultHttpClient(),
    private val retryDelaysMs: List<Long> = listOf(2_000L, 5_000L),
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    /**
     * Authenticates with `POST {baseUrl}/login/token.php` and returns a Moodle WebService token.
     * Password is only sent in the form body and never stored or logged.
     */
    suspend fun login(baseUrl: String, username: String, password: String): MoodleLoginResponse {
        val normalizedBase = PolslMoodleCatalog.normalizeBaseUrl(baseUrl)
        val trimmedUser = username.trim()
        if (trimmedUser.isEmpty() || password.isEmpty()) {
            throw MoodleAuthException("Podaj nazwę użytkownika i hasło Moodle.", "missingparam")
        }

        val bodyText = executeTextWithRetry {
            httpClient.post("$normalizedBase/login/token.php") {
                setBody(
                    FormDataContent(
                        Parameters.build {
                            append("username", trimmedUser)
                            append("password", password)
                            append("service", MOBILE_SERVICE)
                        },
                    ),
                )
            }
        }

        val root = parseJsonElement(bodyText)
        if (root is JsonObject) {
            val error = root["error"]?.jsonPrimitive?.contentOrNull
            val errorCode = root["errorcode"]?.jsonPrimitive?.contentOrNull
            val exception = root["exception"]?.jsonPrimitive?.contentOrNull
            if (error != null || exception != null || errorCode != null) {
                val msg = formatLoginErrorMessage(errorCode, error ?: root["message"]?.jsonPrimitive?.contentOrNull)
                throw MoodleAuthException(msg, errorCode)
            }
        }

        val loginResponse = decodePayload<MoodleLoginResponse>(bodyText, "login")
        if (loginResponse.token.isBlank()) {
            throw MoodleAuthException("Serwer Moodle nie zwrócił tokenu dostępu.")
        }
        return loginResponse
    }

    suspend fun getSiteInfo(baseUrl: String, token: String): MoodleSiteInfo {
        val bodyText = callRestFunction(baseUrl, token, "core_webservice_get_site_info")
        val info = decodePayload<MoodleSiteInfo>(bodyText, "core_webservice_get_site_info")
        if (info.userid <= 0L) {
            throw MoodleParseException("Odpowiedź core_webservice_get_site_info nie zawiera poprawnego userid.")
        }
        return info
    }

    suspend fun getUserCourses(baseUrl: String, token: String, userId: Long): List<MoodleCourseDto> {
        val bodyText = callRestFunction(
            baseUrl = baseUrl,
            token = token,
            wsFunction = "core_enrol_get_users_courses",
            extraParams = listOf(
                "userid" to userId.toString(),
                "returnusercount" to "0",
            ),
        )
        return decodePayload<List<MoodleCourseDto>>(bodyText, "core_enrol_get_users_courses")
    }

    suspend fun getActionEventsByTimesortPage(
        baseUrl: String,
        token: String,
        timesortFromSec: Long,
        limitNum: Int = 50,
        afterEventId: Long? = null,
        timesortToSec: Long? = null,
    ): MoodleActionEventsResponse {
        val boundedLimit = limitNum.coerceIn(1, 50)
        val params = buildList {
            add("timesortfrom" to timesortFromSec.toString())
            if (timesortToSec != null) {
                add("timesortto" to timesortToSec.toString())
            }
            if (afterEventId != null) {
                add("aftereventid" to afterEventId.toString())
            }
            add("limitnum" to boundedLimit.toString())
            add("limittononsuspendedevents" to "1")
        }
        val bodyText = callRestFunction(
            baseUrl = baseUrl,
            token = token,
            wsFunction = "core_calendar_get_action_events_by_timesort",
            extraParams = params,
        )
        return decodePayload<MoodleActionEventsResponse>(bodyText, "core_calendar_get_action_events_by_timesort")
    }

    suspend fun getActionEventsByTimesort(
        baseUrl: String,
        token: String,
        timesortFromSec: Long,
        limitNum: Int = 50,
        timesortToSec: Long? = null,
    ): List<MoodleCalendarEventDto> {
        val boundedLimit = limitNum.coerceIn(1, 50)
        val collected = mutableListOf<MoodleCalendarEventDto>()
        var cursor: Long? = null
        var previousCursor: Long? = null
        val maxPages = 20

        for (page in 0 until maxPages) {
            val response = getActionEventsByTimesortPage(
                baseUrl = baseUrl,
                token = token,
                timesortFromSec = timesortFromSec,
                limitNum = boundedLimit,
                afterEventId = cursor,
                timesortToSec = timesortToSec,
            )
            collected += response.events
            val nextCursor = response.lastid
            if (response.events.size < boundedLimit || nextCursor == null || nextCursor == previousCursor) {
                break
            }
            previousCursor = nextCursor
            cursor = nextCursor
        }
        return collected
    }

    suspend fun getAssignments(
        baseUrl: String,
        token: String,
        courseIds: List<Long>,
    ): MoodleAssignmentsResponse {
        val params = courseIds.mapIndexed { index, courseId ->
            "courseids[$index]" to courseId.toString()
        }
        val bodyText = callRestFunction(
            baseUrl = baseUrl,
            token = token,
            wsFunction = "mod_assign_get_assignments",
            extraParams = params,
        )
        return decodePayload<MoodleAssignmentsResponse>(bodyText, "mod_assign_get_assignments")
    }

    suspend fun getGradeItems(
        baseUrl: String,
        token: String,
        courseId: Long,
        userId: Long,
    ): List<MoodleGradeItemDto> {
        val bodyText = callRestFunction(
            baseUrl = baseUrl,
            token = token,
            wsFunction = "gradereport_user_get_grade_items",
            extraParams = listOf(
                "courseid" to courseId.toString(),
                "userid" to userId.toString(),
            ),
        )
        val report = decodePayload<MoodleGradeReportResponse>(bodyText, "gradereport_user_get_grade_items")
        return report.usergrades.flatMap { it.gradeitems }
    }

    suspend fun getCourseContents(
        baseUrl: String,
        token: String,
        courseId: Long,
    ): List<MoodleCourseSectionDto> {
        val bodyText = callRestFunction(
            baseUrl = baseUrl,
            token = token,
            wsFunction = "core_course_get_contents",
            extraParams = listOf("courseid" to courseId.toString()),
        )
        return decodePayload<List<MoodleCourseSectionDto>>(bodyText, "core_course_get_contents")
    }

    /**
     * Downloads a file from `https://platforma.polsl.pl/...`, appending `token` safely.
     */
    suspend fun downloadFile(fileUrl: String, token: String): ByteArray {
        val validatedUrl = PolslMoodleCatalog.validatePolslUrl(fileUrl)
        if (token.isBlank()) {
            throw MoodleInvalidTokenException("Brak tokenu Moodle do pobrania pliku.", "invalidtoken")
        }
        val downloadUrl = appendTokenToFileUrl(validatedUrl, token)

        val response = executeResponseWithRetry {
            httpClient.get(downloadUrl)
        }
        val contentType = response.contentType()
        val bytes = response.readRawBytes()
        if (contentType?.match(ContentType.Application.Json) == true || looksLikeJsonObject(bytes)) {
            val text = bytes.decodeToString()
            checkRestErrorEnvelope(text)
        }
        return bytes
    }

    private suspend fun callRestFunction(
        baseUrl: String,
        token: String,
        wsFunction: String,
        extraParams: List<Pair<String, String>> = emptyList(),
    ): String {
        val normalizedBase = PolslMoodleCatalog.normalizeBaseUrl(baseUrl)
        if (token.isBlank()) {
            throw MoodleInvalidTokenException("Brak tokenu Moodle.", "invalidtoken")
        }

        val bodyText = executeTextWithRetry {
            httpClient.post("$normalizedBase/webservice/rest/server.php") {
                setBody(
                    FormDataContent(
                        Parameters.build {
                            append("wstoken", token)
                            append("wsfunction", wsFunction)
                            append("moodlewsrestformat", "json")
                            for ((k, v) in extraParams) {
                                append(k, v)
                            }
                        },
                    ),
                )
            }
        }

        checkRestErrorEnvelope(bodyText)
        return bodyText
    }

    private suspend fun executeTextWithRetry(request: suspend () -> HttpResponse): String {
        val response = executeResponseWithRetry(request)
        return response.bodyAsText()
    }

    private suspend fun executeResponseWithRetry(request: suspend () -> HttpResponse): HttpResponse {
        var lastError: Throwable? = null
        var lastStatus: Int? = null

        for (attempt in 0..retryDelaysMs.size) {
            try {
                val response = request()
                val status = response.status.value
                when {
                    status in 200..299 -> return response
                    status in 500..599 -> {
                        lastStatus = status
                        if (attempt < retryDelaysMs.size) {
                            delay(retryDelaysMs[attempt])
                            continue
                        }
                        throw MoodleApiException(
                            message = "Serwer Moodle zwrócił błąd HTTP $status.",
                            httpStatus = status,
                        )
                    }
                    else -> {
                        val body = runCatching { response.bodyAsText() }.getOrNull()
                        if (!body.isNullOrBlank()) {
                            checkRestErrorEnvelope(body)
                        }
                        throw MoodleApiException(
                            message = "Błąd zapytania Moodle (HTTP $status).",
                            httpStatus = status,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: MoodleException) {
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

        val safeReason = formatSafeConnectionError(lastError)
        throw MoodleApiException(
            message = buildString {
                append("Nie udało się połączyć z Moodle")
                if (lastStatus != null) {
                    append(" (HTTP ").append(lastStatus).append(')')
                }
                if (safeReason != null) {
                    append(": ").append(safeReason)
                }
                append('.')
            },
            httpStatus = lastStatus,
            cause = lastError,
        )
    }

    private fun parseJsonElement(bodyText: String): JsonElement {
        if (bodyText.isBlank()) {
            throw MoodleParseException("Serwer Moodle zwrócił pustą odpowiedź.")
        }
        return try {
            json.parseToJsonElement(bodyText)
        } catch (e: SerializationException) {
            throw MoodleParseException("Nie udało się odczytać odpowiedzi JSON z Moodle.", e)
        } catch (e: IllegalArgumentException) {
            throw MoodleParseException("Niepoprawny format JSON w odpowiedzi Moodle.", e)
        }
    }

    private inline fun <reified T> decodePayload(bodyText: String, endpoint: String): T {
        if (bodyText.isBlank()) {
            throw MoodleParseException("Pusta odpowiedź z Moodle ($endpoint).")
        }
        return try {
            json.decodeFromString<T>(bodyText)
        } catch (e: SerializationException) {
            throw MoodleParseException("Nie udało się sparsować danych Moodle ($endpoint).", e)
        } catch (e: IllegalArgumentException) {
            throw MoodleParseException("Niepoprawne dane Moodle ($endpoint).", e)
        }
    }

    private fun checkRestErrorEnvelope(bodyText: String) {
        val trimmed = bodyText.trimStart()
        if (!trimmed.startsWith("{")) return
        val obj = runCatching { json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull() ?: return
        val exception = obj["exception"]?.jsonPrimitive?.contentOrNull
        val errorCode = obj["errorcode"]?.jsonPrimitive?.contentOrNull
        val message = obj["message"]?.jsonPrimitive?.contentOrNull
            ?: obj["error"]?.jsonPrimitive?.contentOrNull

        if (exception == null && errorCode == null && obj["error"] == null) return

        val normalizedCode = errorCode?.lowercase()
        if (normalizedCode in TOKEN_ERROR_CODES) {
            throw MoodleInvalidTokenException(
                message = message ?: "Token Moodle wygasł lub jest nieprawidłowy. Zaloguj się ponownie.",
                errorCode = errorCode,
            )
        }
        throw MoodleApiException(
            message = message ?: "Błąd usługi Moodle (${errorCode ?: exception ?: "nieznany"}).",
            errorCode = errorCode,
        )
    }

    private fun formatLoginErrorMessage(errorCode: String?, rawError: String?): String =
        when (errorCode?.lowercase()) {
            "invalidlogin" -> rawError?.takeIf { it.isNotBlank() } ?: "Nieprawidłowa nazwa użytkownika lub hasło."
            "missingparam" -> "Brak wymaganego pola logowania."
            "enablewsdescription" -> "Usługi mobilne (Web Services) są wyłączone na tej instancji Moodle."
            else -> rawError?.takeIf { it.isNotBlank() } ?: "Logowanie do Moodle nie powiodło się."
        }

    private fun looksLikeJsonObject(bytes: ByteArray): Boolean {
        for (b in bytes) {
            val ch = b.toInt().toChar()
            if (ch.isWhitespace()) continue
            return ch == '{'
        }
        return false
    }

    companion object {
        const val MOBILE_SERVICE: String = "moodle_mobile_app"
        private val TOKEN_ERROR_CODES: Set<String> = setOf("invalidtoken", "accessexception")

        fun defaultHttpClient(): HttpClient = createPolslHttpClient()

        internal fun formatSafeConnectionError(error: Throwable?): String? {
            if (error == null) return null
            var cur: Throwable? = error
            var depth = 0
            while (cur != null && depth < 8) {
                val name = cur::class.simpleName
                if (name != null) {
                    if (name.contains("SSL", ignoreCase = true) ||
                        name.contains("Cert", ignoreCase = true) ||
                        name.contains("Handshake", ignoreCase = true)
                    ) {
                        return "błąd certyfikatu SSL ($name)"
                    }
                    if (name.contains("Timeout", ignoreCase = true)) {
                        return "przekroczono czas połączenia ($name)"
                    }
                }
                cur = cur.cause
                depth++
            }
            return error::class.simpleName
        }

        internal fun appendTokenToFileUrl(fileUrl: String, token: String): String {
            val encodedToken = token.encodeURLParameter()
            val hashIndex = fileUrl.indexOf('#')
            val basePart = if (hashIndex >= 0) fileUrl.substring(0, hashIndex) else fileUrl
            val fragmentPart = if (hashIndex >= 0) fileUrl.substring(hashIndex) else ""
            val separator = if ('?' in basePart) '&' else '?'
            return "$basePart${separator}token=$encodedToken$fragmentPart"
        }

        /**
         * Strips simple Moodle HTML markup (descriptions, intros, feedback) into clean readable text.
         */
        fun stripHtml(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            var text = raw
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replace(Regex("(?i)<br\\s*/?>"), "\n")
                .replace(Regex("(?i)</(p|div|h[1-6]|tr|blockquote)>"), "\n")
                .replace(Regex("(?i)</li>"), "\n")
                .replace(Regex("(?i)<li[^>]*>"), "• ")
                .replace(Regex("<[^>]+>"), "")

            text = decodeHtmlEntities(text)

            val cleanedLines = text.lines()
                .map { line -> line.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
            val result = StringBuilder()
            var emptyRun = 0
            for (line in cleanedLines) {
                if (line.isEmpty()) {
                    emptyRun++
                    if (result.isNotEmpty() && emptyRun <= 1) {
                        result.append('\n')
                    }
                } else {
                    emptyRun = 0
                    if (result.isNotEmpty() && result.last() != '\n') {
                        result.append('\n')
                    }
                    result.append(line)
                }
            }
            val finalStr = result.toString().trim()
            return finalStr.ifEmpty { null }
        }

        private fun decodeHtmlEntities(input: String): String {
            var out = input
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&ndash;", "–")
                .replace("&mdash;", "—")
                .replace("&hellip;", "...")
                .replace("&laquo;", "«")
                .replace("&raquo;", "»")

            out = Regex("&#(\\d+);").replace(out) { match ->
                codePointToString(match.groupValues[1].toIntOrNull()) ?: match.value
            }
            out = Regex("&#x([0-9a-fA-F]+);").replace(out) { match ->
                codePointToString(match.groupValues[1].toIntOrNull(16)) ?: match.value
            }
            return out
        }

        private fun codePointToString(code: Int?): String? {
            if (code == null || code !in 1..0x10FFFF || code in 0xD800..0xDFFF) return null
            return if (code <= 0xFFFF) {
                code.toChar().toString()
            } else {
                val offset = code - 0x10000
                charArrayOf(
                    (0xD800 + (offset ushr 10)).toChar(),
                    (0xDC00 + (offset and 0x3FF)).toChar(),
                ).concatToString()
            }
        }
    }
}
