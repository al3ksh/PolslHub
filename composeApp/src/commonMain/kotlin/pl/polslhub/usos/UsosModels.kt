package pl.polslhub.usos

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Decodes USOS API boolean flags which may arrive as JSON booleans (`true`/`false`),
 * Polish/English strings (`"T"`/`"N"`, `"Y"`/`"F"`, `"true"`/`"false"`, `"1"`/`"0"`),
 * numeric `1`/`0`, empty strings, or `null`.
 */
object UsosLenientBooleanSerializer : KSerializer<Boolean?> {
    override val descriptor: SerialDescriptor = Boolean.serializer().nullable.descriptor

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Boolean?) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            encoder.encodeBoolean(value)
        }
    }

    override fun deserialize(decoder: Decoder): Boolean? {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return runCatching { decoder.decodeBoolean() }.getOrNull()
        return parseLenientBoolean(jsonDecoder.decodeJsonElement())
    }
}

internal fun parseLenientBoolean(element: JsonElement?): Boolean? {
    if (element == null || element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    if (!primitive.isString) {
        primitive.booleanOrNull?.let { return it }
        primitive.intOrNull?.let { return it != 0 }
        return null
    }
    return when (primitive.content.trim().lowercase()) {
        "t", "y", "true", "1", "tak", "yes" -> true
        "n", "f", "false", "0", "nie", "no" -> false
        "", "null" -> null
        else -> null
    }
}

/**
 * Decodes USOS API numeric values that may arrive as JSON float, JSON int, string (`"5"`, `"5.0"`, `"4,5"`),
 * empty string, or `null`.
 */
object UsosLenientDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor = Double.serializer().nullable.descriptor

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            encoder.encodeDouble(value)
        }
    }

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return runCatching { decoder.decodeDouble() }.getOrNull()
        return parseLenientDouble(jsonDecoder.decodeJsonElement())
    }
}

internal fun parseLenientDouble(element: JsonElement?): Double? {
    if (element == null || element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    if (!primitive.isString) {
        return primitive.doubleOrNull?.takeIf { it.isFinite() }
    }
    val raw = primitive.content.trim().replace(',', '.')
    if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) return null
    return raw.toDoubleOrNull()?.takeIf { it.isFinite() }
}

internal fun parseLenientInt(element: JsonElement?): Int? {
    if (element == null || element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    if (!primitive.isString) {
        primitive.intOrNull?.let { return it }
        return primitive.doubleOrNull?.takeIf { it.isFinite() }?.toInt()
    }
    val raw = primitive.content.trim().replace(',', '.')
    if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) return null
    return raw.toIntOrNull() ?: raw.toDoubleOrNull()?.takeIf { it.isFinite() }?.toInt()
}

internal fun JsonElement?.asNonBlankString(): String? {
    if (this == null || this is JsonNull) return null
    val primitive = this as? JsonPrimitive ?: return null
    val text = primitive.content.trim()
    return text.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
}

internal fun parseLenientLangDict(element: JsonElement?): UsosLangDict? {
    if (element == null || element is JsonNull) return null
    if (element is JsonPrimitive) {
        val text = element.content.trim()
        return if (text.isEmpty() || text.equals("null", ignoreCase = true)) null else UsosLangDict(pl = text, en = "")
    }
    val obj = element as? JsonObject ?: return null
    val pl = obj["pl"].asNonBlankString().orEmpty()
    val en = obj["en"].asNonBlankString().orEmpty()
    return UsosLangDict(pl = pl, en = en)
}

/**
 * Decodes USOS LangDict objects (`{"pl": "...", "en": "..."}`) as well as plain string fallbacks.
 */
object UsosLenientLangDictSerializer : KSerializer<UsosLangDict?> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().nullable.descriptor

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: UsosLangDict?) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            UsosLangDict.serializer().serialize(encoder, value)
        }
    }

    override fun deserialize(decoder: Decoder): UsosLangDict? {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return runCatching { decoder.decodeSerializableValue(UsosLangDict.serializer()) }.getOrNull()
        return parseLenientLangDict(jsonDecoder.decodeJsonElement())
    }
}

