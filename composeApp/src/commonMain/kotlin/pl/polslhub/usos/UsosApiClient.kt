package pl.polslhub.usos

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * Ktor-based client for `https://usosapi.polsl.pl/` (USOS API 7.3.1).
 *
 * Enforces `usosapi.polsl.pl` HTTPS endpoints, signs requests with OAuth 1.0a HMAC-SHA1,
 * retries transient 5xx/network errors twice (default 2s, 5s), maps HTTP 401 and
 * HTTP 400 `method_forbidden` (`user_missing`) to [UsosAuthExpiredException], and maps
 * HTTP 400 `method_forbidden` (`scope_missing`) to [UsosScopeMissingException].
 */
class UsosApiClient(
    private val httpClient: HttpClient,
    private val oauthClient: UsosOAuthClient,
    private val signer: OAuth1Signer = OAuth1Signer(),
    private val baseUrl: String = UsosOAuthClient.DEFAULT_BASE_URL,
    private val retryDelaysMs: List<Long> = DEFAULT_RETRY_DELAYS_MS,
    internal val json: Json = defaultJson,
) {
    /**
     * Invoked when USOS answers with rate limiting (HTTP 429, a final HTTP 503 after retries, or an
     * error body that mentions throttling). The app layer uses it to back off to a slower schedule.
     */
    @kotlin.concurrent.Volatile
    var onThrottled: ((statusCode: Int, detail: String?) -> Unit)? = null

    init {
        UsosOAuthClient.validateUsosBaseUrl(baseUrl)
    }

    suspend fun getCurrentUser(): UsosUserDto {
        val raw = signedGet(
            path = "services/users/user",
            queryParams = mapOf(
                "fields" to "id|first_name|middle_names|last_name|sex|titles|student_status|staff_status|profile_url",
            ),
            requireConsumer = true,
        )
        val user = decodeOrThrow<UsosUserDto?>(raw, "services/users/user")
        return user ?: throw UsosAuthExpiredException(
            message = "Brak zalogowanego użytkownika USOS.",
            errorCode = "method_forbidden",
            reason = "user_missing",
        )
    }

    suspend fun getTermsIndex(
        termType: String? = "semester",
        activeOnly: Boolean = false,
    ): List<UsosTermDto> {
        val params = linkedMapOf<String, String>()
        if (!termType.isNullOrBlank()) {
            params["term_type"] = termType
        }
        params["active_only"] = activeOnly.toString()
        val raw = signedGet(
            path = "services/terms/terms_index",
            queryParams = params,
            requireConsumer = false,
        )
        return decodeOrThrow(raw, "services/terms/terms_index")
    }

    suspend fun getTerm(termId: String): UsosTermDto {
        val raw = signedGet(
            path = "services/terms/term",
            queryParams = mapOf("term_id" to termId),
            requireConsumer = false,
        )
        return decodeOrThrow(raw, "services/terms/term")
    }

    suspend fun getUserTimetable(startDate: LocalDate, days: Int = 7): List<UsosActivityDto> {
        validateDays(days)
        val raw = signedGet(
            path = "services/tt/user",
            queryParams = mapOf(
                "start" to startDate.toString(),
                "days" to days.toString(),
                "fields" to TIMETABLE_FIELDS,
            ),
            requireConsumer = true,
        )
        return decodeOrThrow(raw, "services/tt/user")
    }

    suspend fun getStaffTimetable(
        userId: String,
        startDate: LocalDate,
        days: Int = 7,
    ): List<UsosActivityDto> {
        validateDays(days)
        val raw = signedGet(
            path = "services/tt/staff",
            queryParams = mapOf(
                "user_id" to userId,
                "start" to startDate.toString(),
                "days" to days.toString(),
                "fields" to TIMETABLE_FIELDS,
            ),
            requireConsumer = false,
        )
        return decodeOrThrow(raw, "services/tt/staff")
    }

    suspend fun getRoomTimetable(
        roomId: String,
        startDate: LocalDate,
        days: Int = 7,
    ): List<UsosActivityDto> {
        validateDays(days)
        val raw = signedGet(
            path = "services/tt/room",
            queryParams = mapOf(
                "room_id" to roomId,
                "start" to startDate.toString(),
                "days" to days.toString(),
                "fields" to TIMETABLE_FIELDS,
            ),
            requireConsumer = true,
        )
        return decodeOrThrow(raw, "services/tt/room")
    }

    suspend fun getClassgroupTimetable(
        unitId: String,
        groupNumber: Int,
        startDate: LocalDate,
        days: Int = 7,
    ): List<UsosActivityDto> {
        validateDays(days)
        val raw = signedGet(
            path = "services/tt/classgroup",
            queryParams = mapOf(
                "unit_id" to unitId,
                "group_number" to groupNumber.toString(),
                "start" to startDate.toString(),
                "days" to days.toString(),
                "fields" to TIMETABLE_FIELDS,
            ),
            requireConsumer = false,
        )
        return decodeOrThrow(raw, "services/tt/classgroup")
    }

    /**
     * Resolves lecturers in sequential batches (50 IDs per call) via `services/users/users`.
     */
    suspend fun getUsersByIds(userIds: List<Int>): Map<String, UsosUserDto?> {
        val uniqueIds = userIds.distinct()
        if (uniqueIds.isEmpty()) return emptyMap()

        val result = linkedMapOf<String, UsosUserDto?>()
        for (chunk in uniqueIds.chunked(MAX_BATCH_IDS)) {
            val raw = signedGet(
                path = "services/users/users",
                queryParams = mapOf(
                    "user_ids" to chunk.joinToString("|"),
                    "fields" to "id|first_name|last_name|titles",
                ),
                requireConsumer = true,
            )
            val batch = decodeOrThrow<Map<String, UsosUserDto?>>(raw, "services/users/users")
            result.putAll(batch)
        }
        return result
    }

    suspend fun searchTeachers(
        query: String,
        num: Int = 20,
        start: Int = 0,
    ): List<UsosTeacherSearchItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val boundedNum = num.coerceIn(1, 20)
        val boundedStart = start.coerceIn(0, 100)
        val raw = signedGet(
            path = "services/users/search2",
            queryParams = mapOf(
                "lang" to "pl",
                "among" to "current_teachers",
                "query" to trimmed,
                "num" to boundedNum.toString(),
                "start" to boundedStart.toString(),
                "fields" to "items[user[id|first_name|last_name|titles]|match]|next_page",
            ),
            requireConsumer = true,
        )
        val parsed = decodeOrThrow<UsosUserSearchResponseDto>(raw, "services/users/search2")
        return parsed.items.mapNotNull { item ->
            val user = item.user ?: return@mapNotNull null
            if (user.id.isBlank()) return@mapNotNull null
            val displayName = user.fullDisplayName().ifBlank { stripHtmlTags(item.match.orEmpty()) }
            UsosTeacherSearchItem(
                userId = user.id,
                displayName = displayName,
                matchText = stripHtmlTags(item.match.orEmpty()).ifBlank { displayName },
                titlesBefore = user.titles?.before?.takeIf { it.isNotBlank() },
                titlesAfter = user.titles?.after?.takeIf { it.isNotBlank() },
            )
        }
    }

    suspend fun getBuildingIndex(): List<UsosBuildingDto> {
        val raw = signedGet(
            path = "services/geo/building_index",
            queryParams = mapOf("fields" to "id|name"),
            requireConsumer = false,
        )
        return decodeOrThrow(raw, "services/geo/building_index")
    }

    suspend fun getBuildingWithRooms(buildingId: String): UsosBuildingDto {
        val raw = signedGet(
            path = "services/geo/building2",
            queryParams = mapOf(
                "building_id" to buildingId,
                "fields" to "id|name|rooms[id|number|type|capacity]",
            ),
            requireConsumer = false,
        )
        return decodeOrThrow(raw, "services/geo/building2")
    }

    suspend fun getLatestGrades(days: Int = 30): List<UsosGradeDto> {
        val raw = signedGet(
            path = "services/grades/latest",
            queryParams = mapOf(
                "days" to days.coerceAtLeast(1).toString(),
                "fields" to LATEST_GRADES_FIELDS,
            ),
            requireConsumer = true,
        )
        return decodeOrThrow(raw, "services/grades/latest")
    }

    suspend fun getGradesByTerms(
        termIds: List<String>,
    ): Map<String, Map<String, UsosCourseGradesBlockDto?>?> {
        val uniqueTerms = termIds.filter { it.isNotBlank() }.distinct()
        if (uniqueTerms.isEmpty()) return emptyMap()
        val raw = signedGet(
            path = "services/grades/terms2",
            queryParams = mapOf(
                "term_ids" to uniqueTerms.joinToString("|"),
                "fields" to PRIMARY_GRADE_FIELDS,
            ),
            requireConsumer = true,
        )
        return decodeOrThrow(raw, "services/grades/terms2")
    }

    suspend fun getCoursesByIds(courseIds: List<String>): Map<String, UsosCourseDto?> {
        val unique = courseIds.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyMap()

        val result = linkedMapOf<String, UsosCourseDto?>()
        for (chunk in unique.chunked(MAX_BATCH_IDS)) {
            val raw = signedGet(
                path = "services/courses/courses",
                queryParams = mapOf(
                    "course_ids" to chunk.joinToString("|"),
                    "fields" to COURSE_FIELDS,
                ),
                requireConsumer = false,
            )
            val batch = decodeOrThrow<Map<String, UsosCourseDto?>>(raw, "services/courses/courses")
            result.putAll(batch)
        }
        return result
    }

    suspend fun getCourse(courseId: String): UsosCourseDto? {
        val raw = signedGet(
            path = "services/courses/course",
            queryParams = mapOf(
                "course_id" to courseId,
                "fields" to COURSE_FIELDS,
            ),
            requireConsumer = false,
        )
        return decodeOrThrow(raw, "services/courses/course")
    }

    suspend fun getCrstestsParticipant(): UsosCrstestsParticipantResponseDto {
        val raw = signedGet(
            path = "services/crstests/participant",
            queryParams = emptyMap(),
            requireConsumer = true,
        )
        return parseElementOrThrow(raw, "services/crstests/participant", ::parseCrstestsParticipantElement)
    }

    suspend fun getCrstestsNodeTree(nodeId: String): UsosCrstestsNodeDto {
        val raw = signedGet(
            path = "services/crstests/node2",
            queryParams = mapOf(
                "node_id" to nodeId,
                "fields" to CRSTESTS_NODE_FIELDS,
            ),
            requireConsumer = true,
        )
        return parseElementOrThrow(raw, "services/crstests/node2") { parseCrstestsNodeElement(it) }
    }

    suspend fun getCrstestsNodeDetails(nodeId: String): UsosCrstestsNodeDto {
        val raw = signedGet(
            path = "services/crstests/node2",
            queryParams = mapOf(
                "node_id" to nodeId,
                "fields" to CRSTESTS_NODE_DETAIL_FIELDS,
            ),
            requireConsumer = true,
        )
        return parseElementOrThrow(raw, "services/crstests/node2") { parseCrstestsNodeElement(it) }
    }

    suspend fun getCrstestsUserPoints(nodeIds: List<String>): List<UsosTestPointDto> {
        val uniqueIds = nodeIds.filter { it.isNotBlank() }.distinct()
        if (uniqueIds.isEmpty()) return emptyList()

        val result = mutableListOf<UsosTestPointDto>()
        for (chunk in uniqueIds.chunked(MAX_BATCH_IDS)) {
            val raw = signedGet(
                path = "services/crstests/user_points",
                queryParams = mapOf(
                    "node_ids" to chunk.joinToString("|"),
                ),
                requireConsumer = true,
            )
            result.addAll(
                parseElementOrThrow(raw, "services/crstests/user_points", ::parseCrstestsUserPointsElement),
            )
        }
        return result
    }

    suspend fun getCrstestsUserGrades(nodeIds: List<String>): List<UsosTestPointDto> {
        val uniqueIds = nodeIds.filter { it.isNotBlank() }.distinct()
        if (uniqueIds.isEmpty()) return emptyList()

        val result = mutableListOf<UsosTestPointDto>()
        for (chunk in uniqueIds.chunked(MAX_BATCH_IDS)) {
            val raw = signedGet(
                path = "services/crstests/user_grades",
                queryParams = mapOf(
                    "node_ids" to chunk.joinToString("|"),
                ),
                requireConsumer = true,
            )
            result.addAll(
                parseElementOrThrow(raw, "services/crstests/user_grades", ::parseCrstestsUserPointsElement),
            )
        }
        return result
    }

    private inline fun <T> parseElementOrThrow(
        raw: String,
        endpoint: String,
        parser: (JsonElement) -> T,
    ): T {
        return try {
            parser(json.parseToJsonElement(raw))
        } catch (e: UsosParseException) {
            throw e
        } catch (e: SerializationException) {
            throw UsosParseException("Nie udało się sparsować odpowiedzi z $endpoint: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw UsosParseException("Niepoprawny JSON z $endpoint: ${e.message}", e)
        }
    }

    private suspend fun signedGet(
        path: String,
        queryParams: Map<String, String>,
        requireConsumer: Boolean,
    ): String {
        val normalizedBase = if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"
        val url = buildUrl("$normalizedBase$path", queryParams)

        val credentials = if (requireConsumer || oauthClient.hasConsumerCredentials()) {
            oauthClient.getConsumerCredentials()
        } else {
            null
        }
        val tokenPair = oauthClient.getAccessTokenPair()

        var attempt = 0
        val maxAttempts = 1 + retryDelaysMs.size

        while (true) {
            val authHeader = credentials?.let { creds ->
                signer.buildAuthorizationHeader(
                    method = "GET",
                    url = url,
                    consumerKey = creds.consumerKey,
                    consumerSecret = creds.consumerSecret,
                    token = tokenPair?.accessToken,
                    tokenSecret = tokenPair?.accessTokenSecret,
                )
            }

            try {
                val response = httpClient.get(url) {
                    if (authHeader != null) {
                        header(HttpHeaders.Authorization, authHeader)
                    }
                }
                val status = response.status.value
                val bodyText = response.bodyAsText()

                if (status in 200..299) {
                    return bodyText
                }

                if (status in 500..599) {
                    if (attempt < retryDelaysMs.size) {
                        delay(retryDelaysMs[attempt])
                        attempt++
                        continue
                    }
                    if (status == 503) notifyThrottled(status, null)
                    throw UsosNetworkException(
                        message = "Serwer USOS jest tymczasowo niedostępny (HTTP $status).",
                        statusCode = status,
                    )
                }

                if (isThrottlingResponse(status, bodyText)) notifyThrottled(status, bodyText.take(200))
                throw mapClientError(status, bodyText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: UsosApiException) {
                throw e
            } catch (e: Throwable) {
                if (attempt < retryDelaysMs.size && attempt + 1 < maxAttempts) {
                    delay(retryDelaysMs[attempt])
                    attempt++
                    continue
                }
                throw UsosNetworkException(
                    message = "Błąd połączenia z USOS API (${e.message ?: "timeout/sieć"}).",
                    cause = e,
                )
            }
        }
    }

    private fun notifyThrottled(status: Int, detail: String?) {
        runCatching { onThrottled?.invoke(status, detail) }
    }

    private fun mapClientError(statusCode: Int, bodyText: String): UsosApiException {
        val errorDto = runCatching { json.decodeFromString<UsosErrorDto>(bodyText) }.getOrNull()

        if (statusCode == HttpStatusCode.Unauthorized.value) {
            return UsosAuthExpiredException(
                message = errorDto?.message ?: "Sesja USOS wygasła (HTTP 401). Zaloguj się ponownie.",
                statusCode = statusCode,
                errorCode = errorDto?.error ?: "unauthorized",
                reason = errorDto?.reason,
            )
        }

        if (statusCode == HttpStatusCode.BadRequest.value && errorDto?.error == "method_forbidden") {
            val reason = errorDto.reason
            if (reason == "scope_missing") {
                return UsosScopeMissingException(
                    message = errorDto.message
                        ?: "Brak wymaganego uprawnienia USOS ($reason).",
                    statusCode = statusCode,
                    errorCode = errorDto.error,
                    reason = reason,
                    missingScopes = errorDto.missingScopes.orEmpty(),
                )
            }
            if (reason == "user_missing") {
                return UsosAuthExpiredException(
                    message = errorDto.message
                        ?: "Brak autoryzacji użytkownika USOS ($reason). Zaloguj się ponownie.",
                    statusCode = statusCode,
                    errorCode = errorDto.error,
                    reason = reason,
                )
            }
        }

        val detail = errorDto?.message
            ?: errorDto?.error?.let { err ->
                listOfNotNull(err, errorDto.reason).joinToString(": ")
            }
            ?: bodyText.take(200)

        return UsosApiException(
            message = "Błąd USOS API (HTTP $statusCode): $detail",
            statusCode = statusCode,
            errorCode = errorDto?.error,
            reason = errorDto?.reason,
        )
    }

    private inline fun <reified T> decodeOrThrow(raw: String, endpoint: String): T {
        return try {
            json.decodeFromString<T>(raw)
        } catch (e: SerializationException) {
            throw UsosParseException("Nie udało się sparsować odpowiedzi z $endpoint: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw UsosParseException("Niepoprawny JSON z $endpoint: ${e.message}", e)
        }
    }

    private fun validateDays(days: Int) {
        require(days in 1..7) {
            "USOS tt/* endpoints support days in 1..7, got $days"
        }
    }

    companion object {
        val DEFAULT_RETRY_DELAYS_MS = listOf(2_000L, 5_000L)
        private const val MAX_BATCH_IDS = 50

        val WARSAW_TIME_ZONE: TimeZone = TimeZone.of("Europe/Warsaw")

        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        const val TIMETABLE_FIELDS =
            "start_time|end_time|name|type|url|course_id|course_name|classtype_name|" +
                "group_number|building_id|building_name|room_id|room_number|lecturer_ids|unit_id|frequency"

        const val PRIMARY_GRADE_FIELDS =
            "value_symbol|passes|value_description|exam_id|exam_session_number|" +
                "counts_into_average|comment|grade_type_id|date_modified|date_acquisition"

        const val LATEST_GRADES_FIELDS =
            "$PRIMARY_GRADE_FIELDS|course_edition[course_id|course_name|term_id]|" +
                "unit[id|classtype_id|course_id|course_name|term_id]"

        const val COURSE_FIELDS = "id|name|ects_credits_simplified"

        // USOS API only allows primary fields inside `subnodes_deep[...]` (secondary fields
        // like `task_node_details` trigger HTTP 400 when nested inside `subnodes_deep`).
        const val CRSTESTS_NODE_FIELDS =
            "id|parent_id|order|name|type|subnodes_deep[id|parent_id|order|name|type]"

        const val CRSTESTS_NODE_DETAIL_FIELDS =
            "id|type|task_node_details|folder_node_details|grade_node_details"

        internal fun buildUrl(base: String, params: Map<String, String>): String {
            if (params.isEmpty()) return base
            val query = params.entries.joinToString("&") { (k, v) ->
                "${OAuth1Signer.percentEncode(k)}=${OAuth1Signer.percentEncode(v)}"
            }
            return "$base?$query"
        }

        /**
         * Parses USOS local date-time (`"yyyy-MM-dd HH:mm:ss"`) in `Europe/Warsaw` to epoch millis.
         */
        fun parseUsosDateTimeEpochMs(
            raw: String,
            timeZone: TimeZone = WARSAW_TIME_ZONE,
        ): Long {
            val normalized = raw.trim().replace(' ', 'T')
            val ldt = try {
                LocalDateTime.parse(normalized)
            } catch (e: Throwable) {
                throw UsosParseException("Niepoprawny format daty i godziny USOS: '$raw'", e)
            }
            return ldt.toInstant(timeZone).toEpochMilliseconds()
        }

        internal fun stripHtmlTags(html: String): String =
            html.replace(HTML_TAG_REGEX, "").trim()

        private val HTML_TAG_REGEX = Regex("<[^>]*>")
    }
}

/** True for HTTP 429 or an error body that mentions USOS throttling / rate limiting. */
internal fun isThrottlingResponse(statusCode: Int, bodyText: String): Boolean {
    if (statusCode == 429) return true
    val lower = bodyText.take(500).lowercase()
    return lower.contains("throttl") || lower.contains("rate_limit") ||
        lower.contains("rate limit") || lower.contains("too_many") || lower.contains("too many requests")
}
