package pl.polslhub.notes

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.db.createPolslHubDatabase
import pl.polslhub.demo.InMemorySecretStore
import pl.polslhub.model.StudentNote
import pl.polslhub.model.SyncResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotesRepositoryTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    @Test
    fun offlineCrudPinAndSoftDeleteWork() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var nowMs = 1_795_000_000_000L
        val repo = NotesRepository(
            database = db,
            secretStore = InMemorySecretStore(),
            syncClient = NotesSyncClient(HttpClient(MockEngine { respond("[]", HttpStatusCode.OK) })),
            clockMillis = { nowMs },
        )

        val n1 = repo.saveNote(
            title = "Algorytmy",
            body = "Powtórzyć grafy",
            lessonId = "lesson-1",
            courseId = "INF-101",
            courseName = "Algorytmy",
            pinned = false,
        )
        nowMs += 1_000L
        val n2 = repo.saveNote(
            title = "Bazy danych",
            body = "SQL JOIN",
            courseId = "INF-102",
            courseName = "Bazy danych",
            pinned = true,
        )

        val active = repo.getActiveNotes()
        assertEquals(listOf(n2.id, n1.id), active.map { it.id })
        assertEquals(listOf(n1.id), repo.observeNotesForLesson("lesson-1").first().map { it.id })
        assertEquals(listOf(n2.id), repo.observeNotesForCourse("INF-102").first().map { it.id })

        nowMs += 1_000L
        val toggled = repo.togglePin(n1.id)
        assertNotNull(toggled)
        assertTrue(toggled.pinned)
        assertEquals(listOf(n1.id, n2.id), repo.observeActiveNotes().first().map { it.id })

        nowMs += 1_000L
        repo.deleteNote(n2.id)
        assertEquals(listOf(n1.id), repo.getActiveNotes().map { it.id })
        assertTrue(repo.getNoteById(n2.id)?.deleted == true)
    }

    @Test
    fun editingExistingNoteUpdatesFieldsAndTimestampInPlace() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var nowMs = 1_795_000_000_000L
        val repo = NotesRepository(
            database = db,
            secretStore = InMemorySecretStore(),
            syncClient = NotesSyncClient(HttpClient(MockEngine { respond("[]", HttpStatusCode.OK) })),
            clockMillis = { nowMs },
        )
        val original = repo.saveNote(title = "Stary", body = "treść", courseId = "A", courseName = "Kurs A")
        nowMs += 5_000L
        val edited = repo.saveNote(
            id = original.id,
            title = "  Nowy tytuł ",
            body = "nowa treść",
            courseId = "B",
            courseName = "Kurs B",
        )

        assertEquals(original.id, edited.id)
        assertEquals(1, repo.getActiveNotes().size)
        val stored = repo.getNoteById(original.id)
        assertNotNull(stored)
        assertEquals("Nowy tytuł", stored.title)
        assertEquals("nowa treść", stored.body)
        assertEquals("B", stored.courseId)
        assertEquals("Kurs B", stored.courseName)
        assertEquals(nowMs, stored.updatedAtEpochMs)
        assertNull(stored.syncedAtEpochMs)
    }

    @Test
    fun mergeNotesUsesLastWriteWinsAndPrefersNonDeletedOnTie() {
        val local = listOf(
            StudentNote(id = "a", title = "Local New", body = "L", updatedAtEpochMs = 200L),
            StudentNote(id = "b", title = "Local Old", body = "L", updatedAtEpochMs = 100L),
            StudentNote(id = "c", title = "Tie Deleted", body = "C", updatedAtEpochMs = 300L, deleted = true),
            StudentNote(id = "only-local", title = "Only L", body = "1", updatedAtEpochMs = 50L),
        )
        val remote = listOf(
            StudentNote(id = "a", title = "Remote Old", body = "R", updatedAtEpochMs = 150L),
            StudentNote(id = "b", title = "Remote New", body = "R", updatedAtEpochMs = 250L, pinned = true),
            StudentNote(id = "c", title = "Tie Alive", body = "C", updatedAtEpochMs = 300L, deleted = false),
            StudentNote(id = "only-remote", title = "Only R", body = "2", updatedAtEpochMs = 60L),
        )

        val merged = mergeNotes(local, remote)
        val byId = merged.associateBy { it.id }
        assertEquals(5, merged.size)
        assertEquals("Local New", byId["a"]?.title)
        assertEquals("Remote New", byId["b"]?.title)
        assertFalse(byId["c"]?.deleted ?: true)
        assertEquals("Only L", byId["only-local"]?.title)
        assertEquals("Only R", byId["only-remote"]?.title)
    }

    @Test
    fun syncConfigValidatesUrlsAndDisabledSyncIsLocalOnly() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        val secrets = InMemorySecretStore()
        val repo = NotesRepository(
            database = db,
            secretStore = secrets,
            syncClient = NotesSyncClient(HttpClient(MockEngine { respond("[]", HttpStatusCode.OK) })),
        )

        assertTrue(isValidNotesEndpointUrl("http://malinka.local:8080/notes"))
        assertTrue(isValidNotesEndpointUrl("https://notes.moja-domena.pl/sync"))
        assertFalse(isValidNotesEndpointUrl("ftp://malinka.local/notes"))
        assertFalse(isValidNotesEndpointUrl(""))

        assertFailsWith<IllegalArgumentException> {
            repo.saveSyncConfig(NotesSyncMode.REST_JSON, "ftp://invalid", "secret")
        }

        repo.saveSyncConfig(NotesSyncMode.DISABLED, "", null)
        val disabledResult = repo.syncWithServer()
        assertIs<SyncResult.Success>(disabledResult)
        assertEquals(0, disabledResult.itemsUpdated)

        repo.saveSyncConfig(NotesSyncMode.REST_JSON, "http://malinka.local:8080/notes", "tok-123")
        val cfg = repo.getSyncConfig()
        assertEquals(NotesSyncMode.REST_JSON, cfg.mode)
        assertEquals("http://malinka.local:8080/notes", cfg.endpointUrl)
        assertTrue(cfg.hasToken)

        repo.clearSyncToken()
        assertFalse(repo.getSyncConfig().hasToken)
    }

    @Test
    fun syncRestJsonPostsPayloadWithBearerTokenAndMergesRemoteNotes() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var nowMs = 1_795_000_000_000L
        var capturedAuth: String? = null
        var capturedBody = ""

        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("http://malinka.local:8080/notes", request.url.toString())
            capturedAuth = request.headers[HttpHeaders.Authorization]
            capturedBody = (request.body as TextContent).text
            respond(
                content = """
                {
                  "version": 1,
                  "notes": [
                    {
                      "id": "remote-1",
                      "title": "Z Raspberry Pi",
                      "body": "Notatka z domu",
                      "pinned": true,
                      "updatedAtEpochMs": 1795000005000,
                      "deleted": false
                    }
                  ]
                }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }

        val repo = NotesRepository(
            database = db,
            secretStore = InMemorySecretStore(),
            syncClient = NotesSyncClient(HttpClient(engine)),
            clockMillis = { nowMs },
        )
        val local = repo.saveNote(title = "Z telefonu", body = "Wykład 1")
        repo.saveSyncConfig(NotesSyncMode.REST_JSON, "http://malinka.local:8080/notes", "super-secret-token")

        nowMs += 10_000L
        val res = repo.syncWithServer()
        val success = assertIs<SyncResult.Success>(res)
        assertEquals(2, success.itemsUpdated)
        assertEquals("Bearer super-secret-token", capturedAuth)
        assertTrue(capturedBody.contains(local.id))

        val active = repo.getActiveNotes()
        assertEquals(2, active.size)
        assertEquals("remote-1", active[0].id)
        assertEquals(nowMs, active[0].syncedAtEpochMs)
        assertEquals(nowMs, active[1].syncedAtEpochMs)
    }

    @Test
    fun syncWebDavJsonHandles404ThenMergesAndPutsWithBasicAuth() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var nowMs = 1_795_000_000_000L
        var remoteJson: String? = null
        val authHeaders = mutableListOf<String?>()

        val engine = MockEngine { request ->
            authHeaders.add(request.headers[HttpHeaders.Authorization])
            when (request.method) {
                HttpMethod.Get -> {
                    val body = remoteJson
                    if (body == null) {
                        respond("Not Found", HttpStatusCode.NotFound)
                    } else {
                        respond(body, HttpStatusCode.OK, jsonHeaders)
                    }
                }
                HttpMethod.Put -> {
                    remoteJson = (request.body as TextContent).text
                    respond("", HttpStatusCode.Created)
                }
                else -> respond("Method not allowed", HttpStatusCode.MethodNotAllowed)
            }
        }

        val repo = NotesRepository(
            database = db,
            secretStore = InMemorySecretStore(),
            syncClient = NotesSyncClient(HttpClient(engine)),
            clockMillis = { nowMs },
        )
        val n1 = repo.saveNote(title = "Notatka 1", body = "Treść 1")
        repo.saveSyncConfig(NotesSyncMode.WEBDAV_JSON, "https://dav.example.pl/polslhub/notes.json", "jan:haslo123")

        // First sync: remote 404 -> merges local -> PUTs JSON
        val res1 = repo.syncWithServer()
        assertIs<SyncResult.Success>(res1)
        assertNotNull(remoteJson)
        assertTrue(remoteJson!!.contains(n1.id))
        assertTrue(authHeaders.all { it?.startsWith("Basic ") == true })

        // Remote gets a newer note from another device -> second sync downloads, merges, and PUTs combined JSON
        remoteJson = """
            {
              "version": 1,
              "notes": [
                {
                  "id": "other-device",
                  "title": "Z laptopa",
                  "body": "Dodatkowe notatki",
                  "pinned": false,
                  "updatedAtEpochMs": ${nowMs + 5_000L},
                  "deleted": false
                }
              ]
            }
        """.trimIndent()
        nowMs += 10_000L
        val res2 = repo.syncWithServer()
        assertIs<SyncResult.Success>(res2)
        assertEquals(2, repo.getActiveNotes().size)
        assertTrue(remoteJson!!.contains(n1.id))
        assertTrue(remoteJson!!.contains("other-device"))
    }

    @Test
    fun syncDoesNotOverwriteLocalEditMadeDuringHttpRequest() = runTest {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())
        var nowMs = 1_795_000_000_000L
        lateinit var repo: NotesRepository
        lateinit var noteId: String

        val engine = MockEngine {
            // Simulate a concurrent local edit arriving while the remote sync request is in flight.
            nowMs = 1_795_000_010_000L
            repo.saveNote(id = noteId, title = "Lokalna", body = "nowa edycja")
            respond(
                content = """
                    {
                      "version": 1,
                      "notes": [
                        {
                          "id": "$noteId",
                          "title": "Zdalna",
                          "body": "starsza kopia",
                          "pinned": false,
                          "updatedAtEpochMs": 1795000005000,
                          "deleted": false
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }

        repo = NotesRepository(
            database = db,
            secretStore = InMemorySecretStore(),
            syncClient = NotesSyncClient(HttpClient(engine)),
            clockMillis = { nowMs },
        )
        noteId = repo.saveNote(title = "Start", body = "poczatek").id
        repo.saveSyncConfig(NotesSyncMode.REST_JSON, "https://notes.example.pl/api/notes", "tok")

        val res = repo.syncWithServer()
        assertIs<SyncResult.Success>(res)

        val stored = assertNotNull(repo.getNoteById(noteId))
        assertEquals("nowa edycja", stored.body)
        assertEquals(1_795_000_010_000L, stored.updatedAtEpochMs)
        assertNull(stored.syncedAtEpochMs)
    }
}
