package pl.polslhub.platform.webview2

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import javax.swing.SwingUtilities
import javax.swing.Timer

internal sealed interface WebViewFreezeState {
    /** Native WebView2 is visible; no freeze-frame or placeholder is displayed. */
    data object Visible : WebViewFreezeState

    /**
     * Snapshot capture is in progress after an overlay opened. The native WebView stays visible
     * until either a snapshot is ready or the capture timeout (~50 ms) expires.
     */
    data class Capturing(val requestId: Long) : WebViewFreezeState

    /**
     * Snapshot is drawn in Compose at the exact WebView bounds. [nativeHidden] starts false so
     * the snapshot is on screen first, then transitions to true in the same frame sequence when
     * the native HWND hides.
     */
    data class Frozen(
        val snapshot: ImageBitmap,
        val nativeHidden: Boolean = false,
    ) : WebViewFreezeState

    /** Capture failed, timed out, or WebView was unavailable/minimized -> show placeholder. */
    data object Placeholder : WebViewFreezeState

    /**
     * Overlay closed while [Frozen]: the native WebView is shown first, and [snapshot] remains
     * drawn behind it until the native WebView is visible, then drops to [Visible].
     */
    data class Restoring(val snapshot: ImageBitmap) : WebViewFreezeState

    val activeSnapshot: ImageBitmap?
        get() = when (this) {
            is Frozen -> snapshot
            is Restoring -> snapshot
            Visible, is Capturing, Placeholder -> null
        }

    val showPlaceholder: Boolean
        get() = this is Placeholder

    val hideNativeWebView: Boolean
        get() = (this is Frozen && nativeHidden) || this is Placeholder
}

internal sealed interface WebViewCaptureAttempt {
    data class Immediate(val bitmap: ImageBitmap?) : WebViewCaptureAttempt
    data class Async(val onCancel: () -> Unit = {}) : WebViewCaptureAttempt
}

internal fun interface WebViewSnapshotScheduler {
    fun schedule(delayMs: Long, action: () -> Unit): () -> Unit
}

internal object SwingSnapshotScheduler : WebViewSnapshotScheduler {
    override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
        val delay = delayMs.toInt().coerceAtLeast(1)
        val timer = Timer(delay) { action() }.apply {
            isRepeats = false
        }
        val start = Runnable { timer.start() }
        if (SwingUtilities.isEventDispatchThread()) {
            start.run()
        } else {
            SwingUtilities.invokeLater(start)
        }
        return {
            val stop = Runnable { timer.stop() }
            if (SwingUtilities.isEventDispatchThread()) {
                stop.run()
            } else {
                SwingUtilities.invokeLater(stop)
            }
        }
    }
}

/**
 * Coordinates the freeze-frame lifecycle around overlay open/close transitions so the embedded
 * WebView2 never flashes to a blank frame or placeholder when capture succeeds.
 */
