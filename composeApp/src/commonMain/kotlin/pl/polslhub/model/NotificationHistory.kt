package pl.polslhub.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.platform.NotificationChannelKind

/** One entry of the in-app notification history ("Powiadomienia"). */
@Serializable
data class AppNotification(
    val id: Long,
    /** [NotificationChannelKind] name; kept as a string so unknown values never break decoding. */
    val channel: String,
    val title: String,
    val body: String,
    val timestampMs: Long,
    val seen: Boolean = false,
    /** Optional navigation hint: "timetable", "grades", "deadlines", "mail". */
    val target: String? = null,
) {
    val channelKind: NotificationChannelKind?
        get() = NotificationChannelKind.entries.firstOrNull { it.name == channel }
}

/**
 * Persists the last [MAX_ENTRIES] notifications as a JSON blob in the key-value settings table
 * (no schema migration needed, safe for existing installs).
 */
class NotificationHistoryStore(
    private val database: PolslHubDatabase,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val serializer = ListSerializer(AppNotification.serializer())
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<AppNotification>> = _entries.asStateFlow()

    fun record(
        channel: NotificationChannelKind,
        title: String,
        body: String,
        timestampMs: Long,
        target: String? = null,
    ) {
        _entries.update { old ->
            val nextId = (old.maxOfOrNull { it.id } ?: 0L) + 1L
            (listOf(AppNotification(nextId, channel.name, title, body, timestampMs, false, target)) + old)
                .take(MAX_ENTRIES)
        }
        persist()
    }

    fun markAllSeen() {
        if (_entries.value.none { !it.seen }) return
        _entries.update { old -> old.map { if (it.seen) it else it.copy(seen = true) } }
        persist()
    }

    fun markChannelSeen(channel: NotificationChannelKind) {
        if (_entries.value.none { !it.seen && it.channel == channel.name }) return
        _entries.update { old ->
            old.map { if (!it.seen && it.channel == channel.name) it.copy(seen = true) else it }
        }
        persist()
    }

    fun markTargetSeen(target: String) {
        if (_entries.value.none { !it.seen && it.target == target }) return
        _entries.update { old ->
            old.map { if (!it.seen && it.target == target) it.copy(seen = true) else it }
        }
        persist()
    }

    fun clear() {
        _entries.value = emptyList()
        persist()
    }

    /** Re-reads history entries from the database (e.g. after demo database seeding). */
    fun reload() {
        _entries.value = load()
    }

    private fun load(): List<AppNotification> {
        val raw = runCatching { database.settingQueries.selectSetting(KEY).executeAsOneOrNull() }.getOrNull()
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
            .take(MAX_ENTRIES)
    }

    private fun persist() {
        val snapshot = _entries.value
        runCatching {
            database.settingQueries.upsertSetting(KEY, json.encodeToString(serializer, snapshot))
        }
    }

    companion object {
        const val KEY = "notification_history"
        const val MAX_ENTRIES = 200
    }
}
