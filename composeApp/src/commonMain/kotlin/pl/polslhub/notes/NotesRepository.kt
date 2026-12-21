package pl.polslhub.notes

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.db.Student_note as DbStudentNote
import pl.polslhub.model.StudentNote
import pl.polslhub.model.SyncResult
import pl.polslhub.platform.SecretStore
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

/**
 * Offline-first repository for student notes stored in SQLDelight (`student_note`)
 * with optional self-hosted REST JSON or WebDAV synchronization.
 */
class NotesRepository(
    private val database: PolslHubDatabase,
    private val secretStore: SecretStore,
    private val syncClient: NotesSyncClient,
    private val clockMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val queryContext: CoroutineContext = Dispatchers.IO,
) {
    private val noteQueries get() = database.noteQueries
    private val settingQueries get() = database.settingQueries

    // ---------------------------------------------------------------------
    // Offline CRUD
    // ---------------------------------------------------------------------

    fun observeActiveNotes(): Flow<List<StudentNote>> =
        noteQueries.selectActiveNotes().observeList(queryContext) { it.toDomain() }

    fun observeNotesForLesson(lessonId: String): Flow<List<StudentNote>> =
        noteQueries.selectNotesByLesson(lessonId).observeList(queryContext) { it.toDomain() }

    fun observeNotesForCourse(courseId: String): Flow<List<StudentNote>> =
        noteQueries.selectNotesByCourse(courseId).observeList(queryContext) { it.toDomain() }

    fun getActiveNotes(): List<StudentNote> =
        noteQueries.selectActiveNotes().executeAsList().map { it.toDomain() }

    fun getNoteById(id: String): StudentNote? =
        noteQueries.selectNoteById(id).executeAsOneOrNull()?.toDomain()

    fun saveNote(
        id: String? = null,
        title: String,
        body: String,
        lessonId: String? = null,
        courseId: String? = null,
        courseName: String? = null,
        pinned: Boolean = false,
    ): StudentNote {
        val nowMs = clockMillis()
        val noteId = id?.trim()?.takeIf { it.isNotEmpty() } ?: generateNoteId(nowMs)
        val cleanTitle = title.trim()
        val cleanLessonId = lessonId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCourseId = courseId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCourseName = courseName?.trim()?.takeIf { it.isNotEmpty() }

        noteQueries.upsertNote(
            id = noteId,
            title = cleanTitle,
            body = body,
            lesson_id = cleanLessonId,
            course_id = cleanCourseId,
            course_name = cleanCourseName,
            pinned = if (pinned) 1L else 0L,
            updated_at = nowMs,
            deleted = 0L,
            synced_at = null,
        )

        return StudentNote(
            id = noteId,
            title = cleanTitle,
            body = body,
            lessonId = cleanLessonId,
            courseId = cleanCourseId,
            courseName = cleanCourseName,
            pinned = pinned,
            updatedAtEpochMs = nowMs,
            deleted = false,
            syncedAtEpochMs = null,
        )
    }

    fun togglePin(id: String): StudentNote? {
        val existing = noteQueries.selectNoteById(id).executeAsOneOrNull()?.toDomain() ?: return null
        if (existing.deleted) return null
        val nowMs = clockMillis()
        val updated = existing.copy(
            pinned = !existing.pinned,
            updatedAtEpochMs = nowMs,
            syncedAtEpochMs = null,
        )
        noteQueries.upsertNote(
            id = updated.id,
            title = updated.title,
            body = updated.body,
            lesson_id = updated.lessonId,
            course_id = updated.courseId,
            course_name = updated.courseName,
            pinned = if (updated.pinned) 1L else 0L,
            updated_at = updated.updatedAtEpochMs,
            deleted = 0L,
            synced_at = null,
        )
        return updated
    }

    fun deleteNote(id: String) {
        noteQueries.softDeleteNote(
            updated_at = clockMillis(),
            id = id,
        )
    }

    // ---------------------------------------------------------------------
    // Sync Configuration & Server Sync
    // ---------------------------------------------------------------------

    suspend fun getSyncConfig(): NotesSyncConfig {
        val mode = NotesSyncMode.fromDb(
            runCatching {
                settingQueries.selectSetting(NotesSyncConstants.KEY_SYNC_MODE).executeAsOneOrNull()
            }.getOrNull(),
        )
        val url = runCatching {
            settingQueries.selectSetting(NotesSyncConstants.KEY_SYNC_URL).executeAsOneOrNull()
        }.getOrNull().orEmpty()
        val hasToken = !secretStore.get(NotesSyncConstants.KEY_SYNC_TOKEN).isNullOrBlank()
        return NotesSyncConfig(
            mode = mode,
            endpointUrl = url,
            hasToken = hasToken,
        )
    }

    suspend fun saveSyncConfig(
        mode: NotesSyncMode,
        url: String,
        token: String? = null,
    ) {
        val trimmedUrl = url.trim()
        val normalizedUrl = if (mode == NotesSyncMode.DISABLED && trimmedUrl.isEmpty()) {
            ""
        } else {
            validateNotesEndpointUrl(trimmedUrl)
        }

        database.transaction {
            settingQueries.upsertSetting(NotesSyncConstants.KEY_SYNC_MODE, mode.dbValue)
            settingQueries.upsertSetting(NotesSyncConstants.KEY_SYNC_URL, normalizedUrl)
        }

        if (token != null) {
            val cleanToken = token.trim()
            if (cleanToken.isEmpty()) {
                secretStore.delete(NotesSyncConstants.KEY_SYNC_TOKEN)
            } else {
                secretStore.put(NotesSyncConstants.KEY_SYNC_TOKEN, cleanToken)
            }
        }
    }

    suspend fun clearSyncToken() {
        secretStore.delete(NotesSyncConstants.KEY_SYNC_TOKEN)
    }

    suspend fun syncWithServer(): SyncResult {
        val config = getSyncConfig()
        if (config.mode == NotesSyncMode.DISABLED) {
            return SyncResult.Success(
                syncedAtEpochMs = clockMillis(),
                itemsUpdated = 0,
                message = "Synchronizacja notatek jest wyłączona (tryb lokalny).",
            )
        }

        val validatedUrl = try {
            validateNotesEndpointUrl(config.endpointUrl)
        } catch (e: IllegalArgumentException) {
            return SyncResult.Error(
                message = e.message ?: "Niepoprawny adres serwera notatek.",
                isNetworkOrServerError = false,
            )
        }

        return try {
            val nowMs = clockMillis()
            val token = secretStore.get(NotesSyncConstants.KEY_SYNC_TOKEN)
            val localNotes = noteQueries.selectAllNotesForSync().executeAsList().map { it.toDomain() }

            val merged = when (config.mode) {
                NotesSyncMode.DISABLED -> localNotes
                NotesSyncMode.REST_JSON -> syncClient.syncRestJson(validatedUrl, token, localNotes)
                NotesSyncMode.WEBDAV_JSON -> syncClient.syncWebDavJson(validatedUrl, token, localNotes)
            }

            database.transaction {
                for (note in merged) {
                    // Keep local edits written while the HTTP sync request was in flight.
                    val current = noteQueries.selectNoteById(note.id).executeAsOneOrNull()
                    if (current != null && current.updated_at > note.updatedAtEpochMs) {
                        continue
                    }
                    noteQueries.upsertNote(
                        id = note.id,
                        title = note.title,
                        body = note.body,
                        lesson_id = note.lessonId,
                        course_id = note.courseId,
                        course_name = note.courseName,
                        pinned = if (note.pinned) 1L else 0L,
                        updated_at = note.updatedAtEpochMs,
                        deleted = if (note.deleted) 1L else 0L,
                        synced_at = nowMs,
                    )
                }
            }

            SyncResult.Success(
                syncedAtEpochMs = nowMs,
                itemsUpdated = merged.count { !it.deleted },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: NotesSyncException) {
            SyncResult.Error(
                message = e.message ?: "Błąd synchronizacji notatek.",
                isNetworkOrServerError = e.statusCode == null || e.statusCode >= 500,
            )
        } catch (e: Throwable) {
            SyncResult.Error(
                message = "Błąd synchronizacji notatek: ${e.message ?: "nieznany błąd"}",
                isNetworkOrServerError = true,
            )
        }
    }

    private fun generateNoteId(nowMs: Long): String {
        val rand = Random.nextInt(0x100000, 0xFFFFFF).toString(16)
        return "note_${nowMs}_$rand"
    }

    private fun <T : Any, R> Query<T>.observeList(
        context: CoroutineContext,
        mapper: (T) -> R,
    ): Flow<List<R>> = asFlow().map { query ->
        withContext(context) { query.executeAsList().map(mapper) }
    }
}

private fun DbStudentNote.toDomain(): StudentNote = StudentNote(
    id = id,
    title = title,
    body = body,
    lessonId = lesson_id,
    courseId = course_id,
    courseName = course_name,
    pinned = pinned != 0L,
    updatedAtEpochMs = updated_at,
    deleted = deleted != 0L,
    syncedAtEpochMs = synced_at,
)