internal class WebViewFreezeFrameController(
    private val captureTimeoutMs: Long = DEFAULT_CAPTURE_TIMEOUT_MS,
    private val restoreGraceMs: Long = DEFAULT_RESTORE_GRACE_MS,
    private val scheduler: WebViewSnapshotScheduler = SwingSnapshotScheduler,
    private val startCapture: (onAsyncResult: (ImageBitmap?) -> Unit) -> WebViewCaptureAttempt,
    private val fallbackCachedSnapshot: () -> ImageBitmap? = { null },
    private val onShowNativeWebView: () -> Unit = {},
    private val onHideNativeWebView: () -> Unit = {},
) {
    companion object {
        const val DEFAULT_CAPTURE_TIMEOUT_MS: Long = 250L
        const val DEFAULT_RESTORE_GRACE_MS: Long = 32L
    }

    var state: WebViewFreezeState by mutableStateOf(WebViewFreezeState.Visible)
        private set

    private var lastOverlayHidden: Boolean = false
    private var nextRequestId: Long = 0L
    private var cancelTimeout: (() -> Unit)? = null
    private var cancelRestore: (() -> Unit)? = null
    private var cancelAsyncCapture: (() -> Unit)? = null

    fun onOverlayVisibilityChanged(hide: Boolean) {
        if (hide == lastOverlayHidden) return
        lastOverlayHidden = hide

        if (hide) {
            cancelRestore?.invoke()
            cancelRestore = null

            when (val current = state) {
                is WebViewFreezeState.Restoring -> {
                    state = WebViewFreezeState.Frozen(snapshot = current.snapshot, nativeHidden = false)
                }

                is WebViewFreezeState.Frozen,
                is WebViewFreezeState.Placeholder,
                is WebViewFreezeState.Capturing -> Unit

                WebViewFreezeState.Visible -> {
                    val reqId = ++nextRequestId
                    state = WebViewFreezeState.Capturing(reqId)
                    val attempt = runCatching {
                        startCapture { bitmap -> completeAsyncCapture(reqId, bitmap) }
                    }.getOrElse {
                        WebViewCaptureAttempt.Immediate(null)
                    }
                    when (attempt) {
                        is WebViewCaptureAttempt.Immediate -> finishCapture(reqId, attempt.bitmap)
                        is WebViewCaptureAttempt.Async -> {
                            cancelAsyncCapture = attempt.onCancel
                            if (state == WebViewFreezeState.Capturing(reqId)) {
                                cancelTimeout = scheduler.schedule(captureTimeoutMs) {
                                    onCaptureTimeout(reqId)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            cancelTimeout?.invoke()
            cancelTimeout = null
            cancelAsyncCapture?.invoke()
            cancelAsyncCapture = null
            nextRequestId++

            when (val current = state) {
                is WebViewFreezeState.Capturing -> {
                    state = WebViewFreezeState.Visible
                }

                is WebViewFreezeState.Frozen -> {
                    state = WebViewFreezeState.Restoring(current.snapshot)
                    onShowNativeWebView()
                    cancelRestore = scheduler.schedule(restoreGraceMs) {
                        onNativeWebViewRestored()
                    }
                }

                WebViewFreezeState.Placeholder -> {
                    state = WebViewFreezeState.Visible
                    onShowNativeWebView()
                }

                is WebViewFreezeState.Restoring,
                WebViewFreezeState.Visible -> Unit
            }
        }
    }

    /**
     * Marks the freeze-frame snapshot as drawn into the Compose surface so the native WebView
     * HWND can hide without flashing.
     */
    fun onSnapshotDrawn() {
        val current = state
        if (current is WebViewFreezeState.Frozen && !current.nativeHidden) {
            state = current.copy(nativeHidden = true)
            onHideNativeWebView()
        }
    }

    /** Drops the snapshot reference once the native WebView is confirmed visible again. */
    fun onNativeWebViewRestored() {
        if (state is WebViewFreezeState.Restoring) {
            cancelRestore?.invoke()
            cancelRestore = null
            state = WebViewFreezeState.Visible
        }
    }

    fun reset() {
        cancelTimeout?.invoke()
        cancelTimeout = null
        cancelRestore?.invoke()
        cancelRestore = null
        cancelAsyncCapture?.invoke()
        cancelAsyncCapture = null
        nextRequestId++
        lastOverlayHidden = false
        state = WebViewFreezeState.Visible
    }

    private fun completeAsyncCapture(reqId: Long, bitmap: ImageBitmap?) {
        if (state != WebViewFreezeState.Capturing(reqId)) {
            return
        }
        cancelTimeout?.invoke()
        cancelTimeout = null
        cancelAsyncCapture = null
        finishCapture(reqId, bitmap)
    }

    private fun onCaptureTimeout(reqId: Long) {
        if (state != WebViewFreezeState.Capturing(reqId)) return
        cancelTimeout = null
        cancelAsyncCapture?.invoke()
        cancelAsyncCapture = null
        nextRequestId++
        val fallback = validFallbackSnapshot()
        if (fallback != null) {
            state = WebViewFreezeState.Frozen(snapshot = fallback, nativeHidden = false)
        } else {
            state = WebViewFreezeState.Placeholder
            onHideNativeWebView()
        }
    }

    private fun finishCapture(reqId: Long, bitmap: ImageBitmap?) {
        if (state != WebViewFreezeState.Capturing(reqId)) return
        val resolved = bitmap?.takeIf { it.width > 0 && it.height > 0 } ?: validFallbackSnapshot()
        if (resolved != null) {
            state = WebViewFreezeState.Frozen(snapshot = resolved, nativeHidden = false)
        } else {
            state = WebViewFreezeState.Placeholder
            onHideNativeWebView()
        }
    }

    private fun validFallbackSnapshot(): ImageBitmap? =
        runCatching { fallbackCachedSnapshot() }.getOrNull()?.takeIf { it.width > 0 && it.height > 0 }
}
