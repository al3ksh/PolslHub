package pl.polslhub.usos

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.Lesson
import pl.polslhub.model.PlanChange
import kotlin.math.abs

/**
 * Computes stable lesson IDs and semantic diffs ([ChangeKind.ROOM], [ChangeKind.MOVED],
 * [ChangeKind.ADDED], [ChangeKind.REMOVED]) between previous and newly fetched timetables.
 */
object TimetableDiffEngine {

    private val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /**
     * Generates a deterministic lesson primary key from stable slot attributes:
     * `planId + (courseId or courseName) + classType + startEpochMs + groupNo`.
     */
    fun lessonId(
        planId: String,
        courseId: String?,
        courseName: String,
        classType: String?,
        startEpochMs: Long,
        groupNo: Int?,
    ): String {
        val courseKey = courseId?.trim()?.takeIf { it.isNotEmpty() } ?: courseName.trim()
        val rawKey = "$planId|$courseKey|${classType?.trim().orEmpty()}|$startEpochMs|${groupNo ?: -1}"
        val digest = OAuth1Signer.sha1Hex(rawKey)
        return "${planId}_${digest.take(16)}"
    }

    /**
     * Compares [oldLessons] vs [newLessons] for [planId] and emits [PlanChange] entries
     * with Polish human-readable summaries and serialized `beforeJson`/`afterJson` snapshots.
     */
    fun diff(
        planId: String,
        oldLessons: List<Lesson>,
        newLessons: List<Lesson>,
        detectedAtEpochMs: Long,
        timeZone: TimeZone = UsosApiClient.WARSAW_TIME_ZONE,
    ): List<PlanChange> {
        val changes = mutableListOf<PlanChange>()
        val matchedOldIndices = HashSet<Int>()
        val matchedNewIndices = HashSet<Int>()

        // Pass 1: exact slot match (by id first, then by exact slot tuple)
        val newById = HashMap<String, MutableList<Int>>(newLessons.size)
        newLessons.forEachIndexed { idx, lesson ->
            newById.getOrPut(lesson.id) { mutableListOf() }.add(idx)
        }

        oldLessons.forEachIndexed { oldIdx, old ->
            val candidateQueue = newById[old.id]
            val newIdx = candidateQueue?.firstOrNull { it !in matchedNewIndices }
            if (newIdx != null) {
                matchedOldIndices.add(oldIdx)
                matchedNewIndices.add(newIdx)
                compareMatchedPair(old, newLessons[newIdx], planId, detectedAtEpochMs, timeZone, changes)
            }
        }

        // Fallback exact-slot match for callers that assigned differing synthetic IDs
        val newBySlot = HashMap<SlotKey, MutableList<Int>>()
        newLessons.forEachIndexed { idx, lesson ->
            if (idx !in matchedNewIndices) {
                newBySlot.getOrPut(slotKey(lesson)) { mutableListOf() }.add(idx)
            }
        }
        oldLessons.forEachIndexed { oldIdx, old ->
            if (oldIdx in matchedOldIndices) return@forEachIndexed
            val newIdx = newBySlot[slotKey(old)]?.firstOrNull { it !in matchedNewIndices }
            if (newIdx != null) {
                matchedOldIndices.add(oldIdx)
                matchedNewIndices.add(newIdx)
                compareMatchedPair(old, newLessons[newIdx], planId, detectedAtEpochMs, timeZone, changes)
            }
        }

        // Pass 2: moved lessons (same course/type/group or unit/group within the same ISO week)
        val oldBuckets = HashMap<Pair<MoveIdentity, LocalDate>, MutableList<Int>>()
        val newBuckets = HashMap<Pair<MoveIdentity, LocalDate>, MutableList<Int>>()

        oldLessons.forEachIndexed { idx, lesson ->
            if (idx !in matchedOldIndices) {
                val key = moveIdentity(lesson) to isoWeekMonday(lesson.startEpochMs, timeZone)
                oldBuckets.getOrPut(key) { mutableListOf() }.add(idx)
            }
        }
        newLessons.forEachIndexed { idx, lesson ->
            if (idx !in matchedNewIndices) {
                val key = moveIdentity(lesson) to isoWeekMonday(lesson.startEpochMs, timeZone)
                newBuckets.getOrPut(key) { mutableListOf() }.add(idx)
            }
        }

        for ((bucketKey, oldIdxList) in oldBuckets) {
            val newIdxList = newBuckets[bucketKey] ?: continue
            val candidatePairs = ArrayList<Triple<Long, Int, Int>>()
            for (oIdx in oldIdxList) {
                for (nIdx in newIdxList) {
                    val delta = abs(oldLessons[oIdx].startEpochMs - newLessons[nIdx].startEpochMs)
                    candidatePairs.add(Triple(delta, oIdx, nIdx))
                }
            }
            candidatePairs.sortBy { it.first }
            for ((_, oIdx, nIdx) in candidatePairs) {
                if (oIdx in matchedOldIndices || nIdx in matchedNewIndices) continue
                matchedOldIndices.add(oIdx)
                matchedNewIndices.add(nIdx)
                val old = oldLessons[oIdx]
                val new = newLessons[nIdx]
                changes.add(
                    PlanChange(
                        id = 0L,
                        planId = planId,
                        kind = ChangeKind.MOVED,
                        summary = "Przeniesiono: ${new.courseName} (${formatDateTime(old.startEpochMs, timeZone)} → ${formatDateTime(new.startEpochMs, timeZone)})",
                        beforeJson = json.encodeToString(old),
                        afterJson = json.encodeToString(new),
                        detectedAtEpochMs = detectedAtEpochMs,
                        seen = false,
                    ),
                )
            }
        }

        // Pass 3: genuinely added or removed lessons
        newLessons.forEachIndexed { idx, new ->
            if (idx !in matchedNewIndices) {
                changes.add(
                    PlanChange(
                        id = 0L,
                        planId = planId,
                        kind = ChangeKind.ADDED,
                        summary = "Dodano: ${new.courseName} (${formatDateTime(new.startEpochMs, timeZone)})",
                        beforeJson = null,
                        afterJson = json.encodeToString(new),
                        detectedAtEpochMs = detectedAtEpochMs,
                        seen = false,
                    ),
                )
            }
        }

        oldLessons.forEachIndexed { idx, old ->
            if (idx !in matchedOldIndices) {
                changes.add(
                    PlanChange(
                        id = 0L,
                        planId = planId,
                        kind = ChangeKind.REMOVED,
                        summary = "Odwołano: ${old.courseName} (${formatDateTime(old.startEpochMs, timeZone)})",
                        beforeJson = json.encodeToString(old),
                        afterJson = null,
                        detectedAtEpochMs = detectedAtEpochMs,
                        seen = false,
                    ),
                )
            }
        }

        return changes
    }

