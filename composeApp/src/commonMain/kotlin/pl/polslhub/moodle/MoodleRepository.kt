package pl.polslhub.moodle

import app.cash.sqldelight.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import pl.polslhub.db.Moodle_assignment
import pl.polslhub.db.Moodle_course
import pl.polslhub.db.Moodle_course_module
import pl.polslhub.db.Moodle_grade
import pl.polslhub.db.Moodle_instance
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.MoodleAssignmentSource
import pl.polslhub.model.MoodleCourse
import pl.polslhub.model.MoodleGrade
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.MoodleModule
import pl.polslhub.model.SyncResult
import pl.polslhub.platform.SecretStore
import kotlin.math.abs

/**
 * Offline-first Moodle repository managing multi-instance authentication, sequential sync,
 * SQLDelight persistence, file downloads, and offline queries.
 *
 * Security guarantees:
 * - Only stores the WebService token in [SecretStore] under `"moodle_token_$instanceId"`.
 * - User passwords are NEVER persisted or logged.
 */
class MoodleRepository(
    private val database: PolslHubDatabase,
    private val apiClient: MoodleApiClient,
    private val secretStore: SecretStore,
    private val clockEpochMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {

    private val queries = database.moodleQueries

    /**
     * Authenticates on the selected Polsl Moodle instance, stores ONLY the returned token
     * in [SecretStore], fetches `core_webservice_get_site_info`, and saves the instance in DB.
     */
    suspend fun loginAndSaveInstance(
        slug: String,
        displayName: String,
        baseUrl: String,
        username: String,
        password: String,
    ): Result<MoodleInstance> {
        return try {
            val normalizedBaseUrl = PolslMoodleCatalog.normalizeBaseUrl(baseUrl.ifBlank { slug })
            val normalizedSlug = PolslMoodleCatalog.extractSlug(normalizedBaseUrl)
            val instanceId = normalizedSlug

            val loginResponse = apiClient.login(
                baseUrl = normalizedBaseUrl,
                username = username,
                password = password,
            )
            val siteInfo = apiClient.getSiteInfo(normalizedBaseUrl, loginResponse.token)

            secretStore.put(tokenKey(instanceId), loginResponse.token)

            val existing = queries.selectMoodleInstanceById(instanceId).executeAsOneOrNull()
            val resolvedDisplayName = displayName.trim().ifEmpty {
                PolslMoodleCatalog.findBySlug(normalizedSlug)?.displayName
                    ?: siteInfo.sitename.trim().ifEmpty { normalizedSlug.uppercase() }
            }
            val resolvedFullName = siteInfo.fullname.trim().ifEmpty { null }
            val resolvedUsername = siteInfo.username.trim().ifEmpty { username.trim().ifEmpty { null } }
            val lastSynced = existing?.last_synced_at

            queries.upsertMoodleInstance(
                id = instanceId,
                slug = normalizedSlug,
                display_name = resolvedDisplayName,
                base_url = normalizedBaseUrl,
                user_id = siteInfo.userid,
                full_name = resolvedFullName,
                username = resolvedUsername,
                last_synced_at = lastSynced,
            )

            Result.success(
                MoodleInstance(
                    id = instanceId,
                    slug = normalizedSlug,
                    displayName = resolvedDisplayName,
                    baseUrl = normalizedBaseUrl,
                    userId = siteInfo.userid,
                    fullName = resolvedFullName,
                    username = resolvedUsername,
                    lastSyncedAtEpochMs = lastSynced,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Removes the Moodle token from [SecretStore] and wipes the instance and all cached
     * courses, assignments, grades, and modules from SQLDelight.
     */
    suspend fun logoutAndRemoveInstance(instanceId: String) {
        secretStore.delete(tokenKey(instanceId))
        queries.transaction {
            queries.deleteMoodleModulesByInstance(instanceId)
            queries.deleteMoodleGradesByInstance(instanceId)
            queries.deleteMoodleAssignmentsByInstance(instanceId)
            queries.deleteMoodleCoursesByInstance(instanceId)
            queries.deleteMoodleInstanceById(instanceId)
        }
    }

    /**
     * Sequentially syncs a single Moodle instance:
     * courses -> calendar action events + assignments -> per-course grades -> optional course contents.
     *
     * On network/server failure, existing cached offline rows are preserved intact.
     */
    suspend fun syncInstance(
        instanceId: String,
        includeCourseContents: Boolean = true,
    ): SyncResult {
        val instance = queries.selectMoodleInstanceById(instanceId).executeAsOneOrNull()
            ?: return SyncResult.Error(
                message = "Nie znaleziono instancji Moodle: $instanceId",
                isNetworkOrServerError = false,
            )

        val token = secretStore.get(tokenKey(instanceId))
        if (token.isNullOrBlank()) {
            return SyncResult.AuthRequired(
                provider = authProviderId(instanceId),
                reason = "Brak zapisanego tokenu dla ${instance.display_name}. Zaloguj się ponownie.",
            )
        }

        val baseUrl = try {
            PolslMoodleCatalog.normalizeBaseUrl(instance.base_url)
        } catch (e: IllegalArgumentException) {
            return SyncResult.Error(
                message = e.message ?: "Nieprawidłowy adres instancji Moodle.",
                isNetworkOrServerError = false,
            )
        }

        return try {
            val nowMs = clockEpochMs()
            var updatedCount = 0
            val warnings = mutableListOf<String>()

            // 1. Resolve userId if missing
            val userId = instance.user_id ?: run {
                val siteInfo = apiClient.getSiteInfo(baseUrl, token)
                queries.upsertMoodleInstance(
                    id = instance.id,
                    slug = instance.slug,
                    display_name = instance.display_name,
                    base_url = baseUrl,
                    user_id = siteInfo.userid,
                    full_name = siteInfo.fullname.ifBlank { instance.full_name },
                    username = siteInfo.username.ifBlank { instance.username },
                    last_synced_at = instance.last_synced_at,
                )
                siteInfo.userid
            }

            // 2. Fetch enrolled courses
            val courseDtos = apiClient.getUserCourses(baseUrl, token, userId)
            val mappedCourses = courseDtos.map { dto ->
                val fullName = dto.fullname.ifBlank { dto.displayname ?: dto.shortname }.ifBlank { "Kurs ${dto.id}" }
                val shortName = dto.shortname.ifBlank { fullName }
                MoodleCourse(
                    id = "$instanceId:${dto.id}",
                    instanceId = instanceId,
                    courseId = dto.id,
                    shortName = shortName,
                    fullName = fullName,
                    visible = dto.visible != 0 && dto.hidden != true,
                    fetchedAtEpochMs = nowMs,
                )
            }
            queries.transaction {
                queries.deleteMoodleCoursesByInstance(instanceId)
                for (course in mappedCourses) {
                    queries.upsertMoodleCourse(
                        id = course.id,
                        instance_id = course.instanceId,
                        course_id = course.courseId,
                        short_name = course.shortName,
                        full_name = course.fullName,
                        visible = if (course.visible) 1L else 0L,
                        fetched_at = course.fetchedAtEpochMs,
                    )
                }
            }
            updatedCount += mappedCourses.size

            // 3. Fetch calendar action events (now - 24h) + mod_assign_get_assignments and deduplicate
            val timesortFromSec = (nowMs / 1000L) - SECONDS_IN_24H
            val calendarEvents = apiClient.getActionEventsByTimesort(
                baseUrl = baseUrl,
                token = token,
                timesortFromSec = timesortFromSec,
                limitNum = 50,
            )
            val courseIds = mappedCourses.map { it.courseId }
            val assignmentsResponse = if (courseIds.isNotEmpty()) {
                apiClient.getAssignments(baseUrl, token, courseIds)
            } else {
                MoodleAssignmentsResponse()
            }

            val courseNameById = mappedCourses.associate { it.courseId to it.fullName }
            val mergedAssignments = mergeAssignments(
                instanceId = instanceId,
                baseUrl = baseUrl,
                courseNameById = courseNameById,
                assignmentsResponse = assignmentsResponse,
                calendarEvents = calendarEvents,
                fetchedAtMs = nowMs,
            )
            queries.transaction {
                queries.deleteMoodleAssignmentsByInstance(instanceId)
                for (item in mergedAssignments) {
                    queries.upsertMoodleAssignment(
                        id = item.id,
                        instance_id = item.instanceId,
                        course_id = item.courseId,
                        course_name = item.courseName,
                        assignment_id = item.assignmentId,
                        name = item.name,
                        description = item.description,
                        due_epoch_ms = item.dueEpochMs,
                        cutoff_epoch_ms = item.cutoffEpochMs,
                        submitted = if (item.submitted) 1L else 0L,
                        url = item.url,
                        source = item.source.dbValue,
                        fetched_at = item.fetchedAtEpochMs,
                    )
                }
            }
            updatedCount += mergedAssignments.size

            // 4. Sequentially fetch grade items per course (preserve old rows for any course that fails)
            val gradesToPersist = mutableListOf<MoodleGrade>()
            for (course in mappedCourses) {
                try {
                    val items = apiClient.getGradeItems(baseUrl, token, course.courseId, userId)
                    for (item in items) {
                        val mapped = mapGradeItem(
                            instanceId = instanceId,
                            courseId = course.courseId,
                            courseName = course.fullName,
                            item = item,
                            fetchedAtMs = nowMs,
                        )
                        if (mapped != null) {
                            gradesToPersist += mapped
                        }
                    }
                } catch (e: MoodleInvalidTokenException) {
                    return SyncResult.AuthRequired(
                        provider = authProviderId(instanceId),
                        reason = e.message ?: "Token Moodle wygasł.",
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    warnings += "Oceny (${course.shortName}): ${e.message ?: "błąd pobierania"}"
                    gradesToPersist += queries.selectMoodleGradesByCourse(instanceId, course.courseId)
                        .executeAsList()
                        .map { it.toDomain() }
                }
            }
            queries.transaction {
                queries.deleteMoodleGradesByInstance(instanceId)
                for (grade in gradesToPersist) {
                    queries.upsertMoodleGrade(
                        id = grade.id,
                        instance_id = grade.instanceId,
                        course_id = grade.courseId,
                        course_name = grade.courseName,
                        item_name = grade.itemName,
                        grade_formatted = grade.gradeFormatted,
                        grade_raw = grade.gradeRaw,
                        grade_max = grade.gradeMax,
                        percentage = grade.percentage,
                        feedback = grade.feedback,
                        fetched_at = grade.fetchedAtEpochMs,
                    )
                }
            }
            updatedCount += gradesToPersist.size

            // 5. Sequentially fetch course contents when requested
            if (includeCourseContents) {
                for (course in mappedCourses) {
                    try {
                        val sections = apiClient.getCourseContents(baseUrl, token, course.courseId)
                        val modules = mapCourseSections(
                            instanceId = instanceId,
                            courseId = course.courseId,
                            sections = sections,
                            fetchedAtMs = nowMs,
                        )
                        queries.transaction {
                            queries.deleteMoodleModulesByCourse(instanceId, course.courseId)
                            for (module in modules) {
                                upsertModuleRow(module)
                            }
                            database.settingQueries.upsertSetting(
                                courseHtmlCacheKey(instanceId, course.courseId),
                                TARGET_MOODLE_HTML_CACHE_VERSION,
                            )
                        }
                        updatedCount += modules.size
                    } catch (e: MoodleInvalidTokenException) {
                        return SyncResult.AuthRequired(
                            provider = authProviderId(instanceId),
                            reason = e.message ?: "Token Moodle wygasł.",
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        warnings += "Materiały (${course.shortName}): ${e.message ?: "błąd pobierania"}"
                    }
                }
            }

            // 6. Update last_synced_at
            queries.upsertMoodleInstance(
                id = instance.id,
                slug = instance.slug,
                display_name = instance.display_name,
                base_url = baseUrl,
                user_id = userId,
                full_name = instance.full_name,
                username = instance.username,
                last_synced_at = nowMs,
            )

            if (warnings.isNotEmpty()) {
                SyncResult.Partial(
                    syncedAtEpochMs = nowMs,
                    itemsUpdated = updatedCount,
                    warnings = warnings,
                )
            } else {
                SyncResult.Success(
                    syncedAtEpochMs = nowMs,
                    itemsUpdated = updatedCount,
                )
            }
        } catch (e: MoodleInvalidTokenException) {
            SyncResult.AuthRequired(
                provider = authProviderId(instanceId),
                reason = e.message ?: "Token Moodle wygasł. Zaloguj się ponownie.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: MoodleParseException) {
            SyncResult.Error(
                message = e.message ?: "Błąd odczytu danych z Moodle.",
                isNetworkOrServerError = false,
            )
        } catch (e: Throwable) {
            SyncResult.Error(
                message = e.message ?: "Nie udało się zsynchronizować Moodle.",
                isNetworkOrServerError = true,
            )
        }
    }

    /**
     * Sequentially syncs all configured Moodle instances.
     */
    suspend fun syncAllInstances(includeCourseContents: Boolean = false): SyncResult {
        val instances = getInstances()
        if (instances.isEmpty()) {
            return SyncResult.Success(
                syncedAtEpochMs = clockEpochMs(),
                itemsUpdated = 0,
                message = "Brak skonfigurowanych instancji Moodle.",
            )
        }

        var totalUpdated = 0
        var successCount = 0
        val warnings = mutableListOf<String>()
        var firstAuthRequired: SyncResult.AuthRequired? = null
        var lastError: SyncResult.Error? = null

        for (instance in instances) {
            when (val result = syncInstance(instance.id, includeCourseContents = includeCourseContents)) {
                is SyncResult.Success -> {
                    successCount++
                    totalUpdated += result.itemsUpdated
                }
                is SyncResult.Partial -> {
                    successCount++
                    totalUpdated += result.itemsUpdated
                    warnings += result.warnings
                }
                is SyncResult.AuthRequired -> {
                    if (firstAuthRequired == null) {
                        firstAuthRequired = result
                    }
                    warnings += "${instance.displayName}: ${result.reason}"
                }
                is SyncResult.Error -> {
                    lastError = result
                    warnings += "${instance.displayName}: ${result.message}"
                }
            }
        }

        val nowMs = clockEpochMs()
        if (firstAuthRequired != null && successCount == 0) {
            return firstAuthRequired
        }
        if (successCount == 0 && lastError != null) {
            return lastError
        }
        if (firstAuthRequired != null) {
            return firstAuthRequired
        }
        return if (warnings.isNotEmpty()) {
            SyncResult.Partial(
                syncedAtEpochMs = nowMs,
                itemsUpdated = totalUpdated,
                warnings = warnings,
            )
        } else {
            SyncResult.Success(
                syncedAtEpochMs = nowMs,
                itemsUpdated = totalUpdated,
            )
        }
    }

    /**
     * On-demand sync of sections, modules, and files for a single Moodle course.
     */
    suspend fun syncCourseContents(instanceId: String, courseId: Long): SyncResult {
        val instance = queries.selectMoodleInstanceById(instanceId).executeAsOneOrNull()
            ?: return SyncResult.Error("Nie znaleziono instancji Moodle: $instanceId", isNetworkOrServerError = false)
        val token = secretStore.get(tokenKey(instanceId))
        if (token.isNullOrBlank()) {
            return SyncResult.AuthRequired(
                provider = authProviderId(instanceId),
                reason = "Brak tokenu dla ${instance.display_name}. Zaloguj się ponownie.",
            )
        }

        return try {
            val baseUrl = PolslMoodleCatalog.normalizeBaseUrl(instance.base_url)
            val nowMs = clockEpochMs()
            val sections = apiClient.getCourseContents(baseUrl, token, courseId)
            val modules = mapCourseSections(
                instanceId = instanceId,
                courseId = courseId,
                sections = sections,
                fetchedAtMs = nowMs,
            )
            queries.transaction {
                queries.deleteMoodleModulesByCourse(instanceId, courseId)
                for (module in modules) {
                    upsertModuleRow(module)
                }
                database.settingQueries.upsertSetting(
                    courseHtmlCacheKey(instanceId, courseId),
                    TARGET_MOODLE_HTML_CACHE_VERSION,
                )
            }
            SyncResult.Success(syncedAtEpochMs = nowMs, itemsUpdated = modules.size)
        } catch (e: MoodleInvalidTokenException) {
            SyncResult.AuthRequired(
                provider = authProviderId(instanceId),
                reason = e.message ?: "Token Moodle wygasł.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            SyncResult.Error(
                message = e.message ?: "Nie udało się pobrać zawartości kursu.",
                isNetworkOrServerError = e !is MoodleParseException && e !is IllegalArgumentException,
            )
        }
    }

    /**
     * Downloads a Moodle course file using the stored instance token.
     */
    suspend fun downloadCourseFile(instanceId: String, fileUrl: String): Result<ByteArray> {
        return try {
            val token = secretStore.get(tokenKey(instanceId))
            if (token.isNullOrBlank()) {
                return Result.failure(
                    MoodleInvalidTokenException("Brak tokenu Moodle dla instancji $instanceId.", "invalidtoken"),
                )
            }
            val bytes = apiClient.downloadFile(fileUrl, token)
            Result.success(bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    // --- Offline SQLDelight queries ---

    fun getInstances(): List<MoodleInstance> =
        queries.selectAllMoodleInstances().executeAsList().map { it.toDomain() }

    fun getInstance(instanceId: String): MoodleInstance? =
        queries.selectMoodleInstanceById(instanceId).executeAsOneOrNull()?.toDomain()

    fun getCourses(instanceId: String? = null): List<MoodleCourse> {
        val rows = if (instanceId != null) {
            queries.selectMoodleCoursesByInstance(instanceId).executeAsList()
        } else {
            queries.selectAllMoodleCourses().executeAsList()
        }
        return rows.map { it.toDomain() }
    }

    fun getAllAssignments(instanceId: String? = null): List<MoodleAssignment> {
        val all = queries.selectAllMoodleAssignments().executeAsList().map { it.toDomain() }
        return if (instanceId != null) all.filter { it.instanceId == instanceId } else all
    }

    fun getUpcomingAssignments(fromEpochMs: Long = clockEpochMs()): List<MoodleAssignment> =
        queries.selectUpcomingMoodleAssignments(fromEpochMs).executeAsList().map { it.toDomain() }

    fun getAssignmentsInRange(startEpochMs: Long, endEpochMs: Long): List<MoodleAssignment> =
        queries.selectMoodleAssignmentsInRange(startEpochMs, endEpochMs).executeAsList().map { it.toDomain() }

    fun getAssignmentsDueWithin24h(nowEpochMs: Long = clockEpochMs()): List<MoodleAssignment> =
        getAssignmentsDueWithin(nowEpochMs, 24)

    /** Assignments due between now and [leadHours] from now that have not been submitted yet. */
    fun getAssignmentsDueWithin(nowEpochMs: Long, leadHours: Int): List<MoodleAssignment> {
        val upperBound = nowEpochMs + leadHours.coerceAtLeast(1) * 3_600_000L
        return queries.selectMoodleAssignmentsInRange(nowEpochMs, upperBound)
            .executeAsList()
            .map { it.toDomain() }
            .filter { !it.submitted }
    }

    fun getGrades(instanceId: String? = null, courseId: Long? = null): List<MoodleGrade> {
        if (instanceId != null && courseId != null) {
            return queries.selectMoodleGradesByCourse(instanceId, courseId)
                .executeAsList()
                .map { it.toDomain() }
        }
        return queries.selectAllMoodleGrades()
            .executeAsList()
            .map { it.toDomain() }
            .filter { grade ->
                (instanceId == null || grade.instanceId == instanceId) &&
                    (courseId == null || grade.courseId == courseId)
            }
    }

    fun getCourseModules(instanceId: String, courseId: Long): List<MoodleModule> =
        queries.selectMoodleModulesByCourse(instanceId, courseId).executeAsList().map { it.toDomain() }

    fun isCourseHtmlCacheCurrent(instanceId: String, courseId: Long): Boolean =
        database.settingQueries.selectSetting(courseHtmlCacheKey(instanceId, courseId)).executeAsOneOrNull() ==
            TARGET_MOODLE_HTML_CACHE_VERSION

    fun observeInstances(): Flow<List<MoodleInstance>> =
        queries.selectAllMoodleInstances().observeList { it.toDomain() }

    fun observeCourses(): Flow<List<MoodleCourse>> =
        queries.selectAllMoodleCourses().observeList { it.toDomain() }

    fun observeAllAssignments(): Flow<List<MoodleAssignment>> =
        queries.selectAllMoodleAssignments().observeList { it.toDomain() }

    fun observeGrades(): Flow<List<MoodleGrade>> =
        queries.selectAllMoodleGrades().observeList { it.toDomain() }

    fun observeCourseModules(instanceId: String, courseId: Long): Flow<List<MoodleModule>> =
        queries.selectMoodleModulesByCourse(instanceId, courseId).observeList { it.toDomain() }

    private fun <T : Any, R> Query<T>.observeList(mapper: (T) -> R): Flow<List<R>> = callbackFlow {
        val listener = Query.Listener { trySend(Unit) }
        addListener(listener)
        trySend(Unit)
        awaitClose { removeListener(listener) }
    }.conflate().map {
        withContext(Dispatchers.IO) { executeAsList().map(mapper) }
    }

    // --- Internal helpers ---

    private fun mergeAssignments(
        instanceId: String,
        baseUrl: String,
        courseNameById: Map<Long, String>,
        assignmentsResponse: MoodleAssignmentsResponse,
        calendarEvents: List<MoodleCalendarEventDto>,
        fetchedAtMs: Long,
    ): List<MoodleAssignment> {
        val result = mutableListOf<MoodleAssignment>()
        val indexByAssignId = mutableMapOf<Long, Int>()
        val unscheduledAssignsById = mutableMapOf<Long, Pair<MoodleAssignmentDto, String?>>()

        // 1. Add assignments from mod_assign_get_assignments
        for (courseBlock in assignmentsResponse.courses) {
            val resolvedCourseName = courseBlock.fullname.ifBlank {
                courseNameById[courseBlock.id] ?: courseBlock.shortname.ifBlank { null }
            }
            for (assign in courseBlock.assignments) {
                val courseId = if (assign.course > 0L) assign.course else courseBlock.id
                if (assign.duedate <= 0L) {
                    unscheduledAssignsById[assign.id] = assign to resolvedCourseName
                    continue
                }
                val assignUrl = "$baseUrl/mod/assign/view.php?id=${assign.cmid ?: assign.id}"
                val mapped = MoodleAssignment(
                    id = "$instanceId:assign:${assign.id}",
                    instanceId = instanceId,
                    courseId = courseId,
                    courseName = resolvedCourseName ?: courseNameById[courseId],
                    assignmentId = assign.id,
                    name = assign.name.ifBlank { "Zadanie ${assign.id}" },
                    description = MoodleApiClient.stripHtml(assign.intro),
                    dueEpochMs = assign.duedate * 1000L,
                    cutoffEpochMs = assign.cutoffdate.takeIf { it > 0L }?.times(1000L),
                    submitted = false,
                    url = assignUrl,
                    source = MoodleAssignmentSource.ASSIGN,
                    fetchedAtEpochMs = fetchedAtMs,
                )
                indexByAssignId[assign.id] = result.size
                result += mapped
            }
        }

        // 2. Merge calendar action events without duplicating matching assignments
        for (event in calendarEvents) {
            val dueSec = if (event.timesort > 0L) event.timesort else event.timestart
            if (dueSec <= 0L) continue
            val dueEpochMs = dueSec * 1000L
            val courseId = event.course?.id ?: 0L
            val eventCourseName = event.course?.fullname?.takeIf { it.isNotBlank() } ?: courseNameById[courseId]
            val eventUrl = event.url?.takeIf { it.isNotBlank() } ?: event.action?.url?.takeIf { it.isNotBlank() }
            val eventDescription = MoodleApiClient.stripHtml(event.description)
            val isAssignEvent = event.modulename.equals("assign", ignoreCase = true)
            val eventAssignId = if (isAssignEvent) event.instance else null

            // Match A: direct assignmentId match against scheduled assignments
            val existingByIdIdx = eventAssignId?.let { indexByAssignId[it] }
            if (existingByIdIdx != null) {
                val existing = result[existingByIdIdx]
                result[existingByIdIdx] = existing.copy(
                    courseName = existing.courseName ?: eventCourseName,
                    description = existing.description ?: eventDescription,
                    url = eventUrl ?: existing.url,
                )
                continue
            }

            // Match B: assignmentId match against an unscheduled assign (duedate == 0 in assign payload)
            val unscheduledPair = eventAssignId?.let { unscheduledAssignsById.remove(it) }
            if (unscheduledPair != null) {
                val (assign, assignCourseName) = unscheduledPair
                val resolvedCourseId = if (assign.course > 0L) assign.course else courseId
                val fallbackUrl = "$baseUrl/mod/assign/view.php?id=${assign.cmid ?: assign.id}"
                val merged = MoodleAssignment(
                    id = "$instanceId:assign:${assign.id}",
                    instanceId = instanceId,
                    courseId = resolvedCourseId,
                    courseName = assignCourseName ?: eventCourseName ?: courseNameById[resolvedCourseId],
                    assignmentId = assign.id,
                    name = assign.name.ifBlank { event.name.ifBlank { "Zadanie ${assign.id}" } },
                    description = MoodleApiClient.stripHtml(assign.intro) ?: eventDescription,
                    dueEpochMs = dueEpochMs,
                    cutoffEpochMs = assign.cutoffdate.takeIf { it > 0L }?.times(1000L),
                    submitted = false,
                    url = eventUrl ?: fallbackUrl,
                    source = MoodleAssignmentSource.ASSIGN,
                    fetchedAtEpochMs = fetchedAtMs,
                )
                indexByAssignId[assign.id] = result.size
                result += merged
                continue
            }

            // Match C: heuristic match by (courseId + normalized name + due timestamp within 60s)
            val normalizedEventName = normalizeAssignmentTitle(event.name)
            val existingByHeuristicIdx = result.indexOfFirst { existing ->
                existing.courseId == courseId &&
                    abs(existing.dueEpochMs - dueEpochMs) <= 60_000L &&
                    namesMatch(normalizeAssignmentTitle(existing.name), normalizedEventName, isAssignEvent)
            }
            if (existingByHeuristicIdx >= 0) {
                val existing = result[existingByHeuristicIdx]
                result[existingByHeuristicIdx] = existing.copy(
                    courseName = existing.courseName ?: eventCourseName,
                    description = existing.description ?: eventDescription,
                    url = eventUrl ?: existing.url,
                )
                continue
            }

            // Unmatched calendar event (e.g. quiz or standalone deadline)
            result += MoodleAssignment(
                id = "$instanceId:cal:${event.id}",
                instanceId = instanceId,
                courseId = courseId,
                courseName = eventCourseName,
                assignmentId = eventAssignId,
                name = event.name.ifBlank { "Termin (${event.id})" },
                description = eventDescription,
                dueEpochMs = dueEpochMs,
                cutoffEpochMs = null,
                submitted = false,
                url = eventUrl,
                source = MoodleAssignmentSource.CALENDAR,
                fetchedAtEpochMs = fetchedAtMs,
            )
        }

        return result.sortedBy { it.dueEpochMs }
    }

    private fun mapGradeItem(
        instanceId: String,
        courseId: Long,
        courseName: String,
        item: MoodleGradeItemDto,
        fetchedAtMs: Long,
    ): MoodleGrade? {
        val rawName = MoodleApiClient.stripHtml(item.itemname)
        val cleanFormatted = MoodleApiClient.stripHtml(item.gradeformatted)
        val cleanPercentage = MoodleApiClient.stripHtml(item.percentageformatted)
        val cleanFeedback = MoodleApiClient.stripHtml(item.feedback)

        val itemName = when {
            !rawName.isNullOrBlank() -> rawName
            item.itemtype == "course" && (cleanFormatted != null || item.graderaw != null) -> "Ocena końcowa"
            else -> return null
        }

        return MoodleGrade(
            id = "$instanceId:$courseId:${item.id}",
            instanceId = instanceId,
            courseId = courseId,
            courseName = courseName,
            itemName = itemName,
            gradeFormatted = cleanFormatted,
            gradeRaw = item.graderaw,
            gradeMax = item.grademax,
            percentage = cleanPercentage,
            feedback = cleanFeedback,
            fetchedAtEpochMs = fetchedAtMs,
        )
    }

    private fun mapCourseSections(
        instanceId: String,
        courseId: Long,
        sections: List<MoodleCourseSectionDto>,
        fetchedAtMs: Long,
    ): List<MoodleModule> {
        val rows = mutableListOf<MoodleModule>()
        for ((sectionIdx, section) in sections.withIndex()) {
            val sectionPos = if (section.section > 0 || sectionIdx == 0) section.section else sectionIdx
            val sectionName = section.name.ifBlank { "Sekcja $sectionPos" }
            val rawSummary = section.summary?.trim()
            if (rawSummary != null && hasMeaningfulHtmlContent(rawSummary)) {
                rows += MoodleModule(
                    id = "$instanceId:$courseId:section:${section.id}:summary",
                    instanceId = instanceId,
                    courseId = courseId,
                    sectionId = section.id,
                    sectionName = sectionName,
                    sectionPosition = sectionPos,
                    moduleId = -1L,
                    moduleName = sectionName,
                    modType = MOD_TYPE_SECTION_SUMMARY,
                    description = rawSummary,
                    url = null,
                    fileName = null,
                    fileUrl = null,
                    fileSize = null,
                    mimeType = null,
                    fetchedAtEpochMs = fetchedAtMs,
                )
            }
            for (module in section.modules) {
                val isLabel = module.modname.equals("label", ignoreCase = true)
                val cleanName = MoodleApiClient.stripHtml(module.name) ?: module.modname.ifBlank { "Moduł ${module.id}" }
                val rawDesc = module.description?.trim()?.takeIf(::hasMeaningfulHtmlContent)
                    ?: if (isLabel) module.name.trim().takeIf(::hasMeaningfulHtmlContent) else null
                if (module.contents.isEmpty()) {
                    rows += MoodleModule(
                        id = "$instanceId:$courseId:m${module.id}",
                        instanceId = instanceId,
                        courseId = courseId,
                        sectionId = section.id,
                        sectionName = sectionName,
                        sectionPosition = sectionPos,
                        moduleId = module.id,
                        moduleName = cleanName,
                        modType = module.modname.ifBlank { "resource" },
                        description = rawDesc,
                        url = module.url,
                        fileName = null,
                        fileUrl = null,
                        fileSize = null,
                        mimeType = null,
                        fetchedAtEpochMs = fetchedAtMs,
                    )
                } else {
                    module.contents.forEachIndexed { fileIdx, content ->
                        val rowId = if (module.contents.size == 1) {
                            "$instanceId:$courseId:m${module.id}"
                        } else {
                            "$instanceId:$courseId:m${module.id}:f$fileIdx"
                        }
                        rows += MoodleModule(
                            id = rowId,
                            instanceId = instanceId,
                            courseId = courseId,
                            sectionId = section.id,
                            sectionName = sectionName,
                            sectionPosition = sectionPos,
                            moduleId = module.id,
                            moduleName = cleanName,
                            modType = module.modname.ifBlank { content.type.ifBlank { "resource" } },
                            description = rawDesc,
                            url = module.url,
                            fileName = content.filename.ifBlank { null },
                            fileUrl = content.fileurl?.ifBlank { null },
                            fileSize = content.filesize,
                            mimeType = content.mimetype?.ifBlank { null },
                            fetchedAtEpochMs = fetchedAtMs,
                        )
                    }
                }
            }
        }
        return rows
    }

    private fun hasMeaningfulHtmlContent(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        if (raw.contains("<table", ignoreCase = true) ||
            raw.contains("&lt;table", ignoreCase = true) ||
            raw.contains("<img", ignoreCase = true)
        ) {
            return true
        }
        return MoodleApiClient.stripHtml(raw) != null
    }

    private fun upsertModuleRow(module: MoodleModule) {
        queries.upsertMoodleCourseModule(
            id = module.id,
            instance_id = module.instanceId,
            course_id = module.courseId,
            section_id = module.sectionId,
            section_name = module.sectionName,
            section_position = module.sectionPosition.toLong(),
            module_id = module.moduleId,
            module_name = module.moduleName,
            mod_type = module.modType,
            description = module.description,
            url = module.url,
            file_name = module.fileName,
            file_url = module.fileUrl,
            file_size = module.fileSize,
            mime_type = module.mimeType,
            fetched_at = module.fetchedAtEpochMs,
        )
    }

    private fun normalizeAssignmentTitle(raw: String): String {
        val trimmed = raw.trim().lowercase()
        val suffixes = listOf(
            " - termin oddania",
            " - oddanie",
            " - zadanie",
            " is due",
            " due",
        )
        for (suffix in suffixes) {
            if (trimmed.endsWith(suffix)) {
                return trimmed.removeSuffix(suffix).trim()
            }
        }
        return trimmed
    }

    private fun namesMatch(assignName: String, eventName: String, isAssignEvent: Boolean): Boolean {
        if (assignName.isEmpty() || eventName.isEmpty()) return false
        if (assignName == eventName) return true
        return isAssignEvent && assignName.length >= 4 && eventName.startsWith(assignName)
    }

    companion object {
        const val MOD_TYPE_SECTION_SUMMARY: String = "section_summary"
        const val KEY_MOODLE_HTML_CACHE_VERSION: String = "moodle_html_cache_v"
        const val TARGET_MOODLE_HTML_CACHE_VERSION: String = "2"
        private const val SECONDS_IN_24H: Long = 86_400L
        private const val MILLIS_IN_24H: Long = 86_400_000L

        fun tokenKey(instanceId: String): String = "moodle_token_$instanceId"

        fun authProviderId(instanceId: String): String = "moodle:$instanceId"

        fun courseHtmlCacheKey(instanceId: String, courseId: Long): String =
            "$KEY_MOODLE_HTML_CACHE_VERSION:$instanceId:$courseId"
    }
}

private fun Moodle_instance.toDomain(): MoodleInstance = MoodleInstance(
    id = id,
    slug = slug,
    displayName = display_name,
    baseUrl = base_url,
    userId = user_id,
    fullName = full_name,
    username = username,
    lastSyncedAtEpochMs = last_synced_at,
)

private fun Moodle_course.toDomain(): MoodleCourse = MoodleCourse(
    id = id,
    instanceId = instance_id,
    courseId = course_id,
    shortName = short_name,
    fullName = full_name,
    visible = visible != 0L,
    fetchedAtEpochMs = fetched_at,
)

private fun Moodle_assignment.toDomain(): MoodleAssignment = MoodleAssignment(
    id = id,
    instanceId = instance_id,
    courseId = course_id,
    courseName = course_name,
    assignmentId = assignment_id,
    name = name,
    description = description,
    dueEpochMs = due_epoch_ms,
    cutoffEpochMs = cutoff_epoch_ms,
    submitted = submitted != 0L,
    url = url,
    source = MoodleAssignmentSource.fromDb(source),
    fetchedAtEpochMs = fetched_at,
)

private fun Moodle_grade.toDomain(): MoodleGrade = MoodleGrade(
    id = id,
    instanceId = instance_id,
    courseId = course_id,
    courseName = course_name,
    itemName = item_name,
    gradeFormatted = grade_formatted,
    gradeRaw = grade_raw,
    gradeMax = grade_max,
    percentage = percentage,
    feedback = feedback,
    fetchedAtEpochMs = fetched_at,
)

private fun Moodle_course_module.toDomain(): MoodleModule = MoodleModule(
    id = id,
    instanceId = instance_id,
    courseId = course_id,
    sectionId = section_id,
    sectionName = section_name,
    sectionPosition = section_position.toInt(),
    moduleId = module_id,
    moduleName = module_name,
    modType = mod_type,
    description = description,
    url = url,
    fileName = file_name,
    fileUrl = file_url,
    fileSize = file_size,
    mimeType = mime_type,
    fetchedAtEpochMs = fetched_at,
)
