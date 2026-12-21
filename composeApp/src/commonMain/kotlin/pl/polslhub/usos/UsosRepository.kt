package pl.polslhub.usos

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import pl.polslhub.db.Lesson as DbLesson
import pl.polslhub.db.Plan as DbPlan
import pl.polslhub.db.Plan_change as DbPlanChange
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.db.Usos_grade as DbUsosGrade
import pl.polslhub.db.Usos_test_node as DbUsosTestNode
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.Lesson
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanChange
import pl.polslhub.model.PlanKind
import pl.polslhub.model.SyncResult
import pl.polslhub.model.UsosGrade
import pl.polslhub.model.UsosTestNode
import kotlin.coroutines.CoroutineContext

data class PlanPreviewResult(
    val plan: Plan,
    val lessons: List<Lesson>,
    val error: String?,
)

data class UsosGradesSyncResult(
    val syncResult: SyncResult,
    val newGradesCount: Int,
    val totalGradesCount: Int,
)

data class UsosTestsSyncResult(
    val syncResult: SyncResult,
    val totalNodesCount: Int,
    val missingScope: Boolean = false,
)

/**
 * Offline-first repository orchestrating USOS OAuth state, sequential week-by-week semester
 * timetable sync, semantic timetable diffing, grades sync, and SQLDelight persistence.
 */