    private fun compareMatchedPair(
        old: Lesson,
        new: Lesson,
        planId: String,
        detectedAtEpochMs: Long,
        timeZone: TimeZone,
        out: MutableList<PlanChange>,
    ) {
        if (old.startEpochMs != new.startEpochMs || old.endEpochMs != new.endEpochMs) {
            out.add(
                PlanChange(
                    id = 0L,
                    planId = planId,
                    kind = ChangeKind.MOVED,
                    summary = "Przeniesiono: ${new.courseName} (${formatDateTime(old.startEpochMs, timeZone)} → ${formatDateTime(new.startEpochMs, timeZone)})",
                    beforeJson = json.encodeToString(old),
                    afterJson = json.encodeToString(new),
                    detectedAtEpochMs = detectedAtEpochMs,
                    seen = false,
                ),
            )
            return
        }

        val oldRoom = old.room?.trim()?.takeIf { it.isNotEmpty() }
        val newRoom = new.room?.trim()?.takeIf { it.isNotEmpty() }
        val oldBuilding = old.building?.trim()?.takeIf { it.isNotEmpty() }
        val newBuilding = new.building?.trim()?.takeIf { it.isNotEmpty() }

        if (oldRoom != newRoom || oldBuilding != newBuilding) {
            val fromLabel = formatLocationDiffSide(oldRoom, oldBuilding, includeBuilding = oldBuilding != newBuilding || oldRoom == null)
            val toLabel = formatLocationDiffSide(newRoom, newBuilding, includeBuilding = oldBuilding != newBuilding || newRoom == null)
            val timeStr = formatTime(new.startEpochMs, timeZone)
            out.add(
                PlanChange(
                    id = 0L,
                    planId = planId,
                    kind = ChangeKind.ROOM,
                    summary = "Zmiana sali: ${new.courseName} ($timeStr) $fromLabel → $toLabel",
                    beforeJson = json.encodeToString(old),
                    afterJson = json.encodeToString(new),
                    detectedAtEpochMs = detectedAtEpochMs,
                    seen = false,
                ),
            )
        }
    }

    private fun formatLocationDiffSide(
        room: String?,
        building: String?,
        includeBuilding: Boolean,
    ): String = when {
        room != null && includeBuilding && building != null -> "$room ($building)"
        room != null -> room
        building != null -> building
        else -> "brak sali"
    }

    private data class SlotKey(
        val courseKey: String,
        val classType: String,
        val groupNo: Int?,
        val startEpochMs: Long,
    )

    private data class MoveIdentity(
        val courseOrUnitKey: String,
        val classType: String,
        val groupNo: Int?,
    )

    private fun slotKey(lesson: Lesson): SlotKey = SlotKey(
        courseKey = lesson.courseId?.trim()?.takeIf { it.isNotEmpty() } ?: lesson.courseName.trim(),
        classType = lesson.classType?.trim().orEmpty(),
        groupNo = lesson.groupNo,
        startEpochMs = lesson.startEpochMs,
    )

    private fun moveIdentity(lesson: Lesson): MoveIdentity = MoveIdentity(
        courseOrUnitKey = lesson.unitId?.trim()?.takeIf { it.isNotEmpty() }
            ?: lesson.courseId?.trim()?.takeIf { it.isNotEmpty() }
            ?: lesson.courseName.trim(),
        classType = lesson.classType?.trim().orEmpty(),
        groupNo = lesson.groupNo,
    )

    private fun isoWeekMonday(epochMs: Long, timeZone: TimeZone): LocalDate {
        val date = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone).date
        return date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
    }

    private fun formatTime(epochMs: Long, timeZone: TimeZone): String {
        val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone)
        return "${pad2(ldt.hour)}:${pad2(ldt.minute)}"
    }

    private fun formatDateTime(epochMs: Long, timeZone: TimeZone): String {
        val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone)
        return "${pad2(ldt.dayOfMonth)}.${pad2(ldt.monthNumber)} ${pad2(ldt.hour)}:${pad2(ldt.minute)}"
    }

    private fun pad2(v: Int): String = v.toString().padStart(2, '0')
}
