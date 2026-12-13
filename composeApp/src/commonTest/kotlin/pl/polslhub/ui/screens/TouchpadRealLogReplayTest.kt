package pl.polslhub.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TouchpadRealLogReplayTest {

    private val pageWidth = 1200f

    /** Offsets (ms, relative to 20:21:46.981) of the 20:21:47.70..20:21:49.73 segment. */
    private val segStart = 719L
    private val segEnd = 2749L

    private fun replay(events: List<Pair<Long, Float>>): List<Long> {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        val commits = mutableListOf<Long>()
        for ((t, dx) in events) {
            val e = sm.onScrollEvent(dx, 0f, t + 1_000_000L, pageWidth)
            if (e is TouchpadSwipeEffect.Commit) commits += t
        }
        return commits
    }

    @Test
    fun realLogCommitsOncePerBurstDuringBackToBackSwipes() {
        val commits = replay(RealTouchpadLog.events)
        println("REPLAY commits (offset ms from 20:21:46.981): $commits")
        val inSeg = commits.filter { it in segStart..segEnd }
        println("REPLAY segment commits: $inSeg")
        assertTrue(inSeg.size >= 5, "expected >= 4 commits in segment, got $inSeg")
        assertTrue(commits.zipWithNext().all { (a, b) -> b - a >= 200 }, "commits closer than 200ms: $commits")
    }

    @Test
    fun singleSwipeWithMomentumTailAndOutlierDipCommitsOnce() {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        val deltas = buildList {
            addAll(listOf(0.5f, 3.7f, 4.4f, 4.3f, 3.9f, 1.4f, 3.5f, 3.1f, 2.8f, 2.3f))
            var v = 1.9f
            while (v > 0.03f) { add(v); v *= 0.9f }
        }
        var t = 0L
        var commits = 0
        for (dx in deltas) {
            t += 15
            if (sm.onScrollEvent(dx, 0f, t, pageWidth) is TouchpadSwipeEffect.Commit) commits++
        }
        assertEquals(1, commits)
    }
}