class UsosRepository(
    private val database: PolslHubDatabase,
    private val apiClient: UsosApiClient,
    private val oauthClient: UsosOAuthClient,
    private val clockMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val timeZone: TimeZone = UsosApiClient.WARSAW_TIME_ZONE,
    private val queryContext: CoroutineContext = Dispatchers.IO,
) {
    private val planQueries get() = database.planQueries
    private val gradeQueries get() = database.usosGradeQueries
    private val testQueries get() = database.usosTestQueries

    // ---------------------------------------------------------------------
    // Plan management
    // ---------------------------------------------------------------------

    /**
     * Ensures the default personal plan (`id = "me"`, `"Mój plan"`) exists in the database
     * and activates it if no other plan is currently active.
     */
    fun ensureDefaultPlan(): Plan {
        val existingMe = planQueries.selectPlanById(DEFAULT_ME_PLAN_ID).executeAsOneOrNull()
        if (existingMe != null) {
            if (planQueries.selectActivePlan().executeAsOneOrNull() == null) {
                planQueries.activatePlan(existingMe.id)
                return existingMe.toDomain().copy(isActive = true)
            }
            return existingMe.toDomain()
        }

        val hasActive = planQueries.selectActivePlan().executeAsOneOrNull() != null
        val shouldActivate = !hasActive
        planQueries.upsertPlan(
            id = DEFAULT_ME_PLAN_ID,
            name = DEFAULT_ME_PLAN_NAME,
            kind = PlanKind.ME.dbValue,
            source = DEFAULT_ME_PLAN_ID,
            is_active = if (shouldActivate) 1L else 0L,
            last_synced_at = null,
        )
        return Plan(
            id = DEFAULT_ME_PLAN_ID,
            name = DEFAULT_ME_PLAN_NAME,
            kind = PlanKind.ME,
            source = DEFAULT_ME_PLAN_ID,
            isActive = shouldActivate,
            lastSyncedAtEpochMs = null,
        )
    }

    fun addLecturerPlan(
        userId: String,
        displayName: String,
        activate: Boolean = true,
    ): Plan = upsertCustomPlan(
        id = "lecturer:${userId.trim()}",
        name = displayName.trim().ifEmpty { "Prowadzący $userId" },
        kind = PlanKind.LECTURER,
        source = userId.trim(),
        activate = activate,
    )

    fun addRoomPlan(
        roomId: String,
        displayName: String,
        activate: Boolean = true,
    ): Plan = upsertCustomPlan(
        id = "room:${roomId.trim()}",
        name = displayName.trim().ifEmpty { "Sala $roomId" },
        kind = PlanKind.ROOM,
        source = roomId.trim(),
        activate = activate,
    )

    fun addGroupPlan(
        unitId: String,
        groupNumber: Int,
        displayName: String,
        activate: Boolean = true,
    ): Plan = upsertCustomPlan(
        id = "group:${unitId.trim()}:$groupNumber",
        name = displayName.trim().ifEmpty { "Grupa $groupNumber ($unitId)" },
        kind = PlanKind.GROUP,
        source = "${unitId.trim()}|$groupNumber",
        activate = activate,
    )

    private fun upsertCustomPlan(
        id: String,
        name: String,
        kind: PlanKind,
        source: String,
        activate: Boolean,
    ): Plan {
        val existing = planQueries.selectPlanById(id).executeAsOneOrNull()
        val finalActive = activate || (existing?.is_active == 1L) ||
            (planQueries.selectActivePlan().executeAsOneOrNull() == null)
        database.transaction {
            if (activate) {
                planQueries.deactivateAllPlans()
            }
            planQueries.upsertPlan(
                id = id,
                name = name,
                kind = kind.dbValue,
                source = source,
                is_active = if (finalActive) 1L else 0L,
                last_synced_at = existing?.last_synced_at,
            )
        }
        return Plan(
            id = id,
            name = name,
            kind = kind,
            source = source,
            isActive = finalActive,
            lastSyncedAtEpochMs = existing?.last_synced_at,
        )
    }

    fun setActivePlan(planId: String) {
        database.transaction {
            planQueries.deactivateAllPlans()
            planQueries.activatePlan(planId)
        }
    }

    fun deletePlan(planId: String) {
        database.transaction {
            val target = planQueries.selectPlanById(planId).executeAsOneOrNull()
            planQueries.deleteLessonsByPlan(planId)
            planQueries.deleteChangesByPlan(planId)
            planQueries.deletePlanById(planId)
            if (target?.is_active == 1L) {
                val fallback = planQueries.selectAllPlans().executeAsList().firstOrNull()
                if (fallback != null) {
                    planQueries.activatePlan(fallback.id)
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Timetable sync (sequential week-by-week + atomic DB swap + diff)
    // ---------------------------------------------------------------------

    suspend fun syncActivePlan(): SyncResult {
        val active = getActivePlan() ?: ensureDefaultPlan()
        return syncPlan(active.id)
    }

    /**
     * Syncs [planId] from USOS. With [windowDays] only the next [windowDays] days (from today) are fetched,
     * compared and replaced; lessons outside that window stay as they are. Used by the cheap daily check.
     */
    suspend fun syncPlan(planId: String, windowDays: Int? = null): SyncResult {
        val plan = planQueries.selectPlanById(planId).executeAsOneOrNull()?.toDomain()
            ?: return SyncResult.Error("Nie znaleziono planu o ID '$planId'.", isNetworkOrServerError = false)

        if (plan.kind == PlanKind.ME && !oauthClient.isLoggedIn()) {
            return SyncResult.AuthRequired(
                provider = "usos",
                reason = "Zaloguj się do USOS, aby pobrać swój plan zajęć.",
            )
        }

        return try {
            val nowMs = clockMillis()
            val allOldLessons = planQueries.selectLessonsByPlan(plan.id)
                .executeAsList()
                .map { it.toDomain() }
            val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(timeZone).date
            val window: LongRange? = windowDays?.let { daysCount ->
                val fromMs = today.atStartOfDayIn(timeZone).toEpochMilliseconds()
                val toMs = today.plus(daysCount, DateTimeUnit.DAY).atStartOfDayIn(timeZone).toEpochMilliseconds()
                fromMs until toMs
            }
            val newLessons = if (windowDays != null && window != null) {
                fetchLessons(plan, nowMs, today, today.plus(windowDays - 1, DateTimeUnit.DAY))
                    .filter { it.startEpochMs in window }
            } else {
                fetchSemesterLessons(plan, nowMs)
            }
            val oldLessons = if (window != null) allOldLessons.filter { it.startEpochMs in window } else allOldLessons
            val keptLessons = if (window != null) allOldLessons.filter { it.startEpochMs !in window } else emptyList()

            val shouldDiff = plan.lastSyncedAtEpochMs != null || oldLessons.isNotEmpty()
            val detectedChanges = if (shouldDiff) {
                TimetableDiffEngine.diff(
                    planId = plan.id,
                    oldLessons = oldLessons,
                    newLessons = newLessons,
                    detectedAtEpochMs = nowMs,
                    timeZone = timeZone,
                )
            } else {
                emptyList()
            }

            database.transaction {
                planQueries.deleteLessonsByPlan(plan.id)
                for (lesson in keptLessons + newLessons) {
                    planQueries.upsertLesson(
                        id = lesson.id,
                        plan_id = lesson.planId,
                        course_id = lesson.courseId,
                        course_name = lesson.courseName,
                        class_type = lesson.classType,
                        group_no = lesson.groupNo?.toLong(),
                        start_epoch_ms = lesson.startEpochMs,
                        end_epoch_ms = lesson.endEpochMs,
                        room = lesson.room,
                        building = lesson.building,
                        lecturers = lesson.lecturers,
                        unit_id = lesson.unitId,
                        fetched_at = lesson.fetchedAtEpochMs,
                    )
                }
                for (change in detectedChanges) {
                    planQueries.insertPlanChange(
                        plan_id = change.planId,
                        kind = change.kind.dbValue,
                        summary = change.summary,
                        before_json = change.beforeJson,
                        after_json = change.afterJson,
                        detected_at = change.detectedAtEpochMs,
                        seen = if (change.seen) 1L else 0L,
                    )
                }
                planQueries.updatePlanLastSynced(nowMs, plan.id)
            }

            SyncResult.Success(
                syncedAtEpochMs = nowMs,
                itemsUpdated = newLessons.size,
                message = if (detectedChanges.isNotEmpty()) {
                    "Wykryto zmian w planie: ${detectedChanges.size}"
                } else {
                    null
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsosAuthExpiredException) {
            SyncResult.AuthRequired(
                provider = "usos",
                reason = e.message ?: "Sesja USOS wygasła.",
            )
        } catch (e: UsosApiException) {
            SyncResult.Error(
                message = e.message ?: "Błąd synchronizacji planu USOS.",
                isNetworkOrServerError = e is UsosNetworkException || (e.statusCode != null && e.statusCode >= 500),
            )
        }
    }

    /**
     * Fetches a lecturer's semester timetable for read-only preview, without persisting
     * the plan or its lessons. Lessons carry a synthetic `preview:` plan id.
     */
    suspend fun fetchLecturerPreview(userId: String, displayName: String): PlanPreviewResult {
        val plan = Plan(
            id = "preview:lecturer:${userId.trim()}",
            name = displayName.trim().ifEmpty { "Prowadzący $userId" },
            kind = PlanKind.LECTURER,
            source = userId.trim(),
            isActive = false,
            lastSyncedAtEpochMs = null,
        )
        return try {
            val lessons = fetchSemesterLessons(plan, clockMillis())
            PlanPreviewResult(plan, lessons, error = null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsosAuthExpiredException) {
            PlanPreviewResult(plan, emptyList(), error = e.message ?: "Sesja USOS wygasła.")
        } catch (e: UsosApiException) {
            PlanPreviewResult(plan, emptyList(), error = e.message ?: "Nie udało się pobrać planu prowadzącego.")
        }
    }

    private suspend fun fetchSemesterLessons(plan: Plan, nowMs: Long): List<Lesson> {
        val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(timeZone).date
        val (startDate, endDate) = resolveSemesterWindow(today)
        return fetchLessons(plan, nowMs, startDate, endDate)
    }

    private suspend fun fetchLessons(plan: Plan, nowMs: Long, startDate: LocalDate, endDate: LocalDate): List<Lesson> {
        val rawActivities = fetchActivitiesSequentially(plan, startDate, endDate)

        val lecturerIds = rawActivities
            .flatMap { it.lecturerIds.orEmpty() }
            .distinct()
        val resolvedUsers = if (lecturerIds.isNotEmpty()) {
            apiClient.getUsersByIds(lecturerIds)
        } else {
            emptyMap()
        }

        return rawActivities
            .map { dto -> dto.toDomainLesson(plan.id, resolvedUsers, nowMs) }
            .distinctBy { it.id }
            .sortedBy { it.startEpochMs }
    }

    private suspend fun resolveSemesterWindow(today: LocalDate): Pair<LocalDate, LocalDate> {
        val fallbackEnd = today.plus(DEFAULT_SYNC_WEEKS * 7 - 1, DateTimeUnit.DAY)
        val activeTerms = apiClient.getTermsIndex(termType = "semester", activeOnly = true)

        val candidates = activeTerms.mapNotNull { term ->
            val start = term.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return@mapNotNull null
            val rawEnd = (term.endDate ?: term.finishDate)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return@mapNotNull null
            if (rawEnd < start) return@mapNotNull null
            Triple(term, start, rawEnd)
        }

        val matching = candidates.firstOrNull { (_, start, end) -> today >= start && today <= end }
            ?: candidates.maxByOrNull { (term, _, _) -> term.orderKey ?: 0.0 }

        if (matching == null) {
            return today to fallbackEnd
        }

        val (_, start, rawEnd) = matching
        val maxEnd = start.plus(MAX_SEMESTER_DAYS, DateTimeUnit.DAY)
        val boundedEnd = if (rawEnd > maxEnd) maxEnd else rawEnd
        return start to boundedEnd
    }

    private suspend fun fetchActivitiesSequentially(
        plan: Plan,
        startDate: LocalDate,
        endDate: LocalDate,
    ): List<UsosActivityDto> {
        val collected = mutableListOf<UsosActivityDto>()
        var cursor = startDate
        while (cursor <= endDate) {
            val remainingDays = cursor.daysUntil(endDate) + 1
            val days = remainingDays.coerceIn(1, 7)

            val weekItems = when (plan.kind) {
                PlanKind.ME -> apiClient.getUserTimetable(cursor, days)
                PlanKind.LECTURER -> apiClient.getStaffTimetable(plan.source, cursor, days)
                PlanKind.ROOM -> apiClient.getRoomTimetable(plan.source, cursor, days)
                PlanKind.GROUP -> {
                    val (unitId, groupNo) = parseGroupSource(plan.source)
                    apiClient.getClassgroupTimetable(unitId, groupNo, cursor, days)
                }
            }
            collected.addAll(weekItems)
            cursor = cursor.plus(7, DateTimeUnit.DAY)
        }
        return collected
    }

    private fun parseGroupSource(source: String): Pair<String, Int> {
        val sepIdx = source.lastIndexOf('|').takeIf { it >= 0 } ?: source.lastIndexOf(':')
        if (sepIdx <= 0 || sepIdx >= source.lastIndex) {
            throw UsosApiException("Nieprawidłowy identyfikator grupy zajęciowej: '$source'.")
        }
        val unitId = source.substring(0, sepIdx)
        val groupNo = source.substring(sepIdx + 1).toIntOrNull()
            ?: throw UsosApiException("Nieprawidłowy numer grupy w '$source'.")
        return unitId to groupNo
    }

    private fun UsosActivityDto.toDomainLesson(
        planId: String,
        usersById: Map<String, UsosUserDto?>,
        fetchedAtMs: Long,
    ): Lesson {
        val startMs = UsosApiClient.parseUsosDateTimeEpochMs(startTime, timeZone)
        val endMs = UsosApiClient.parseUsosDateTimeEpochMs(endTime, timeZone)

        val resolvedCourseName = courseName?.localized()
            ?: name?.localized()
            ?: courseId?.takeIf { it.isNotBlank() }
            ?: "Zajęcia"

        val resolvedClassType = classtypeName?.localized() ?: when (type) {
            "exam" -> "Egzamin"
            "meeting" -> "Spotkanie"
            else -> null
        }

        val resolvedLecturers = lecturerIds.orEmpty()
            .mapNotNull { id -> usersById[id.toString()]?.fullDisplayName()?.takeIf { it.isNotBlank() } }
            .distinct()
            .joinToString(", ")
            .takeIf { it.isNotEmpty() }

        val resolvedRoom = roomNumber?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedBuilding = buildingName?.localized()

        val stableId = TimetableDiffEngine.lessonId(
            planId = planId,
            courseId = courseId,
            courseName = resolvedCourseName,
            classType = resolvedClassType,
            startEpochMs = startMs,
            groupNo = groupNumber,
        )

        return Lesson(
            id = stableId,
            planId = planId,
            courseId = courseId?.takeIf { it.isNotBlank() },
            courseName = resolvedCourseName,
            classType = resolvedClassType,
            groupNo = groupNumber,
            startEpochMs = startMs,
            endEpochMs = endMs,
            room = resolvedRoom,
            building = resolvedBuilding,
            lecturers = resolvedLecturers,
            unitId = unitId?.takeIf { it.isNotBlank() },
            fetchedAtEpochMs = fetchedAtMs,
        )
    }

    // ---------------------------------------------------------------------
    // Grades sync
    // ---------------------------------------------------------------------

    suspend fun syncGrades(): UsosGradesSyncResult {
        if (!oauthClient.isLoggedIn()) {
            return UsosGradesSyncResult(
                syncResult = SyncResult.AuthRequired("usos", "Zaloguj się do USOS, aby pobrać oceny."),
                newGradesCount = 0,
                totalGradesCount = 0,
            )
        }

        return try {
            val nowMs = clockMillis()
            val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(timeZone).date
            val allSemesters = apiClient.getTermsIndex(termType = "semester", activeOnly = false)
            val selectedTerms = selectTermsForGradesSync(allSemesters, today)
            val termNamesById = allSemesters.associate { it.id to (it.name?.localized() ?: it.id) }
            val selectedTermIds = selectedTerms.map { it.id }

            var latestError: UsosApiException? = null
            val latestGrades = try {
                apiClient.getLatestGrades(days = 30)
            } catch (e: CancellationException) {
                throw e
            } catch (e: UsosAuthExpiredException) {
                throw e
            } catch (e: UsosScopeMissingException) {
                throw e
            } catch (e: UsosApiException) {
                latestError = e
                emptyList()
            }

            var termsError: UsosApiException? = null
            val termsMap = if (selectedTermIds.isNotEmpty()) {
                try {
                    apiClient.getGradesByTerms(selectedTermIds)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: UsosAuthExpiredException) {
                    throw e
                } catch (e: UsosScopeMissingException) {
                    throw e
                } catch (e: UsosApiException) {
                    termsError = e
                    emptyMap()
                }
            } else {
                emptyMap()
            }

            if (latestError != null && (termsError != null || selectedTermIds.isEmpty())) {
                throw (termsError ?: latestError)
            }

            // Build course name cache from latestGrades + existing lessons in DB
            val courseNameCache = linkedMapOf<String, String>()
            for (g in latestGrades) {
                val cid = g.courseEdition?.courseId ?: g.unit?.courseId
                val cname = g.courseEdition?.courseName?.localized() ?: g.unit?.courseName?.localized()
                if (!cid.isNullOrBlank() && !cname.isNullOrBlank()) {
                    courseNameCache[cid] = cname
                }
            }
            for (planRow in planQueries.selectAllPlans().executeAsList()) {
                for (lessonRow in planQueries.selectLessonsByPlan(planRow.id).executeAsList()) {
                    val cid = lessonRow.course_id
                    if (!cid.isNullOrBlank() && cid !in courseNameCache) {
                        courseNameCache[cid] = lessonRow.course_name
                    }
                }
            }

            val allGradeCourseIds = (
                latestGrades.mapNotNull { it.courseEdition?.courseId ?: it.unit?.courseId } +
                    termsMap.values.filterNotNull().flatMap { it.keys }
                ).filter { it.isNotBlank() }.distinct()

            val courseEctsCache = linkedMapOf<String, Double>()
            if (allGradeCourseIds.isNotEmpty()) {
                val fetchedCourses = try {
                    apiClient.getCoursesByIds(allGradeCourseIds)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: UsosAuthExpiredException) {
                    throw e
                } catch (e: UsosScopeMissingException) {
                    throw e
                } catch (_: UsosApiException) {
                    emptyMap()
                }
                for ((cid, dto) in fetchedCourses) {
                    val name = dto?.name?.localized()
                    if (!name.isNullOrBlank() && cid !in courseNameCache) {
                        courseNameCache[cid] = name
                    }
                    dto?.ectsCreditsSimplified?.let { ects ->
                        courseEctsCache[cid] = ects
                    }
                }
            }

            val existingById = gradeQueries.selectAllUsosGrades()
                .executeAsList()
                .associateBy { it.id }
            val isInitialSync = existingById.isEmpty()

            val latestIds = HashSet<String>()
            val mergedGrades = LinkedHashMap<String, UsosGrade>()

            // 1. Index latest grades
            for (dto in latestGrades) {
                val termId = dto.courseEdition?.termId ?: dto.unit?.termId ?: continue
                val courseId = dto.courseEdition?.courseId ?: dto.unit?.courseId ?: continue
                if (dto.valueSymbol.isBlank() && dto.valueDescription?.localized().isNullOrBlank()) continue
                val courseName = dto.courseEdition?.courseName?.localized()
                    ?: dto.unit?.courseName?.localized()
                    ?: courseNameCache[courseId]
                    ?: courseId

                val gradeId = buildGradeId(termId, courseId, dto, unitIdFallback = dto.unit?.id)
                latestIds.add(gradeId)

                val prev = existingById[gradeId]
                val isNewlySeen = isGradeNewlySeen(isInitialSync, inLatest = true, prev = prev, dto = dto)
                val finalIsNew = if (isInitialSync) true else (isNewlySeen || (prev?.is_new == 1L))

                mergedGrades[gradeId] = dto.toDomainGrade(
                    id = gradeId,
                    termId = termId,
                    termName = termNamesById[termId],
                    courseId = courseId,
                    courseName = courseName,
                    isNew = finalIsNew,
                    fetchedAtMs = nowMs,
                    ects = courseEctsCache[courseId] ?: prev?.ects,
                )
            }

            // 2. Merge terms2 grades (preserving all course & unit grades for synced terms)
            for ((termId, coursesMap) in termsMap) {
                if (coursesMap == null) continue
                for ((courseId, block) in coursesMap) {
                    if (block == null) continue
                    val courseName = courseNameCache[courseId] ?: courseId

                    val taggedSessionMaps = buildList {
                        block.courseGrades.forEach { add(null to it) }
                        block.courseUnitsGrades.forEach { (unitId, list) ->
                            list.forEach { add(unitId to it) }
                        }
                    }

                    for ((unitId, sessionMap) in taggedSessionMaps) {
                        for ((sessionKey, dto) in sessionMap) {
                            if (dto == null) continue
                            if (dto.valueSymbol.isBlank() && dto.valueDescription?.localized().isNullOrBlank()) continue
                            val sessionNum = dto.examSessionNumber ?: sessionKey.toIntOrNull()
                            val effectiveDto = if (dto.examSessionNumber == null && sessionNum != null) {
                                dto.copy(examSessionNumber = sessionNum)
                            } else {
                                dto
                            }
                            val gradeId = buildGradeId(termId, courseId, effectiveDto, unitIdFallback = unitId)
                            if (gradeId in mergedGrades) continue

                            val prev = existingById[gradeId]
                            val inLatest = gradeId in latestIds
                            val isNewlySeen = isGradeNewlySeen(isInitialSync, inLatest, prev, effectiveDto)
                            val finalIsNew = if (isInitialSync) {
                                inLatest
                            } else {
                                isNewlySeen || (prev?.is_new == 1L)
                            }

                            mergedGrades[gradeId] = effectiveDto.toDomainGrade(
                                id = gradeId,
                                termId = termId,
                                termName = termNamesById[termId],
                                courseId = courseId,
                                courseName = courseName,
                                isNew = finalIsNew,
                                fetchedAtMs = nowMs,
                                ects = courseEctsCache[courseId] ?: prev?.ects,
                            )
                        }
                    }
                }
            }

            val newlyDetectedCount = mergedGrades.values.count { grade ->
                val prev = existingById[grade.id]
                if (isInitialSync) {
                    grade.id in latestIds
                } else {
                    prev == null ||
                        prev.value_symbol != grade.valueSymbol ||
                        prev.date_modified != grade.dateModified
                }
            }

            database.transaction {
                for (grade in mergedGrades.values) {
                    gradeQueries.upsertUsosGrade(
                        id = grade.id,
                        term_id = grade.termId,
                        term_name = grade.termName,
                        course_id = grade.courseId,
                        course_name = grade.courseName,
                        exam_session_number = grade.examSessionNumber?.toLong(),
                        value_symbol = grade.valueSymbol,
                        value_description = grade.valueDescription,
                        passes = grade.passes?.let { if (it) 1L else 0L },
                        comment = grade.comment,
                        date_modified = grade.dateModified,
                        is_new = if (grade.isNew) 1L else 0L,
                        fetched_at = grade.fetchedAtEpochMs,
                        ects = grade.ects,
                    )
                }
            }

            val warnings = listOfNotNull(
                latestError?.let { "Nie udało się pobrać ostatnich ocen: ${it.message}" },
                termsError?.let { "Nie udało się pobrać ocen semestralnych: ${it.message}" },
            )
            val syncResult = if (warnings.isEmpty()) {
                SyncResult.Success(
                    syncedAtEpochMs = nowMs,
                    itemsUpdated = mergedGrades.size,
                )
            } else {
                SyncResult.Partial(
                    syncedAtEpochMs = nowMs,
                    itemsUpdated = mergedGrades.size,
                    warnings = warnings,
                )
            }

            UsosGradesSyncResult(
                syncResult = syncResult,
                newGradesCount = newlyDetectedCount,
                totalGradesCount = mergedGrades.size,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsosAuthExpiredException) {
            UsosGradesSyncResult(
                syncResult = SyncResult.AuthRequired("usos", e.message ?: "Sesja USOS wygasła."),
                newGradesCount = 0,
                totalGradesCount = 0,
            )
        } catch (e: UsosScopeMissingException) {
            UsosGradesSyncResult(
                syncResult = SyncResult.AuthRequired("usos", e.message ?: "Brak uprawnień USOS."),
                newGradesCount = 0,
                totalGradesCount = 0,
            )
        } catch (e: UsosApiException) {
            UsosGradesSyncResult(
                syncResult = SyncResult.Error(
                    message = e.message ?: "Błąd synchronizacji ocen USOS.",
                    isNetworkOrServerError = e is UsosNetworkException || (e.statusCode != null && e.statusCode >= 500),
                ),
                newGradesCount = 0,
                totalGradesCount = 0,
            )
        }
    }

    internal fun selectTermsForGradesSync(
        allSemesters: List<UsosTermDto>,
        today: LocalDate = Instant.fromEpochMilliseconds(clockMillis()).toLocalDateTime(timeZone).date,
    ): List<UsosTermDto> {
        val parsedStarts = allSemesters.map { term ->
            val parsedStart = term.startDate?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
                runCatching { LocalDate.parse(raw) }.getOrNull()
            }
            term to parsedStart
        }
        val hasValidStartDates = parsedStarts.any { (_, start) -> start != null }
        val candidates = if (hasValidStartDates) {
            parsedStarts.mapNotNull { (term, start) ->
                if (start != null && start <= today) term else null
            }
        } else {
            allSemesters
        }
        return candidates
            .sortedWith(
                compareByDescending<UsosTermDto> { it.orderKey ?: 0.0 }
                    .thenByDescending { it.startDate.orEmpty() },
            )
            .take(MAX_GRADE_TERMS)
    }

    private fun buildGradeId(
        termId: String,
        courseId: String,
        dto: UsosGradeDto,
        unitIdFallback: String? = null,
    ): String {
        val examPart = dto.examId.ifBlank { unitIdFallback ?: dto.gradeTypeId ?: "grade" }
        val sessionPart = dto.examSessionNumber ?: 1
        return "$termId:$courseId:$examPart:$sessionPart"
    }

    private fun isGradeNewlySeen(
        isInitialSync: Boolean,
        inLatest: Boolean,
        prev: DbUsosGrade?,
        dto: UsosGradeDto,
    ): Boolean {
        val normalizedSymbol = dto.valueSymbol.ifBlank { "—" }
        if (isInitialSync) return inLatest
        if (prev == null) return true
        return prev.value_symbol != normalizedSymbol || prev.date_modified != dto.dateModified
    }

    private fun UsosGradeDto.toDomainGrade(
        id: String,
        termId: String,
        termName: String?,
        courseId: String,
        courseName: String,
        isNew: Boolean,
        fetchedAtMs: Long,
        ects: Double? = null,
    ): UsosGrade = UsosGrade(
        id = id,
        termId = termId,
        termName = termName,
        courseId = courseId,
        courseName = courseName,
        examSessionNumber = examSessionNumber,
        valueSymbol = valueSymbol.ifBlank { "—" },
        valueDescription = valueDescription?.localized(),
        passes = passes,
        comment = comment?.takeIf { it.isNotBlank() },
        dateModified = dateModified?.takeIf { it.isNotBlank() },
        isNew = isNew,
        fetchedAtEpochMs = fetchedAtMs,
        ects = ects,
    )

    // ---------------------------------------------------------------------
    // Sprawdziany (crstests) sync
    // ---------------------------------------------------------------------

    /**
     * Full crstests refresh. With [onlyRootIds] only those test trees are re-fetched and replaced
     * (the rest of the stored nodes stays untouched); [participantOverride] reuses an already
     * downloaded `participant` answer.
     */
    suspend fun syncCrstests(
        onlyRootIds: Set<String>? = null,
        participantOverride: UsosCrstestsParticipantResponseDto? = null,
    ): UsosTestsSyncResult {
        if (!oauthClient.isLoggedIn()) {
            return UsosTestsSyncResult(
                syncResult = SyncResult.AuthRequired("usos", "Zaloguj się do USOS, aby pobrać sprawdziany."),
                totalNodesCount = 0,
                missingScope = false,
            )
        }

        return try {
            val nowMs = clockMillis()
            val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(timeZone).date
            val participant = participantOverride ?: apiClient.getCrstestsParticipant()
            val selectedTermIds = selectTermIdsForCrstests(participant, today)

            data class PendingNode(
                val rootId: String,
                val termId: String,
                val termName: String?,
                val courseId: String?,
                val courseName: String,
                val parentId: String?,
                val dto: UsosCrstestsNodeDto,
            )

            val pendingNodes = mutableListOf<PendingNode>()
            for (termId in selectedTermIds) {
                val roots = participant.tests[termId].orEmpty()
                val termName = participant.terms[termId]?.name?.localized() ?: termId
                for (root in roots) {
                    val rootId = root.resolvedRootId() ?: continue
                    if (onlyRootIds != null && rootId !in onlyRootIds) continue
                    val courseId = root.courseEdition?.courseId ?: root.courseId
                    val courseName = root.courseEdition?.courseName?.localized()
                        ?: root.courseName?.localized()
                        ?: root.name?.localized()
                        ?: courseId
                        ?: "Przedmiot"

                    val treeRoot = apiClient.getCrstestsNodeTree(rootId)
                    val flattened = flattenCrstestsTree(treeRoot, rootId)
                    for ((dto, resolvedParentId) in flattened) {
                        pendingNodes.add(
                            PendingNode(
                                rootId = rootId,
                                termId = termId,
                                termName = termName,
                                courseId = courseId,
                                courseName = courseName,
                                parentId = resolvedParentId,
                                dto = dto,
                            ),
                        )
                    }
                }
            }

            val existingById = getAllTestNodes().associateBy { it.id }
            val pointsByNodeId = linkedMapOf<String, UsosTestPointDto>()
            val gradesByNodeId = linkedMapOf<String, UsosTestPointDto>()
            val detailsByNodeId = linkedMapOf<String, UsosCrstestsNodeDto>()
            val failedPointsRoots = mutableSetOf<String>()
            val failedGradesRoots = mutableSetOf<String>()
            val warnings = mutableListOf<String>()

            // USOS `user_points` / `user_grades` require all `node_ids` in a single request
            // to belong to the SAME test tree (`rootId`).
            for ((rootId, treeItems) in pendingNodes.groupBy { it.rootId }) {
                val treeNodeIds = treeItems.mapNotNull { it.dto.resolvedId() }.distinct()
                val treeTaskIds = treeItems
                    .filter { it.dto.type.trim().equals("task", ignoreCase = true) }
                    .mapNotNull { it.dto.resolvedId() }
                    .distinct()
                val treeGradeIds = treeItems
                    .filter { it.dto.type.trim().equals("grade", ignoreCase = true) }
                    .mapNotNull { it.dto.resolvedId() }
                    .distinct()

                if (treeNodeIds.isNotEmpty()) {
                    val fetchedPoints = try {
                        apiClient.getCrstestsUserPoints(treeNodeIds)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: UsosAuthExpiredException) {
                        throw e
                    } catch (e: UsosScopeMissingException) {
                        throw e
                    } catch (e: UsosNetworkException) {
                        throw e
                    } catch (e: UsosApiException) {
                        if (treeTaskIds.isNotEmpty() && treeTaskIds.size != treeNodeIds.size) {
                            try {
                                apiClient.getCrstestsUserPoints(treeTaskIds)
                            } catch (e2: CancellationException) {
                                throw e2
                            } catch (e2: UsosAuthExpiredException) {
                                throw e2
                            } catch (e2: UsosScopeMissingException) {
                                throw e2
                            } catch (e2: UsosNetworkException) {
                                throw e2
                            } catch (e2: UsosApiException) {
                                failedPointsRoots += rootId
                                warnings += "Nie udało się pobrać punktów ($rootId): ${e2.message ?: "błąd API"}"
                                emptyList()
                            }
                        } else {
                            failedPointsRoots += rootId
                            warnings += "Nie udało się pobrać punktów ($rootId): ${e.message ?: "błąd API"}"
                            emptyList()
                        }
                    }
                    for (point in fetchedPoints) {
                        val id = point.resolvedNodeId() ?: continue
                        pointsByNodeId[id] = point
                    }
                }

                if (treeGradeIds.isNotEmpty()) {
                    val fetchedGrades = try {
                        apiClient.getCrstestsUserGrades(treeGradeIds)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: UsosAuthExpiredException) {
                        throw e
                    } catch (e: UsosScopeMissingException) {
                        throw e
                    } catch (e: UsosNetworkException) {
                        throw e
                    } catch (e: UsosApiException) {
                        failedGradesRoots += rootId
                        warnings += "Nie udało się pobrać ocen cząstkowych ($rootId): ${e.message ?: "błąd API"}"
                        emptyList()
                    }
                    for (grade in fetchedGrades) {
                        val id = grade.resolvedNodeId() ?: continue
                        gradesByNodeId[id] = grade
                    }
                }
            }

            // `subnodes_deep` only permits primary fields, so enrich task nodes missing `maxPoints`
            // with top-level `node2` detail queries (best-effort, capped to keep sync fast).
            var detailFetches = 0
            for (item in pendingNodes) {
                if (detailFetches >= MAX_CRSTESTS_DETAIL_FETCHES) break
                val nodeId = item.dto.resolvedId() ?: continue
                val nodeType = item.dto.type.trim().lowercase()
                if (nodeType == "task" && item.dto.resolvedMaxPoints() == null && !detailsByNodeId.containsKey(nodeId)) {
                    detailFetches++
                    try {
                        detailsByNodeId[nodeId] = apiClient.getCrstestsNodeDetails(nodeId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: UsosAuthExpiredException) {
                        throw e
                    } catch (e: UsosScopeMissingException) {
                        throw e
                    } catch (_: UsosApiException) {
                        // Optional metadata; keep node without maxPoints on error
                    }
                }
            }

            val domainNodes = pendingNodes.mapNotNull { item ->
                val nodeId = item.dto.resolvedId() ?: return@mapNotNull null
                val point = pointsByNodeId[nodeId]
                val grade = gradesByNodeId[nodeId]
                val detail = detailsByNodeId[nodeId]
                val nodeType = item.dto.type.trim().lowercase().ifEmpty {
                    if (nodeId == item.rootId) "root" else "task"
                }
                val nodeName = item.dto.name?.localized()
                    ?: if (nodeId == item.rootId) item.courseName else "Element"

                val prev = existingById[nodeId]
                val pointsFailed = item.rootId in failedPointsRoots
                val gradesFailed = item.rootId in failedGradesRoots
                val isGradeNode = nodeType == "grade"

                UsosTestNode(
                    id = nodeId,
                    rootId = item.rootId,
                    termId = item.termId,
                    termName = item.termName,
                    courseId = item.courseId,
                    courseName = item.courseName,
                    parentId = if (nodeId == item.rootId) null else item.parentId,
                    nodeOrder = item.dto.order,
                    name = nodeName,
                    nodeType = nodeType,
                    points = if (pointsFailed) prev?.points else point?.points,
                    maxPoints = item.dto.resolvedMaxPoints() ?: detail?.resolvedMaxPoints() ?: prev?.maxPoints,
                    gradeSymbol = grade?.resolvedGradeSymbol()
                        ?: (if (gradesFailed && isGradeNode) prev?.gradeSymbol else null)
                        ?: point?.resolvedGradeSymbol()
                        ?: (if (pointsFailed && !isGradeNode) prev?.gradeSymbol else null)
                        ?: item.dto.resolvedGradeSymbol()
                        ?: detail?.resolvedGradeSymbol(),
                    comment = point?.comment?.trim()?.takeIf { it.isNotEmpty() }
                        ?: grade?.comment?.trim()?.takeIf { it.isNotEmpty() }
                        ?: (if (pointsFailed || (gradesFailed && isGradeNode)) prev?.comment else null),
                    lastChanged = point?.lastChanged?.trim()?.takeIf { it.isNotEmpty() }
                        ?: grade?.lastChanged?.trim()?.takeIf { it.isNotEmpty() }
                        ?: (if (pointsFailed || (gradesFailed && isGradeNode)) prev?.lastChanged else null),
                    fetchedAtEpochMs = nowMs,
                )
            }

            database.transaction {
                if (onlyRootIds == null) {
                    testQueries.deleteAllTestNodes()
                } else {
                    for (rootId in pendingNodes.map { it.rootId }.distinct()) {
                        testQueries.deleteTestNodesByRoot(rootId)
                    }
                }
                for (node in domainNodes) {
                    testQueries.upsertTestNode(
                        id = node.id,
                        root_id = node.rootId,
                        term_id = node.termId,
                        term_name = node.termName,
                        course_id = node.courseId,
                        course_name = node.courseName,
                        parent_id = node.parentId,
                        node_order = node.nodeOrder.toLong(),
                        name = node.name,
                        node_type = node.nodeType,
                        points = node.points,
                        max_points = node.maxPoints,
                        grade_symbol = node.gradeSymbol,
                        comment = node.comment,
                        last_changed = node.lastChanged,
                        fetched_at = node.fetchedAtEpochMs,
                    )
                }
            }

            val syncResult = if (warnings.isEmpty()) {
                SyncResult.Success(
                    syncedAtEpochMs = nowMs,
                    itemsUpdated = domainNodes.size,
                )
            } else {
                SyncResult.Partial(
                    syncedAtEpochMs = nowMs,
                    itemsUpdated = domainNodes.size,
                    warnings = warnings,
                )
            }
            UsosTestsSyncResult(
                syncResult = syncResult,
                totalNodesCount = domainNodes.size,
                missingScope = false,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsosScopeMissingException) {
            UsosTestsSyncResult(
                syncResult = SyncResult.AuthRequired(
                    provider = "usos_crstests",
                    reason = "Wymagane uprawnienie Sprawdziany USOS",
                ),
                totalNodesCount = 0,
                missingScope = true,
            )
        } catch (e: UsosAuthExpiredException) {
            UsosTestsSyncResult(
                syncResult = SyncResult.AuthRequired(
                    provider = "usos",
                    reason = e.message ?: "Sesja USOS wygasła.",
                ),
                totalNodesCount = 0,
                missingScope = false,
            )
        } catch (e: UsosApiException) {
            UsosTestsSyncResult(
                syncResult = SyncResult.Error(
                    message = e.message ?: "Błąd synchronizacji sprawdzianów USOS.",
                    isNetworkOrServerError = e is UsosNetworkException || (e.statusCode != null && e.statusCode >= 500),
                ),
                totalNodesCount = 0,
                missingScope = false,
            )
        }
    }

    /**
     * Cheap crstests change detection for the hourly light check.
     *
     * USOS has no call returning all points and grades without `node_ids` (and every `node_ids` list must
     * belong to one test tree), so per stored root of the two newest terms this makes 1 `user_points`
     * call plus 1 `user_grades` call (only when the root has grade nodes). Only roots whose values
     * differ from the database are re-fetched in full. With [discoverNewRoots] one extra
     * `participant` call finds tests that appeared since the last full sync (done at most every 3 h).
     */
    suspend fun lightCheckCrstests(discoverNewRoots: Boolean): UsosTestsSyncResult {
        if (!oauthClient.isLoggedIn()) {
            return UsosTestsSyncResult(
                syncResult = SyncResult.AuthRequired("usos", "Zaloguj się do USOS, aby pobrać sprawdziany."),
                totalNodesCount = 0,
                missingScope = false,
            )
        }
        return try {
            val nowMs = clockMillis()
            if (discoverNewRoots) {
                val participant = apiClient.getCrstestsParticipant()
                val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(timeZone).date
                val remoteRoots = selectTermIdsForCrstests(participant, today)
                    .flatMap { termId -> participant.tests[termId].orEmpty() }
                    .mapNotNull { it.resolvedRootId() }
                    .toSet()
                val newRoots = remoteRoots - getAllTestNodes().map { it.rootId }.toSet()
                if (newRoots.isNotEmpty()) {
                    val newResult = syncCrstests(onlyRootIds = newRoots, participantOverride = participant)
                    if (newResult.syncResult !is SyncResult.Success) return newResult
                }
            }

            val stored = getAllTestNodes()
            val recentTerms = stored.map { it.termId }
                .distinct()
                .sortedWith(TERM_ID_DESCENDING_COMPARATOR)
                .take(LIGHT_CHECK_CRSTESTS_TERMS)
            val byRoot = stored.filter { it.termId in recentTerms }.groupBy { it.rootId }
            val points = linkedMapOf<String, UsosTestPointDto>()
            val grades = linkedMapOf<String, UsosTestPointDto>()
            val queried = linkedSetOf<String>()
            for ((rootId, items) in byRoot) {
                val ids = items.map { it.id }.distinct()
                try {
                    for (p in apiClient.getCrstestsUserPoints(ids)) p.resolvedNodeId()?.let { points[it] = p }
                    if (items.any { it.nodeType.trim().equals("grade", ignoreCase = true) }) {
                        val gradeIds = items.filter { it.nodeType.trim().equals("grade", ignoreCase = true) }.map { it.id }
                        for (g in apiClient.getCrstestsUserGrades(gradeIds)) g.resolvedNodeId()?.let { grades[it] = g }
                    }
                    queried += rootId
                } catch (e: CancellationException) {
                    throw e
                } catch (e: UsosAuthExpiredException) {
                    throw e
                } catch (e: UsosScopeMissingException) {
                    throw e
                } catch (e: UsosNetworkException) {
                    throw e
                } catch (_: UsosApiException) {
                    // Skip this root; the next light check or a full sync will retry.
                }
            }
            val changed = CrstestsChangeDetector.changedRootIds(stored, points, grades, queried)
            if (changed.isNotEmpty()) {
                val refreshed = syncCrstests(onlyRootIds = changed)
                if (refreshed.syncResult !is SyncResult.Success) return refreshed
            }
            val total = getAllTestNodes().size
            UsosTestsSyncResult(
                syncResult = SyncResult.Success(syncedAtEpochMs = nowMs, itemsUpdated = changed.size),
                totalNodesCount = total,
                missingScope = false,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsosScopeMissingException) {
            UsosTestsSyncResult(
                syncResult = SyncResult.AuthRequired("usos_crstests", "Wymagane uprawnienie Sprawdziany USOS"),
                totalNodesCount = 0,
                missingScope = true,
            )
        } catch (e: UsosAuthExpiredException) {
            UsosTestsSyncResult(
                syncResult = SyncResult.AuthRequired("usos", e.message ?: "Sesja USOS wygasła."),
                totalNodesCount = 0,
                missingScope = false,
            )
        } catch (e: UsosApiException) {
            UsosTestsSyncResult(
                syncResult = SyncResult.Error(
                    message = e.message ?: "Błąd sprawdzania sprawdzianów USOS.",
                    isNetworkOrServerError = e is UsosNetworkException || (e.statusCode != null && e.statusCode >= 500),
                ),
                totalNodesCount = 0,
                missingScope = false,
            )
        }
    }

    private fun selectTermIdsForCrstests(
        participant: UsosCrstestsParticipantResponseDto,
        today: LocalDate,
    ): List<String> {
        val termIdsWithTests = participant.tests
            .filterValues { it.isNotEmpty() }
            .keys
            .toList()
        if (termIdsWithTests.isEmpty()) return emptyList()

        val nonFuture = termIdsWithTests.filter { termId ->
            val startRaw = participant.terms[termId]?.startDate?.trim()?.takeIf { it.isNotEmpty() }
            val parsedStart = startRaw?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            parsedStart == null || parsedStart <= today
        }
        val pool = nonFuture.ifEmpty { termIdsWithTests }
        return pool
            .sortedWith(
                compareByDescending<String> { participant.terms[it]?.orderKey ?: 0.0 }
                    .thenByDescending { participant.terms[it]?.startDate.orEmpty() }
                    .thenWith(TERM_ID_DESCENDING_COMPARATOR),
            )
            .take(MAX_CRSTESTS_TERMS)
    }

    private fun flattenCrstestsTree(
        rootNode: UsosCrstestsNodeDto,
        rootId: String,
    ): List<Pair<UsosCrstestsNodeDto, String?>> {
        val result = mutableListOf<Pair<UsosCrstestsNodeDto, String?>>()
        val visited = HashSet<String>()

        fun visit(node: UsosCrstestsNodeDto, fallbackParentId: String?) {
            val id = node.resolvedId() ?: return
            if (!visited.add(id)) return
            val parent = if (id == rootId) null else (node.resolvedParentId() ?: fallbackParentId)
            result.add(node to parent)
            for (child in node.subnodesDeep) {
                visit(child, id)
            }
        }

        visit(rootNode, null)
        return result
    }

    // ---------------------------------------------------------------------
    // Search & Export helpers for UI
    // ---------------------------------------------------------------------

    suspend fun searchTeachers(query: String): Result<List<UsosTeacherSearchItem>> =
        runCatchingNonCancellable { apiClient.searchTeachers(query) }

    suspend fun getBuildings(): Result<List<UsosBuildingDto>> =
        runCatchingNonCancellable { apiClient.getBuildingIndex() }

    suspend fun getBuildingRooms(buildingId: String): Result<UsosBuildingDto> =
        runCatchingNonCancellable { apiClient.getBuildingWithRooms(buildingId) }

    fun exportPlanToIcs(planId: String): Pair<String, String>? {
        val plan = planQueries.selectPlanById(planId).executeAsOneOrNull()?.toDomain() ?: return null
        val lessons = getLessonsForPlan(planId)
        val safeName = plan.name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "plan" }
        val filename = "polslhub_${safeName}.ics"
        val ics = IcsExporter.export(plan, lessons, clockMillis())
        return filename to ics
    }

    // ---------------------------------------------------------------------
    // Offline query helpers
    // ---------------------------------------------------------------------

    fun getAllPlans(): List<Plan> =
        planQueries.selectAllPlans().executeAsList().map { it.toDomain() }

    fun observeAllPlans(): Flow<List<Plan>> =
        planQueries.selectAllPlans().observeList(queryContext) { it.toDomain() }

    fun getActivePlan(): Plan? =
        planQueries.selectActivePlan().executeAsOneOrNull()?.toDomain()

    fun observeActivePlan(): Flow<Plan?> =
        planQueries.selectActivePlan().observeOneOrNull(queryContext) { it.toDomain() }

    fun getLessonsForPlan(planId: String): List<Lesson> =
        planQueries.selectLessonsByPlan(planId).executeAsList().map { it.toDomain() }

    fun getLessonsInRange(planId: String, startEpochMs: Long, endEpochMs: Long): List<Lesson> =
        planQueries.selectLessonsByPlanInRange(
            plan_id = planId,
            end_epoch_ms = startEpochMs,
            start_epoch_ms = endEpochMs,
        ).executeAsList().map { it.toDomain() }

    fun observeLessonsInRange(
        planId: String,
        startEpochMs: Long,
        endEpochMs: Long,
    ): Flow<List<Lesson>> =
        planQueries.selectLessonsByPlanInRange(
            plan_id = planId,
            end_epoch_ms = startEpochMs,
            start_epoch_ms = endEpochMs,
        ).observeList(queryContext) { it.toDomain() }

    fun getLessonsForDay(planId: String, date: LocalDate): List<Lesson> {
        val (dayStart, dayEnd) = dayBoundsEpochMs(date)
        return getLessonsInRange(planId, dayStart, dayEnd)
    }

    fun getAllChanges(): List<PlanChange> =
        planQueries.selectAllChanges().executeAsList().map { it.toDomain() }

    fun getChangesByPlan(planId: String): List<PlanChange> =
        planQueries.selectChangesByPlan(planId).executeAsList().map { it.toDomain() }

    fun observeAllChanges(): Flow<List<PlanChange>> =
        planQueries.selectAllChanges().observeList(queryContext) { it.toDomain() }

    fun getUnseenChangesCount(): Long =
        planQueries.selectUnseenChangesCount().executeAsOne()

    fun observeUnseenChangesCount(): Flow<Long> =
        planQueries.selectUnseenChangesCount().observeOne(queryContext)

    fun markAllChangesSeen() {
        planQueries.markAllChangesSeen()
    }

    fun markChangeSeen(changeId: Long) {
        planQueries.markChangeSeen(changeId)
    }

    fun getAllGrades(): List<UsosGrade> =
        gradeQueries.selectAllUsosGrades().executeAsList().map { it.toDomain() }

    fun observeAllGrades(): Flow<List<UsosGrade>> =
        gradeQueries.selectAllUsosGrades().observeList(queryContext) { it.toDomain() }

    fun getGradesByTerm(termId: String): List<UsosGrade> =
        gradeQueries.selectUsosGradesByTerm(termId).executeAsList().map { it.toDomain() }

    fun getNewGradesCount(): Long =
        gradeQueries.selectNewUsosGradesCount().executeAsOne()

    fun observeNewGradesCount(): Flow<Long> =
        gradeQueries.selectNewUsosGradesCount().observeOne(queryContext)

    fun markAllGradesSeen() {
        gradeQueries.markAllUsosGradesSeen()
    }

    fun getAllTestNodes(): List<UsosTestNode> =
        testQueries.selectAllTestNodes().executeAsList().map { it.toDomain() }

    fun observeAllTestNodes(): Flow<List<UsosTestNode>> =
        testQueries.selectAllTestNodes().observeList(queryContext) { it.toDomain() }

    private fun <T : Any, R> Query<T>.observeList(
        context: CoroutineContext,
        mapper: (T) -> R,
    ): Flow<List<R>> = asFlow().map { query ->
        withContext(context) { query.executeAsList().map(mapper) }
    }

    private fun <T : Any, R> Query<T>.observeOneOrNull(
        context: CoroutineContext,
        mapper: (T) -> R,
    ): Flow<R?> = asFlow().map { query ->
        withContext(context) { query.executeAsOneOrNull()?.let(mapper) }
    }

    private fun <T : Any> Query<T>.observeOne(
        context: CoroutineContext,
    ): Flow<T> = asFlow().map { query ->
        withContext(context) { query.executeAsOne() }
    }

    private fun dayBoundsEpochMs(date: LocalDate): Pair<Long, Long> {
        val start = date.atTime(LocalTime(0, 0, 0)).toInstant(timeZone).toEpochMilliseconds()
        val end = date.plus(1, DateTimeUnit.DAY).atTime(LocalTime(0, 0, 0)).toInstant(timeZone).toEpochMilliseconds()
        return start to end
    }

    private inline fun <T> runCatchingNonCancellable(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    companion object {
        const val DEFAULT_ME_PLAN_ID = "me"
        const val DEFAULT_ME_PLAN_NAME = "Mój plan"
        private const val DEFAULT_SYNC_WEEKS = 20
        private const val MAX_SEMESTER_DAYS = 240
        internal const val MAX_GRADE_TERMS = 12
        internal const val MAX_CRSTESTS_TERMS = 6
        internal const val LIGHT_CHECK_CRSTESTS_TERMS = 2
        internal const val MAX_CRSTESTS_DETAIL_FETCHES = 40

        private val TERM_ID_PATTERN = Regex("""^(\d{4})(?:/\d{2,4})?[-_ ]?([A-Za-z0-9]+)?$""")

        private fun termChronoRank(termId: String): Pair<Int, Int> {
            val match = TERM_ID_PATTERN.matchEntire(termId.trim()) ?: return 0 to 0
            val year = match.groupValues[1].toIntOrNull() ?: return 0 to 0
            val season = when (match.groupValues[2].uppercase()) {
                "Z", "SZ", "ZIM", "ZIMOWY", "1" -> 1
                "L", "SL", "LET", "LETNI", "2" -> 2
                "R", "S", "ROK", "3" -> 3
                else -> 0
            }
            return year to season
        }

        // Within an academic year winter (Z) comes before summer (L), which differs from lexicographic order.
        internal val TERM_ID_DESCENDING_COMPARATOR: Comparator<String> = Comparator { a, b ->
            val (yearA, seasonA) = termChronoRank(a)
            val (yearB, seasonB) = termChronoRank(b)
            when {
                yearA != yearB -> yearB.compareTo(yearA)
                seasonA != seasonB -> seasonB.compareTo(seasonA)
                else -> b.compareTo(a)
            }
        }
    }
}

private fun DbPlan.toDomain(): Plan = Plan(
    id = id,
    name = name,
    kind = PlanKind.fromDb(kind),
    source = source,
    isActive = is_active != 0L,
    lastSyncedAtEpochMs = last_synced_at,
)

private fun DbLesson.toDomain(): Lesson = Lesson(
    id = id,
    planId = plan_id,
    courseId = course_id,
    courseName = course_name,
    classType = class_type,
    groupNo = group_no?.toInt(),
    startEpochMs = start_epoch_ms,
    endEpochMs = end_epoch_ms,
    room = room,
    building = building,
    lecturers = lecturers,
    unitId = unit_id,
    fetchedAtEpochMs = fetched_at,
)

private fun DbPlanChange.toDomain(): PlanChange = PlanChange(
    id = id,
    planId = plan_id,
    kind = ChangeKind.fromDb(kind),
    summary = summary,
    beforeJson = before_json,
    afterJson = after_json,
    detectedAtEpochMs = detected_at,
    seen = seen != 0L,
)

private fun DbUsosGrade.toDomain(): UsosGrade = UsosGrade(
    id = id,
    termId = term_id,
    termName = term_name,
    courseId = course_id,
    courseName = course_name,
    examSessionNumber = exam_session_number?.toInt(),
    valueSymbol = value_symbol,
    valueDescription = value_description,
    passes = passes?.let { it != 0L },
    comment = comment,
    dateModified = date_modified,
    isNew = is_new != 0L,
    fetchedAtEpochMs = fetched_at,
    ects = ects,
)

private fun DbUsosTestNode.toDomain(): UsosTestNode = UsosTestNode(
    id = id,
    rootId = root_id,
    termId = term_id,
    termName = term_name,
    courseId = course_id,
    courseName = course_name,
    parentId = parent_id,
    nodeOrder = node_order.toInt(),
    name = name,
    nodeType = node_type,
    points = points,
    maxPoints = max_points,
    gradeSymbol = grade_symbol,
    comment = comment,
    lastChanged = last_changed,
    fetchedAtEpochMs = fetched_at,
)
