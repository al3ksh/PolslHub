package pl.polslhub.ui.screens

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TouchpadPagerGestureTest {

    private val pageWidth = 1200f

    @Test
    fun strongSwipeWithLongMomentumTailMovesExactlyOnePage() {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        var committedPages = 0
        var t = 1_000L

        // Strong initial flick + 45 momentum/inertia tail events every 16 ms (~720 ms tail)
        val deltas = buildList {
            add(1.1f)
            add(1.4f)
            add(1.2f)
            repeat(42) { i ->
                add((1.0f - i * 0.023f).coerceAtLeast(0.02f))
            }
        }

        for (dx in deltas) {
            val effect = sm.onScrollEvent(dx = dx, dy = 0.05f, uptimeMillis = t, pageWidthPx = pageWidth)
            when (effect) {
                is TouchpadSwipeEffect.Commit -> {
                    assertEquals(1, effect.direction)
                    committedPages += effect.direction
                }
                is TouchpadSwipeEffect.RubberBand,
                TouchpadSwipeEffect.Swallow,
                -> Unit
                TouchpadSwipeEffect.Ignore,
                TouchpadSwipeEffect.SpringBack,
                -> error("Unexpected effect $effect during horizontal swipe")
            }
            t += 16L
        }

        assertEquals(1, committedPages, "Strong swipe + long momentum tail must move exactly 1 page")
        assertEquals(TouchpadSwipePhase.Committed, sm.phase)

        // Quiet timeout before 230 ms must stay locked
        assertEquals(TouchpadSwipeEffect.Ignore, sm.onQuietTimeout(t - 16L + 150L))
        assertEquals(TouchpadSwipePhase.Committed, sm.phase)

        // After 230 ms quiet, gesture finishes and resets to Idle
        assertEquals(TouchpadSwipeEffect.Ignore, sm.onQuietTimeout(t - 16L + 230L))
        assertEquals(TouchpadSwipePhase.Idle, sm.phase)
    }

    @Test
    fun strongBackwardSwipeMovesExactlyMinusOnePage() {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        var committedPages = 0
        var t = 500L

        repeat(20) { i ->
            val dx = -(0.9f - i * 0.04f).coerceAtLeast(0.05f)
            val effect = sm.onScrollEvent(dx = dx, dy = 0f, uptimeMillis = t, pageWidthPx = pageWidth)
            if (effect is TouchpadSwipeEffect.Commit) {
                committedPages += effect.direction
            }
            t += 16L
        }

        assertEquals(-1, committedPages)
        assertEquals(TouchpadSwipePhase.Committed, sm.phase)
    }

    @Test
    fun twoSeparateSwipesWithPauseMoveTwoPages() {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        var committedPages = 0
        var t = 0L

        fun sendSwipe(dxList: List<Float>) {
            for (dx in dxList) {
                val effect = sm.onScrollEvent(dx = dx, dy = 0f, uptimeMillis = t, pageWidthPx = pageWidth)
                if (effect is TouchpadSwipeEffect.Commit) {
                    committedPages += effect.direction
                }
                t += 16L
            }
        }

        // Swipe 1
        sendSwipe(listOf(0.5f, 0.5f, 0.4f, 0.2f))
        assertEquals(1, committedPages)
        assertEquals(TouchpadSwipePhase.Committed, sm.phase)

        // Pause < 230 ms: still same gesture, must NOT trigger a second page
        t += 120L
        sendSwipe(listOf(0.8f, 0.6f))
        assertEquals(1, committedPages)

        // Pause > 230 ms: previous gesture ended, next swipe moves one more page
        t += 260L
        sendSwipe(listOf(0.5f, 0.5f, 0.3f))
        assertEquals(2, committedPages)
    }

    @Test
    fun tinySwipeUnderThresholdMovesZeroPagesAndSpringsBack() {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        var t = 2_000L

        val e1 = sm.onScrollEvent(dx = 0.2f, dy = 0f, uptimeMillis = t, pageWidthPx = pageWidth)
        val rb1 = assertIs<TouchpadSwipeEffect.RubberBand>(e1)
        assertTrue(abs(rb1.offsetPx) <= pageWidth * 0.15f)
        assertEquals(TouchpadSwipePhase.Tracking, sm.phase)

        t += 16L
        val e2 = sm.onScrollEvent(dx = 0.15f, dy = 0f, uptimeMillis = t, pageWidthPx = pageWidth)
        val rb2 = assertIs<TouchpadSwipeEffect.RubberBand>(e2)
        assertTrue(abs(rb2.offsetPx) <= pageWidth * 0.15f)
        assertEquals(TouchpadSwipePhase.Tracking, sm.phase)

        // Quiet timeout springs back and resets to Idle
        val spring = sm.onQuietTimeout(t + 230L)
        assertEquals(TouchpadSwipeEffect.SpringBack, spring)
        assertEquals(TouchpadSwipePhase.Idle, sm.phase)
    }

    @Test
    fun verticalScrollMovesZeroPagesAndDoesNotLockOrExtendGesture() {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        var t = 3_000L

        // Pure vertical and vertical-dominant diagonal events must be ignored
        val sequences = listOf(
            0f to 1.5f,
            0.2f to -1.2f,
            0.5f to 0.5f,
            -0.4f to 0.41f,
        )
        for ((dx, dy) in sequences) {
            val effect = sm.onScrollEvent(dx = dx, dy = dy, uptimeMillis = t, pageWidthPx = pageWidth)
            assertEquals(TouchpadSwipeEffect.Ignore, effect)
            assertEquals(TouchpadSwipePhase.Idle, sm.phase)
            t += 16L
        }

        // Commit a horizontal gesture, then send vertical scroll 150 ms later:
        // vertical scroll must be ignored and must not reset the 230 ms horizontal quiet timer.
        assertIs<TouchpadSwipeEffect.Commit>(
            sm.onScrollEvent(dx = 1.0f, dy = 0f, uptimeMillis = t, pageWidthPx = pageWidth),
        )
        assertEquals(TouchpadSwipeEffect.Ignore, sm.onScrollEvent(dx = 0.1f, dy = 1.0f, uptimeMillis = t + 150L, pageWidthPx = pageWidth))
        assertEquals(TouchpadSwipeEffect.Ignore, sm.onQuietTimeout(t + 230L))
        assertEquals(TouchpadSwipePhase.Idle, sm.phase)
    }

    @Test
    fun narrowWidthRubberBandNeverExceedsFifteenPercent() {
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        val narrowWidth = 400f
        val effect = sm.onScrollEvent(dx = 0.78f, dy = 0f, uptimeMillis = 100L, pageWidthPx = narrowWidth)
        val rb = assertIs<TouchpadSwipeEffect.RubberBand>(effect)
        assertTrue(abs(rb.offsetPx) <= narrowWidth * 0.15f + 1e-3f)
    }

    @Test
    fun twoSwipesWithQuietGapAndNoPointerMoveBothCommit() {
        // Stationary cursor: the machine only ever sees Scroll events (no Move, no timer tick).
        val sm = DiscreteTouchpadPagerStateMachine(debounceMs = 230L)
        var committed = 0
        var t = 10_000L
        repeat(2) {
            repeat(12) { i ->
                val e = sm.onScrollEvent(dx = (1.0f - i * 0.07f).coerceAtLeast(0.03f), dy = 0f, uptimeMillis = t, pageWidthPx = pageWidth)
                if (e is TouchpadSwipeEffect.Commit) committed += e.direction
                t += 16L
            }
            assertEquals(TouchpadSwipePhase.Committed, sm.phase)
            // Quiet gap longer than the debounce, and nobody calls onQuietTimeout.
            t += 400L
        }
        assertEquals(2, committed)
    }
}
