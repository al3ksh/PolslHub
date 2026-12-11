package pl.polslhub.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.webview2.WebViewCaptureAttempt
import pl.polslhub.platform.webview2.WebViewFreezeFrameController
import pl.polslhub.platform.webview2.WebViewFreezeState
import pl.polslhub.platform.webview2.WebViewSnapshotScheduler
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.CommandPaletteDialog
import pl.polslhub.ui.components.LocalOverlayHazeState
import pl.polslhub.ui.components.OverlayVisibilityTracker
import pl.polslhub.ui.components.rememberOverlayBlur
import pl.polslhub.ui.components.supportsMailOverlayBlur
import pl.polslhub.ui.theme.PolslHubTheme
import java.awt.image.BufferedImage
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WebViewFreezeFrameTest {

    private class FakeScheduler : WebViewSnapshotScheduler {
        private data class Entry(
            val triggerAtMs: Long,
            val action: () -> Unit,
            var cancelled: Boolean = false,
        )

        private var nowMs: Long = 0L
        private val entries = mutableListOf<Entry>()

        override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
            val entry = Entry(triggerAtMs = nowMs + delayMs, action = action)
            entries += entry
            return { entry.cancelled = true }
        }

        fun advanceBy(deltaMs: Long) {
            nowMs += deltaMs
            while (true) {
                val next = entries
                    .filter { !it.cancelled && it.triggerAtMs <= nowMs }
                    .minByOrNull { it.triggerAtMs }
                    ?: break
                next.cancelled = true
                next.action()
            }
        }
    }

    private fun testBitmap(w: Int = 64, h: Int = 48): ImageBitmap =
        BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB).toComposeImageBitmap()

    @BeforeTest
    fun setUp() {
        OverlayVisibilityTracker.clearForTests()
    }

    @AfterTest
    fun tearDown() {
        OverlayVisibilityTracker.clearForTests()
    }

    @Test
    fun syncCaptureOpenThenDrawThenHideThenCloseThenShowThenDropSnapshot() {
        val scheduler = FakeScheduler()
        val snap = testBitmap()
        var showCalls = 0
        var hideCalls = 0

        val controller = WebViewFreezeFrameController(
            scheduler = scheduler,
            startCapture = { WebViewCaptureAttempt.Immediate(snap) },
            onShowNativeWebView = { showCalls++ },
            onHideNativeWebView = { hideCalls++ },
        )

        assertEquals(WebViewFreezeState.Visible, controller.state)
        assertFalse(controller.state.hideNativeWebView)
        assertNull(controller.state.activeSnapshot)

        // Open overlay -> snapshot captured, NOT hidden until Compose draws the snapshot frame.
        controller.onOverlayVisibilityChanged(true)
        val frozenBeforeDraw = controller.state as? WebViewFreezeState.Frozen
        assertNotNull(frozenBeforeDraw)
        assertSame(snap, frozenBeforeDraw.snapshot)
        assertFalse(frozenBeforeDraw.nativeHidden)
        assertFalse(controller.state.hideNativeWebView)
        assertEquals(0, hideCalls)

        // Frame draws snapshot -> native WebView hides in same frame sequence.
        controller.onSnapshotDrawn()
        val frozenAfterDraw = controller.state as? WebViewFreezeState.Frozen
        assertNotNull(frozenAfterDraw)
        assertTrue(frozenAfterDraw.nativeHidden)
        assertTrue(controller.state.hideNativeWebView)
        assertEquals(1, hideCalls)

        // Close overlay -> native WebView shows FIRST while snapshot stays on screen.
        controller.onOverlayVisibilityChanged(false)
        val restoring = controller.state as? WebViewFreezeState.Restoring
        assertNotNull(restoring)
        assertSame(snap, restoring.snapshot)
        assertEquals(1, showCalls)
        assertFalse(controller.state.hideNativeWebView)
        assertSame(snap, controller.state.activeSnapshot)

        // Once native WebView is visible, snapshot drops and is freed.
        controller.onNativeWebViewRestored()
        assertEquals(WebViewFreezeState.Visible, controller.state)
        assertNull(controller.state.activeSnapshot)
        assertEquals(1, showCalls)
        assertEquals(1, hideCalls)
    }

    @Test
    fun asyncCaptureCompletesBeforeTimeoutThenClosesAndDropsAfterGrace() {
        val scheduler = FakeScheduler()
        val snap = testBitmap()
        var showCalls = 0
        var hideCalls = 0
        var asyncDeliver: ((ImageBitmap?) -> Unit)? = null

        val controller = WebViewFreezeFrameController(
            captureTimeoutMs = 50L,
            restoreGraceMs = 32L,
            scheduler = scheduler,
            startCapture = { onResult ->
                asyncDeliver = onResult
                WebViewCaptureAttempt.Async()
            },
            onShowNativeWebView = { showCalls++ },
            onHideNativeWebView = { hideCalls++ },
        )

        controller.onOverlayVisibilityChanged(true)
        assertTrue(controller.state is WebViewFreezeState.Capturing)
        assertFalse(controller.state.hideNativeWebView)
        assertEquals(0, hideCalls)

        scheduler.advanceBy(20L)
        asyncDeliver?.invoke(snap)

        val frozen = controller.state as? WebViewFreezeState.Frozen
        assertNotNull(frozen)
        assertFalse(frozen.nativeHidden)
        controller.onSnapshotDrawn()
        assertEquals(1, hideCalls)

        // Past original 50ms timeout -> cancelled cleanly, stays Frozen.
        scheduler.advanceBy(100L)
        assertTrue(controller.state is WebViewFreezeState.Frozen)
        assertFalse(controller.state.showPlaceholder)

        // Close ->Restoring -> grace timer drops snapshot.
        controller.onOverlayVisibilityChanged(false)
        assertTrue(controller.state is WebViewFreezeState.Restoring)
        assertEquals(1, showCalls)
        scheduler.advanceBy(32L)
        assertEquals(WebViewFreezeState.Visible, controller.state)
        assertNull(controller.state.activeSnapshot)
    }

    @Test
    fun asyncCaptureTimeoutFallsBackToPlaceholderAndIgnoresLateBitmap() {
        val scheduler = FakeScheduler()
        val lateSnap = testBitmap()
        var showCalls = 0
        var hideCalls = 0
        var cancelled = false
        var asyncDeliver: ((ImageBitmap?) -> Unit)? = null

        val controller = WebViewFreezeFrameController(
            captureTimeoutMs = 50L,
            scheduler = scheduler,
            startCapture = { onResult ->
                asyncDeliver = onResult
                WebViewCaptureAttempt.Async(onCancel = { cancelled = true })
            },
            onShowNativeWebView = { showCalls++ },
            onHideNativeWebView = { hideCalls++ },
        )

        controller.onOverlayVisibilityChanged(true)
        assertTrue(controller.state is WebViewFreezeState.Capturing)

        scheduler.advanceBy(50L)
        assertEquals(WebViewFreezeState.Placeholder, controller.state)
        assertTrue(controller.state.showPlaceholder)
        assertTrue(controller.state.hideNativeWebView)
        assertTrue(cancelled)
        assertEquals(1, hideCalls)

        // Late result after timeout must be ignored.
        asyncDeliver?.invoke(lateSnap)
        assertEquals(WebViewFreezeState.Placeholder, controller.state)
        assertNull(controller.state.activeSnapshot)

        controller.onOverlayVisibilityChanged(false)
        assertEquals(WebViewFreezeState.Visible, controller.state)
        assertEquals(1, showCalls)
    }

    @Test
    fun captureFailureAndExceptionsFallBackToPlaceholder() {
        val scheduler = FakeScheduler()
        var hideCalls = 0
        var showCalls = 0

        val nullController = WebViewFreezeFrameController(
            scheduler = scheduler,
            startCapture = { WebViewCaptureAttempt.Immediate(null) },
            onShowNativeWebView = { showCalls++ },
            onHideNativeWebView = { hideCalls++ },
        )
        nullController.onOverlayVisibilityChanged(true)
        assertEquals(WebViewFreezeState.Placeholder, nullController.state)
        assertTrue(nullController.state.showPlaceholder)
        assertEquals(1, hideCalls)
        nullController.onOverlayVisibilityChanged(false)
        assertEquals(WebViewFreezeState.Visible, nullController.state)
        assertEquals(1, showCalls)

        val throwingController = WebViewFreezeFrameController(
            scheduler = scheduler,
            startCapture = { error("boom") },
            onHideNativeWebView = { hideCalls++ },
        )
        throwingController.onOverlayVisibilityChanged(true)
        assertEquals(WebViewFreezeState.Placeholder, throwingController.state)
        assertEquals(2, hideCalls)
    }

    @Test
    fun overlayClosedWhileCapturingCancelsAndNeverHidesNative() {
        val scheduler = FakeScheduler()
        var hideCalls = 0
        var cancelled = false
        var asyncDeliver: ((ImageBitmap?) -> Unit)? = null

        val controller = WebViewFreezeFrameController(
            captureTimeoutMs = 50L,
            scheduler = scheduler,
            startCapture = { onResult ->
                asyncDeliver = onResult
                WebViewCaptureAttempt.Async(onCancel = { cancelled = true })
            },
            onHideNativeWebView = { hideCalls++ },
        )

        controller.onOverlayVisibilityChanged(true)
        assertTrue(controller.state is WebViewFreezeState.Capturing)

        controller.onOverlayVisibilityChanged(false)
        assertEquals(WebViewFreezeState.Visible, controller.state)
        assertTrue(cancelled)
        assertEquals(0, hideCalls)

        asyncDeliver?.invoke(testBitmap())
        scheduler.advanceBy(100L)
        assertEquals(WebViewFreezeState.Visible, controller.state)
        assertNull(controller.state.activeSnapshot)
        assertEquals(0, hideCalls)
    }

    @Test
    fun overlayReopenedDuringRestoringReusesSnapshotWithoutFlash() {
        val scheduler = FakeScheduler()
        val snap = testBitmap()
        var hideCalls = 0

        val controller = WebViewFreezeFrameController(
            scheduler = scheduler,
            startCapture = { WebViewCaptureAttempt.Immediate(snap) },
            onHideNativeWebView = { hideCalls++ },
        )

        controller.onOverlayVisibilityChanged(true)
        controller.onSnapshotDrawn()
        assertEquals(1, hideCalls)

        controller.onOverlayVisibilityChanged(false)
        assertTrue(controller.state is WebViewFreezeState.Restoring)

        controller.onOverlayVisibilityChanged(true)
        val reFrozen = controller.state as? WebViewFreezeState.Frozen
        assertNotNull(reFrozen)
        assertSame(snap, reFrozen.snapshot)
        assertFalse(reFrozen.nativeHidden)

        controller.onSnapshotDrawn()
        assertEquals(2, hideCalls)
    }

    @Test
    fun resetDropsSnapshotAndCancelsTimers() {
        val scheduler = FakeScheduler()
        val snap = testBitmap()
        var showCalls = 0
        val controller = WebViewFreezeFrameController(
            scheduler = scheduler,
            startCapture = { WebViewCaptureAttempt.Immediate(snap) },
            onShowNativeWebView = { showCalls++ },
        )
        controller.onOverlayVisibilityChanged(true)
        controller.onSnapshotDrawn()
        controller.onOverlayVisibilityChanged(false)
        assertTrue(controller.state is WebViewFreezeState.Restoring)

        controller.reset()
        assertEquals(WebViewFreezeState.Visible, controller.state)
        assertNull(controller.state.activeSnapshot)
        scheduler.advanceBy(100L)
        assertEquals(WebViewFreezeState.Visible, controller.state)
    }

    @Test
    fun freezeFrameSurfaceRendersSnapshotAndSupportsMailOverlayBlur() = runComposeUiTest {
        mainClock.autoAdvance = false
        assertTrue(supportsMailOverlayBlur)

        val snap = testBitmap(320, 240)
        var drawnCallbackCount = 0
        var blurActiveSeen = false
        var showPalette by mutableStateOf(true)

        setContent {
            val hazeState = remember { HazeState() }
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(LocalOverlayHazeState provides hazeState) {
                    Box(modifier = Modifier.size(640.dp, 480.dp)) {
                        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
                            WebViewFreezeFrameSurface(
                                freezeState = WebViewFreezeState.Frozen(snap, nativeHidden = false),
                                cardBackground = Color(0xFF141820),
                                iconTint = Color.Gray,
                                textColor = Color.White,
                                onSnapshotFrameDrawn = { drawnCallbackCount++ },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (showPalette) {
                            blurActiveSeen = rememberOverlayBlur()
                        }
                        CommandPaletteDialog(
                            state = PolslHubUiState(
                                themePreset = ThemePreset.OBSIDIAN,
                                showCommandPalette = showPalette,
                            ),
                            onDismiss = { showPalette = false },
                            onInspectLesson = {},
                            onSelectCourse = {},
                            onOpenNote = {},
                            onNewNote = {},
                            onOpenGradesTab = {},
                            onSyncAll = {},
                            onOpenOutlookWeb = {},
                            onOpenSettings = {},
                            onToggleScheduleMode = {},
                        )
                    }
                }
            }
        }

        mainClock.advanceTimeByFrame()
        waitForIdle()
        assertTrue(blurActiveSeen, "Desktop Mail freeze-frame overlays must have Haze blur enabled")
        assertTrue(OverlayVisibilityTracker.hasActiveOverlay)
        assertTrue(drawnCallbackCount >= 1, "Snapshot draw callback should fire once the freeze-frame renders")
        assertEquals(
            0,
            onAllNodesWithText("Podgląd poczty jest tymczasowo ukryty, gdy otwarte jest okno lub menu.")
                .fetchSemanticsNodes().size,
            "Placeholder text must not show when a freeze-frame snapshot is active",
        )
        val expectedOutlookSubtitle = if (supportsEmbeddedOutlookWebView) {
            "Poczta studencka @student.polsl.pl"
        } else {
            "Poczta studencka @student.polsl.pl w przeglądarce"
        }
        assertEquals(
            1,
            onAllNodesWithText(expectedOutlookSubtitle).fetchSemanticsNodes().size,
            "CommandPalette Outlook subtitle should match embedded WebView2 capability",
        )
    }

    @Test
    fun timeoutAndFailureUseCachedFallbackSnapshotInsteadOfPlaceholder() {
        val scheduler = FakeScheduler()
        val cached = testBitmap(120, 90)
        var hideCalls = 0

        val timeoutController = WebViewFreezeFrameController(
            captureTimeoutMs = 250L,
            scheduler = scheduler,
            startCapture = { WebViewCaptureAttempt.Async() },
            fallbackCachedSnapshot = { cached },
            onHideNativeWebView = { hideCalls++ },
        )

        timeoutController.onOverlayVisibilityChanged(true)
        assertTrue(timeoutController.state is WebViewFreezeState.Capturing)

        scheduler.advanceBy(250L)
        val frozenFromTimeout = timeoutController.state as? WebViewFreezeState.Frozen
        assertNotNull(frozenFromTimeout, "Timeout should fall back to cached snapshot when available")
        assertSame(cached, frozenFromTimeout.snapshot)
        assertFalse(timeoutController.state.showPlaceholder)
        assertEquals(0, hideCalls)
        timeoutController.onSnapshotDrawn()
        assertEquals(1, hideCalls)

        val failureController = WebViewFreezeFrameController(
            scheduler = scheduler,
            startCapture = { WebViewCaptureAttempt.Immediate(null) },
            fallbackCachedSnapshot = { cached },
            onHideNativeWebView = { hideCalls++ },
        )
        failureController.onOverlayVisibilityChanged(true)
        val frozenFromFailure = failureController.state as? WebViewFreezeState.Frozen
        assertNotNull(frozenFromFailure, "Capture failure should fall back to cached snapshot when available")
        assertSame(cached, frozenFromFailure.snapshot)
        assertFalse(failureController.state.showPlaceholder)
    }
}
