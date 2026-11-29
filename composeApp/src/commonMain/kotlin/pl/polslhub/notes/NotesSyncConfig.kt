package pl.polslhub.notes

import io.ktor.http.Url

enum class NotesSyncMode(
    val dbValue: String,
    val label: String,
) {
    DISABLED("disabled", "Tylko lokalnie"),
    REST_JSON("rest_json", "Własne API (POST JSON)"),
    WEBDAV_JSON("webdav_json", "WebDAV (plik JSON)");

    companion object {
        fun fromDb(value: String?): NotesSyncMode =
            entries.firstOrNull { it.dbValue == value } ?: DISABLED
    }
}

data class NotesSyncConfig(
    val mode: NotesSyncMode,
    val endpointUrl: String,
    val hasToken: Boolean,
)

object NotesSyncConstants {
    const val KEY_SYNC_MODE = "notes_sync_mode"
    const val KEY_SYNC_URL = "notes_sync_url"
    const val KEY_SYNC_TOKEN = "notes_sync_token"
}

/**
 * Validates that [rawUrl] is an HTTP or HTTPS URL with a non-blank host
 * (supports LAN Raspberry Pi URLs such as `http://malinka.local:8080/notes`
 * as well as public HTTPS domains).
 */
fun validateNotesEndpointUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    require(trimmed.isNotEmpty()) {
        "Adres serwera synchronizacji notatek nie może być pusty."
    }
    val lower = trimmed.lowercase()
    require(lower.startsWith("http://") || lower.startsWith("https://")) {
        "Adres serwera notatek musi zaczynać się od http:// lub https://."
    }
    val parsed = try {
        Url(trimmed)
    } catch (e: Throwable) {
        throw IllegalArgumentException("Niepoprawny adres URL serwera notatek: $trimmed", e)
    }
    require(parsed.protocol.name == "http" || parsed.protocol.name == "https") {
        "Obsługiwane są wyłącznie protokoły http:// i https://."
    }
    require(parsed.host.isNotBlank()) {
        "Adres serwera notatek musi zawierać poprawną nazwę hosta."
    }
    return trimmed
}

fun isValidNotesEndpointUrl(rawUrl: String): Boolean =
    runCatching { validateNotesEndpointUrl(rawUrl) }.isSuccess
