package pl.polslhub.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals

class PillOverlapTest {
    @Test
    fun fullyCoveredAndUncovered() {
        assertEquals(1f, pillOverlap(2f, 2))
        assertEquals(0f, pillOverlap(2f, 4))
    }

    @Test
    fun midSwipeCrossFadesBetweenNeighbours() {
        assertEquals(0.5f, pillOverlap(2.5f, 2))
        assertEquals(0.5f, pillOverlap(2.5f, 3))
        assertEquals(1f, pillOverlap(2.5f, 2) + pillOverlap(2.5f, 3))
    }

    @Test
    fun clampedOutsideWeek() {
        assertEquals(1f, pillOverlap(-3f, 0))
        assertEquals(1f, pillOverlap(9f, 6))
    }
}
