package pl.polslhub.ui.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PersistedSectionsTest {
    @Test
    fun encodeDecodeRoundTrip() {
        val m = linkedMapOf("Semestr zimowy 2025/26" to false, "b:1" to true)
        assertEquals(m, SectionOverrides.decode(SectionOverrides.encode(m)))
        assertEquals(emptyMap(), SectionOverrides.decode(null))
        assertEquals(emptyMap(), SectionOverrides.decode(""))
    }

    @Test
    fun defaultsApplyUntilUserToggles_andSurviveRestart() {
        val store = InMemorySectionStateStore()
        val first = PersistedSections(store, "k")
        assertTrue(first.isExpanded("a", true))
        assertFalse(first.isExpanded("b", false))
        first.set("a", false)
        first.set("b", true)

        val restarted = PersistedSections(store, "k")
        assertFalse(restarted.isExpanded("a", true))
        assertTrue(restarted.isExpanded("b", false))
        assertTrue(restarted.isExpanded("new", true)) // untouched key keeps default
    }

    @Test
    fun expandedSetPersistsOnlyChangedKeys() {
        val store = InMemorySectionStateStore()
        val sections = PersistedSections(store, "e")
        var expanded by sections.expandedSet(listOf("a", "b", "c"), setOf("a"))
        expanded = expanded + "b"

        assertEquals(mapOf("b" to true), SectionOverrides.decode(store.get("e")))
        // Untouched keys still follow whatever default the screen passes later.
        val restarted = PersistedSections(store, "e")
        assertFalse(restarted.isExpanded("a", false))
        assertTrue(restarted.isExpanded("c", true))
    }

    @Test
    fun collapsedKeysTrackExplicitCollapses() {
        val store = InMemorySectionStateStore()
        val s = PersistedSections(store, "c")
        s.set("x", false)
        s.set("y", false)
        s.set("x", true)
        assertEquals(setOf("y"), PersistedSections(store, "c").collapsedKeys())
    }
}
