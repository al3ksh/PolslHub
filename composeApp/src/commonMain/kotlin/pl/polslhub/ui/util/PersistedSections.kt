package pl.polslhub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.reflect.KProperty

/** Minimal string key-value store backing collapsible-section state (the settings table in the app). */
interface SectionStateStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

/** In-memory store: default for previews/tests, state is lost on restart. */
class InMemorySectionStateStore : SectionStateStore {
    private val map = HashMap<String, String>()
    override fun get(key: String): String? = map[key]
    override fun put(key: String, value: String) {
        map[key] = value
    }
}

val LocalSectionStateStore = staticCompositionLocalOf<SectionStateStore> { InMemorySectionStateStore() }

/**
 * Explicit user choices per section key (true = expanded, false = collapsed). Keys never touched by the user are
 * absent and fall back to each screen's default, so newly appearing sections keep their default state.
 */
object SectionOverrides {
    fun encode(map: Map<String, Boolean>): String =
        map.entries.joinToString("\n") { (k, v) -> (if (v) "+" else "-") + k }

    fun decode(raw: String?): Map<String, Boolean> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = LinkedHashMap<String, Boolean>()
        for (line in raw.split('\n')) {
            if (line.length < 2) continue
            when (line[0]) {
                '+' -> out[line.substring(1)] = true
                '-' -> out[line.substring(1)] = false
            }
        }
        return out
    }
}

/** Persistent holder of [SectionOverrides] under one store key. */
class PersistedSections(private val store: SectionStateStore, private val storeKey: String) {
    private var overrides by mutableStateOf(SectionOverrides.decode(runCatching { store.get(storeKey) }.getOrNull()))

    fun isExpanded(key: String, default: Boolean): Boolean = overrides[key] ?: default

    fun set(key: String, expanded: Boolean) {
        if (overrides[key] == expanded) return
        overrides = overrides + (key to expanded)
        runCatching { store.put(storeKey, SectionOverrides.encode(overrides)) }
    }

    /** Overrides with value false, i.e. sections the user explicitly collapsed. */
    fun collapsedKeys(): Set<String> = overrides.filterValues { !it }.keys

    /**
     * Delegate exposing the expanded state as a set over [keys]; [defaultExpanded] gives the state of sections
     * the user never toggled. Assigning a new set persists the differences.
     */
    fun expandedSet(keys: List<String>, defaultExpanded: Set<String>) = ExpandedSetDelegate(keys, defaultExpanded)

    inner class ExpandedSetDelegate(private val keys: List<String>, private val defaultExpanded: Set<String>) {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): Set<String> =
            keys.filter { isExpanded(it, it in defaultExpanded) }.toSet()

        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Set<String>) {
            val current = getValue(thisRef, property)
            for (k in keys) if ((k in value) != (k in current)) set(k, k in value)
        }
    }

    /** Delegate exposing the user-collapsed section keys; assignments persist the differences. */
    fun collapsedSet() = CollapsedSetDelegate()

    inner class CollapsedSetDelegate {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): Set<String> = collapsedKeys()

        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Set<String>) {
            val old = collapsedKeys()
            (value - old).forEach { set(it, false) }
            (old - value).forEach { set(it, true) }
        }
    }
}

@Composable
fun rememberPersistedSections(storeKey: String): PersistedSections {
    val store = LocalSectionStateStore.current
    return remember(store, storeKey) { PersistedSections(store, storeKey) }
}