/**
 * Base exception for USOS API errors.
 */
open class UsosApiException(
    message: String,
    val statusCode: Int? = null,
    val errorCode: String? = null,
    val reason: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Thrown when USOS API rejects credentials or indicates the user must re-authenticate
 * (HTTP 401 or HTTP 400 `method_forbidden` with `user_missing`).
 */
class UsosAuthExpiredException(
    message: String,
    statusCode: Int? = null,
    errorCode: String? = null,
    reason: String? = null,
) : UsosApiException(message, statusCode, errorCode, reason)

/**
 * Thrown when USOS API returns HTTP 400 `method_forbidden` with `reason = "scope_missing"`.
 * Subclass of [UsosApiException] (NOT [UsosAuthExpiredException]) so existing logged-in users
 * retain their OAuth token when an optional scope such as `crstests` is not yet granted.
 */
class UsosScopeMissingException(
    message: String,
    statusCode: Int? = null,
    errorCode: String? = "method_forbidden",
    reason: String? = "scope_missing",
    val missingScopes: List<String> = emptyList(),
) : UsosApiException(message, statusCode, errorCode, reason)

/**
 * Thrown when a USOS API response cannot be parsed into expected JSON fields.
 */
class UsosParseException(
    message: String,
    cause: Throwable? = null,
) : UsosApiException(message, cause = cause)

/**
 * Thrown on transient network, timeout, or 5xx server failures after retries are exhausted.
 */
class UsosNetworkException(
    message: String,
    statusCode: Int? = null,
    cause: Throwable? = null,
) : UsosApiException(message, statusCode = statusCode, cause = cause)

@Serializable
data class UsosLangDict(
    val pl: String = "",
    val en: String = "",
) {
    fun localized(preferPl: Boolean = true): String? {
        val primary = if (preferPl) pl else en
        val secondary = if (preferPl) en else pl
        return primary.trim().ifEmpty { secondary.trim() }.ifEmpty { null }
    }
}

@Serializable
data class UsosErrorDto(
    val error: String? = null,
    val reason: String? = null,
    val message: String? = null,
    @SerialName("param_name") val paramName: String? = null,
    @SerialName("field_name") val fieldName: String? = null,
    @SerialName("missing_scopes") val missingScopes: List<String>? = null,
)

@Serializable
data class UsosTitlesDto(
    val before: String? = null,
    val after: String? = null,
)

@Serializable
data class UsosUserDto(
    val id: String = "",
    @SerialName("first_name") val firstName: String = "",
    @SerialName("middle_names") val middleNames: String? = null,
    @SerialName("last_name") val lastName: String = "",
    val sex: String? = null,
    val titles: UsosTitlesDto? = null,
    @SerialName("student_status") val studentStatus: Int? = null,
    @SerialName("staff_status") val staffStatus: Int? = null,
    @SerialName("profile_url") val profileUrl: String? = null,
) {
    fun fullDisplayName(): String = buildString {
        titles?.before?.trim()?.takeIf { it.isNotEmpty() }?.let {
            append(it).append(' ')
        }
        append(firstName.trim())
        if (lastName.isNotBlank()) {
            if (isNotEmpty()) append(' ')
            append(lastName.trim())
        }
        titles?.after?.trim()?.takeIf { it.isNotEmpty() }?.let {
            append(", ").append(it)
        }
    }.trim()
}

@Serializable
data class UsosTeacherSearchItemDto(
    val user: UsosUserDto? = null,
    val match: String? = null,
)

@Serializable
data class UsosUserSearchResponseDto(
    val items: List<UsosTeacherSearchItemDto> = emptyList(),
    @SerialName("next_page") val nextPage: Boolean = false,
)

data class UsosTeacherSearchItem(
    val userId: String,
    val displayName: String,
    val matchText: String,
    val titlesBefore: String? = null,
    val titlesAfter: String? = null,
)

@Serializable
data class UsosTermDto(
    val id: String = "",
    val name: UsosLangDict? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("finish_date") val finishDate: String? = null,
    @SerialName("order_key") val orderKey: Double? = null,
    @SerialName("is_active") val isActive: Boolean = false,
)

@Serializable
data class UsosActivityDto(
    val type: String = "",
    @SerialName("start_time") val startTime: String = "",
    @SerialName("end_time") val endTime: String = "",
    val name: UsosLangDict? = null,
    val url: String? = null,
    @SerialName("course_id") val courseId: String? = null,
    @SerialName("course_name") val courseName: UsosLangDict? = null,
    @SerialName("classtype_name") val classtypeName: UsosLangDict? = null,
    @SerialName("classtype_id") val classtypeId: String? = null,
    @SerialName("group_number") val groupNumber: Int? = null,
    @SerialName("building_id") val buildingId: String? = null,
    @SerialName("building_name") val buildingName: UsosLangDict? = null,
    @SerialName("room_id") val roomId: String? = null,
    @SerialName("room_number") val roomNumber: String? = null,
    @SerialName("lecturer_ids") val lecturerIds: List<Int>? = null,
    @SerialName("related_user_ids") val relatedUserIds: List<Int>? = null,
    @SerialName("unit_id") val unitId: String? = null,
    val frequency: String? = null,
    @SerialName("slot_number") val slotNumber: Int? = null,
)

@Serializable
data class UsosRoomDto(
    val id: String = "",
    val number: String = "",
    val type: String? = null,
    val capacity: Int? = null,
)

@Serializable
data class UsosBuildingDto(
    val id: String = "",
    val name: UsosLangDict? = null,
    val rooms: List<UsosRoomDto> = emptyList(),
)

@Serializable
data class UsosCourseEditionRefDto(
    @SerialName("course_id") val courseId: String? = null,
    @SerialName("course_name") val courseName: UsosLangDict? = null,
    @SerialName("term_id") val termId: String? = null,
)

@Serializable
data class UsosUnitRefDto(
    val id: String? = null,
    @SerialName("classtype_id") val classtypeId: String? = null,
    @SerialName("course_id") val courseId: String? = null,
    @SerialName("course_name") val courseName: UsosLangDict? = null,
    @SerialName("term_id") val termId: String? = null,
)

@Serializable
data class UsosGradeDto(
    @SerialName("value_symbol") val valueSymbol: String = "",
    @Serializable(with = UsosLenientBooleanSerializer::class)
    val passes: Boolean? = null,
    @SerialName("value_description") val valueDescription: UsosLangDict? = null,
    @SerialName("exam_id") val examId: String = "",
    @SerialName("exam_session_number") val examSessionNumber: Int? = null,
    @Serializable(with = UsosLenientBooleanSerializer::class)
    @SerialName("counts_into_average") val countsIntoAverage: Boolean? = null,
    val comment: String? = null,
    @SerialName("grade_type_id") val gradeTypeId: String? = null,
    @SerialName("date_modified") val dateModified: String? = null,
    @SerialName("date_acquisition") val dateAcquisition: String? = null,
    @SerialName("course_edition") val courseEdition: UsosCourseEditionRefDto? = null,
    val unit: UsosUnitRefDto? = null,
)

@Serializable
data class UsosCourseGradesBlockDto(
    @SerialName("course_grades") val courseGrades: List<Map<String, UsosGradeDto?>> = emptyList(),
    @SerialName("course_units_grades") val courseUnitsGrades: Map<String, List<Map<String, UsosGradeDto?>>> = emptyMap(),
)

@Serializable
data class UsosCourseDto(
    val id: String = "",
    val name: UsosLangDict? = null,
    @Serializable(with = UsosLenientDoubleSerializer::class)
    @SerialName("ects_credits_simplified") val ectsCreditsSimplified: Double? = null,
)

@Serializable
data class UsosCrstestsRootDto(
    @SerialName("node_id") val nodeId: JsonElement? = null,
    val id: JsonElement? = null,
    @SerialName("root_id") val rootId: JsonElement? = null,
    @Serializable(with = UsosLenientLangDictSerializer::class)
    val name: UsosLangDict? = null,
    @SerialName("course_edition") val courseEdition: UsosCourseEditionRefDto? = null,
    @SerialName("course_id") val courseId: String? = null,
    @Serializable(with = UsosLenientLangDictSerializer::class)
    @SerialName("course_name") val courseName: UsosLangDict? = null,
    @SerialName("term_id") val termId: String? = null,
) {
    fun resolvedRootId(): String? =
        nodeId.asNonBlankString() ?: rootId.asNonBlankString() ?: id.asNonBlankString()
}

@Serializable
data class UsosCrstestsParticipantResponseDto(
    val tests: Map<String, List<UsosCrstestsRootDto>> = emptyMap(),
    val terms: Map<String, UsosTermDto> = emptyMap(),
)

@Serializable
data class UsosCrstestsNodeDto(
    val id: JsonElement? = null,
    @SerialName("node_id") val nodeId: JsonElement? = null,
    @SerialName("root_id") val rootId: JsonElement? = null,
    @SerialName("parent_id") val parentId: JsonElement? = null,
    val order: Int = 0,
    @Serializable(with = UsosLenientLangDictSerializer::class)
    val name: UsosLangDict? = null,
    val type: String = "task",
    @SerialName("subnodes_deep") val subnodesDeep: List<UsosCrstestsNodeDto> = emptyList(),
    @SerialName("task_node_details") val taskNodeDetails: JsonObject? = null,
    @SerialName("folder_node_details") val folderNodeDetails: JsonObject? = null,
    @SerialName("grade_node_details") val gradeNodeDetails: JsonObject? = null,
) {
    fun resolvedId(): String? =
        id.asNonBlankString() ?: nodeId.asNonBlankString() ?: rootId.asNonBlankString()

    fun resolvedParentId(): String? = parentId.asNonBlankString()

    fun resolvedMaxPoints(): Double? =
        extractMaxPoints(taskNodeDetails) ?: extractMaxPoints(folderNodeDetails)

    fun resolvedMinPoints(): Double? =
        extractMinPoints(taskNodeDetails) ?: extractMinPoints(folderNodeDetails)

    fun resolvedGradeSymbol(): String? = extractGradeSymbol(gradeNodeDetails)

    fun resolvedGradeTypeId(): String? = extractGradeTypeId(gradeNodeDetails)

    private fun extractMaxPoints(details: JsonObject?): Double? {
        if (details == null) return null
        return parseLenientDouble(details["points_max"])
            ?: parseLenientDouble(details["max_points"])
    }

    private fun extractMinPoints(details: JsonObject?): Double? {
        if (details == null) return null
        return parseLenientDouble(details["points_min"])
            ?: parseLenientDouble(details["min_points"])
    }

    private fun extractGradeSymbol(details: JsonObject?): String? {
        if (details == null) return null
        details["grade_symbol"].asNonBlankString()?.let { return it }
        details["value_symbol"].asNonBlankString()?.let { return it }
        details["symbol"].asNonBlankString()?.let { return it }
        val nestedGrade = details["grade"] as? JsonObject
        nestedGrade?.get("value_symbol").asNonBlankString()?.let { return it }
        nestedGrade?.get("grade_symbol").asNonBlankString()?.let { return it }
        return null
    }

    private fun extractGradeTypeId(details: JsonObject?): String? {
        if (details == null) return null
        details["grade_type_id"].asNonBlankString()?.let { return it }
        val gradeTypeObj = details["grade_type"] as? JsonObject
        return gradeTypeObj?.get("id").asNonBlankString()
    }
}

@Serializable
data class UsosTestPointDto(
    @SerialName("node_id") val nodeId: JsonElement? = null,
    @Serializable(with = UsosLenientDoubleSerializer::class)
    val points: Double? = null,
    val comment: String? = null,
    @SerialName("last_changed") val lastChanged: String? = null,
    @SerialName("grade_symbol") val gradeSymbol: String? = null,
    @SerialName("value_symbol") val valueSymbol: String? = null,
) {
    fun resolvedNodeId(): String? = nodeId.asNonBlankString()
    fun resolvedGradeSymbol(): String? =
        gradeSymbol?.trim()?.takeIf { it.isNotEmpty() }
            ?: valueSymbol?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * Resiliently parses `services/crstests/participant` JSON across USOS 7.3.1 response shapes
 * (`tests[termId]` as `JsonObject` keyed by `node_id` OR `JsonArray` OR `null`; numeric/string IDs).
 */
internal fun parseCrstestsParticipantElement(element: JsonElement): UsosCrstestsParticipantResponseDto {
    if (element is JsonNull) return UsosCrstestsParticipantResponseDto()
    if (element is JsonArray && element.isEmpty()) return UsosCrstestsParticipantResponseDto()
    val rootObj = element as? JsonObject
        ?: throw UsosParseException("Oczekiwano obiektu JSON w odpowiedzi services/crstests/participant.")

    val testsMap = linkedMapOf<String, List<UsosCrstestsRootDto>>()
    when (val testsEl = rootObj["tests"]) {
        is JsonObject -> {
            for ((termId, termVal) in testsEl.entries) {
                val roots = when (termVal) {
                    is JsonObject -> termVal.entries.mapNotNull { (nodeKey, nodeVal) ->
                        (nodeVal as? JsonObject)?.let {
                            parseCrstestsRootObject(it, fallbackNodeId = nodeKey, fallbackTermId = termId)
                        }
                    }
                    is JsonArray -> termVal.mapNotNull { item ->
                        (item as? JsonObject)?.let {
                            parseCrstestsRootObject(it, fallbackNodeId = null, fallbackTermId = termId)
                        }
                    }
                    else -> emptyList()
                }
                testsMap[termId] = roots
            }
        }
        else -> Unit
    }

    val termsMap = linkedMapOf<String, UsosTermDto>()
    when (val termsEl = rootObj["terms"]) {
        is JsonObject -> {
            for ((termId, termVal) in termsEl.entries) {
                val termObj = termVal as? JsonObject ?: continue
                termsMap[termId] = parseLenientTermObject(termObj, fallbackId = termId)
            }
        }
        is JsonArray -> {
            for (item in termsEl) {
                val termObj = item as? JsonObject ?: continue
                val term = parseLenientTermObject(termObj)
                if (term.id.isNotBlank()) {
                    termsMap[term.id] = term
                }
            }
        }
        else -> Unit
    }

    return UsosCrstestsParticipantResponseDto(tests = testsMap, terms = termsMap)
}

private fun parseCrstestsRootObject(
    obj: JsonObject,
    fallbackNodeId: String?,
    fallbackTermId: String?,
): UsosCrstestsRootDto {
    val nodeIdEl = obj["node_id"]?.takeUnless { it is JsonNull }
        ?: fallbackNodeId?.let(::JsonPrimitive)
    val courseEditionObj = obj["course_edition"] as? JsonObject
    val courseEdition = courseEditionObj?.let { ce ->
        UsosCourseEditionRefDto(
            courseId = ce["course_id"].asNonBlankString(),
            courseName = parseLenientLangDict(ce["course_name"]),
            termId = ce["term_id"].asNonBlankString() ?: fallbackTermId,
        )
    }
    return UsosCrstestsRootDto(
        nodeId = nodeIdEl,
        id = obj["id"]?.takeUnless { it is JsonNull },
        rootId = obj["root_id"]?.takeUnless { it is JsonNull },
        name = parseLenientLangDict(obj["name"]),
        courseEdition = courseEdition,
        courseId = obj["course_id"].asNonBlankString(),
        courseName = parseLenientLangDict(obj["course_name"]),
        termId = obj["term_id"].asNonBlankString() ?: fallbackTermId,
    )
}

private fun parseLenientTermObject(
    obj: JsonObject,
    fallbackId: String? = null,
): UsosTermDto = UsosTermDto(
    id = obj["id"].asNonBlankString() ?: fallbackId.orEmpty(),
    name = parseLenientLangDict(obj["name"]),
    startDate = obj["start_date"].asNonBlankString(),
    endDate = obj["end_date"].asNonBlankString(),
    finishDate = obj["finish_date"].asNonBlankString(),
    orderKey = parseLenientDouble(obj["order_key"]),
    isActive = parseLenientBoolean(obj["is_active"]) ?: false,
)

/**
 * Resiliently parses `services/crstests/node2` JSON (int/string IDs, `subnodes_deep` as array or map).
 */
internal fun parseCrstestsNodeElement(
    element: JsonElement,
    fallbackId: String? = null,
): UsosCrstestsNodeDto {
    val obj = element as? JsonObject
        ?: throw UsosParseException("Oczekiwano obiektu JSON węzła w odpowiedzi services/crstests/node2.")

    val subnodes = when (val subEl = obj["subnodes_deep"]) {
        is JsonArray -> subEl.mapNotNull { child ->
            (child as? JsonObject)?.let { parseCrstestsNodeElement(it) }
        }
        is JsonObject -> subEl.entries.mapNotNull { (key, child) ->
            (child as? JsonObject)?.let { parseCrstestsNodeElement(it, fallbackId = key) }
        }
        else -> emptyList()
    }

    return UsosCrstestsNodeDto(
        id = obj["id"]?.takeUnless { it is JsonNull } ?: fallbackId?.let(::JsonPrimitive),
        nodeId = obj["node_id"]?.takeUnless { it is JsonNull },
        rootId = obj["root_id"]?.takeUnless { it is JsonNull },
        parentId = obj["parent_id"]?.takeUnless { it is JsonNull },
        order = parseLenientInt(obj["order"]) ?: 0,
        name = parseLenientLangDict(obj["name"]),
        type = obj["type"].asNonBlankString() ?: "task",
        subnodesDeep = subnodes,
        taskNodeDetails = obj["task_node_details"] as? JsonObject,
        folderNodeDetails = obj["folder_node_details"] as? JsonObject,
        gradeNodeDetails = obj["grade_node_details"] as? JsonObject,
    )
}

/**
 * Resiliently parses `services/crstests/user_points` JSON as either `JsonObject` keyed by `node_id`
 * (including `null` values) or `JsonArray`, with numeric/string `points`.
 */
internal fun parseCrstestsUserPointsElement(element: JsonElement): List<UsosTestPointDto> {
    return when (element) {
        is JsonNull -> emptyList()
        is JsonArray -> element.mapNotNull { item ->
            (item as? JsonObject)?.let { parseCrstestsPointObject(it, fallbackNodeId = null) }
        }
        is JsonObject -> element.entries.mapNotNull { (key, value) ->
            (value as? JsonObject)?.let { parseCrstestsPointObject(it, fallbackNodeId = key) }
        }
        else -> emptyList()
    }
}

private fun parseCrstestsPointObject(
    obj: JsonObject,
    fallbackNodeId: String?,
): UsosTestPointDto {
    val nestedGrade = obj["grade"] as? JsonObject
    return UsosTestPointDto(
        nodeId = obj["node_id"]?.takeUnless { it is JsonNull }
            ?: obj["id"]?.takeUnless { it is JsonNull }
            ?: fallbackNodeId?.let(::JsonPrimitive),
        points = parseLenientDouble(obj["points"]),
        comment = obj["comment"].asNonBlankString(),
        lastChanged = obj["last_changed"].asNonBlankString(),
        gradeSymbol = obj["grade_symbol"].asNonBlankString()
            ?: nestedGrade?.get("grade_symbol").asNonBlankString(),
        valueSymbol = obj["value_symbol"].asNonBlankString()
            ?: nestedGrade?.get("value_symbol").asNonBlankString(),
    )
}
