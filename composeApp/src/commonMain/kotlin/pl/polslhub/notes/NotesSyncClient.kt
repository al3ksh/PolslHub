package pl.polslhub.notes

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.util.encodeBase64
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import pl.polslhub.model.StudentNote

@Serializable
data class NotesSyncPayload(
    val version: Int = 1,
    val notes: List<StudentNote> = emptyList(),
)

class NotesSyncException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Pure Last-Write-Wins merge of local and remote [StudentNote] lists by `id` and `updatedAtEpochMs`.
 * On timestamp ties, prefers non-deleted notes and otherwise keeps the local record.
 */
fun mergeNotes(
    local: List<StudentNote>,
    remote: List<StudentNote>,
): List<StudentNote> {
    val merged = LinkedHashMap<String, StudentNote>(local.size + remote.size)
    for (note in local) {
        val existing = merged[note.id]
        if (existing == null || note.updatedAtEpochMs > existing.updatedAtEpochMs) {
            merged[note.id] = note
        }
    }
    for (remoteNote in remote) {
        val localNote = merged[remoteNote.id]
        merged[remoteNote.id] = when {
            localNote == null -> remoteNote
            remoteNote.updatedAtEpochMs > localNote.updatedAtEpochMs -> remoteNote
            remoteNote.updatedAtEpochMs < localNote.updatedAtEpochMs -> localNote
            localNote.deleted && !remoteNote.deleted -> remoteNote
            else -> localNote
        }
    }
    return merged.values.sortedWith(
        compareByDescending<StudentNote> { it.pinned }
            .thenByDescending { it.updatedAtEpochMs }
            .thenBy { it.id },
    )
}

/**
 * HTTP client for optional self-hosted notes synchronization via REST JSON (`POST`)
 * or WebDAV JSON file (`GET` -> LWW merge -> `PUT`).
 *
 * Security: never logs authorization tokens or credentials.
 */
class NotesSyncClient(
    private val httpClient: HttpClient,
    private val json: Json = defaultJson,
) {
    suspend fun syncRestJson(
        endpointUrl: String,
        token: String?,
        localNotes: List<StudentNote>,
    ): List<StudentNote> {
        val validatedUrl = validateNotesEndpointUrl(endpointUrl)
        val payload = json.encodeToString(NotesSyncPayload.serializer(), NotesSyncPayload(version = 1, notes = localNotes))

        val response = try {
            httpClient.post(validatedUrl) {
                contentType(ContentType.Application.Json)
                bearerHeader(token)?.let { header(HttpHeaders.Authorization, it) }
                setBody(payload)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw NotesSyncException("Błąd połączenia z serwerem notatek: ${e.message ?: "sieć"}", cause = e)
        }

        val status = response.status.value
        val bodyText = response.bodyAsText()
        if (status !in 200..299) {
            throw NotesSyncException("Serwer notatek zwrócił błąd HTTP $status.", statusCode = status)
        }

        val remoteNotes = if (bodyText.isBlank()) {
            localNotes
        } else {
            decodeNotesBody(bodyText)
        }
        return mergeNotes(localNotes, remoteNotes)
    }

    suspend fun syncWebDavJson(
        endpointUrl: String,
        token: String?,
        localNotes: List<StudentNote>,
    ): List<StudentNote> {
        val validatedUrl = validateNotesEndpointUrl(endpointUrl)
        val authHeader = webDavAuthHeader(token)

        val getResponse = try {
            httpClient.get(validatedUrl) {
                if (authHeader != null) {
                    header(HttpHeaders.Authorization, authHeader)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw NotesSyncException("Błąd pobierania notatek z WebDAV: ${e.message ?: "sieć"}", cause = e)
        }

        val getStatus = getResponse.status.value
        val remoteNotes = when {
            getStatus == HttpStatusCode.NotFound.value -> emptyList()
            getStatus in 200..299 -> {
                val body = getResponse.bodyAsText()
                if (body.isBlank()) emptyList() else decodeNotesBody(body)
            }
            else -> throw NotesSyncException(
                message = "Serwer WebDAV zwrócił błąd odczytu HTTP $getStatus.",
                statusCode = getStatus,
            )
        }

        val merged = mergeNotes(localNotes, remoteNotes)
        val payload = json.encodeToString(NotesSyncPayload.serializer(), NotesSyncPayload(version = 1, notes = merged))

        val putResponse = try {
            httpClient.put(validatedUrl) {
                contentType(ContentType.Application.Json)
                if (authHeader != null) {
                    header(HttpHeaders.Authorization, authHeader)
                }
                setBody(payload)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw NotesSyncException("Błąd zapisu notatek na WebDAV: ${e.message ?: "sieć"}", cause = e)
        }

        val putStatus = putResponse.status.value
        if (putStatus !in 200..299) {
            throw NotesSyncException(
                message = "Serwer WebDAV zwrócił błąd zapisu HTTP $putStatus.",
                statusCode = putStatus,
            )
        }

        return merged
    }

    internal fun decodeNotesBody(bodyText: String): List<StudentNote> {
        return try {
            when (val element = json.parseToJsonElement(bodyText)) {
                is JsonNull -> emptyList()
                is JsonArray -> element.map { json.decodeFromJsonElement<StudentNote>(it) }
                is JsonObject -> json.decodeFromJsonElement<NotesSyncPayload>(element).notes
                else -> throw NotesSyncException("Nieoczekiwany format JSON z serwera notatek.")
            }
        } catch (e: NotesSyncException) {
            throw e
        } catch (e: SerializationException) {
            throw NotesSyncException("Niepoprawna odpowiedź JSON serwera notatek: ${e.message}", cause = e)
        } catch (e: IllegalArgumentException) {
            throw NotesSyncException("Niepoprawny JSON serwera notatek: ${e.message}", cause = e)
        }
    }

    private fun bearerHeader(token: String?): String? =
        token?.trim()?.takeIf { it.isNotEmpty() }?.let { "Bearer $it" }

    internal fun webDavAuthHeader(token: String?): String? {
        val trimmed = token?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (':' in trimmed) {
            "Basic ${trimmed.encodeBase64()}"
        } else {
            "Bearer $trimmed"
        }
    }

    companion object {
        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }
    }
}
