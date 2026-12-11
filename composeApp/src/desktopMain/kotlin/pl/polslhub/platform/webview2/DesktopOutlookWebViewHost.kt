package pl.polslhub.platform.webview2

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import ca.weblite.webview.EditingCommand
import ca.weblite.webview.EmbeddedWebView
import ca.weblite.webview.NavigationCause
import ca.weblite.webview.PopupDisposition
import ca.weblite.webview.WebView
import ca.weblite.webview.WebViewAttachListener
import ca.weblite.webview.WebViewClickCallback
import ca.weblite.webview.WebViewNavigationCallback
import ca.weblite.webview.WebViewPopupCallback
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.AWTEvent
import java.awt.BorderLayout
import java.awt.Canvas
import java.awt.Color
import java.awt.Component
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.AWTEventListener
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.beans.PropertyChangeListener
import javax.swing.JLayeredPane
import javax.swing.JPanel
import javax.swing.MenuSelectionManager
import javax.swing.RootPaneContainer
import javax.swing.SwingUtilities
import javax.swing.Timer

/**
 * Owns a single persistent WebView2 instance per desktop app process so switching away from
 * the Mail tab, opening overlays, minimizing to tray, resizing, or switching themes never
 * destroys or reloads the user's Outlook Web session.
 */
internal object DesktopOutlookWebViewHost {
    private val json = Json { ignoreUnknownKeys = true }

    private val shortcutMaskEx: Int by lazy {
        Toolkit.getDefaultToolkit().menuShortcutKeyMaskEx
    }

    // Lifecycle-only top-frame listener: never reads DOM contents, cookies, tokens, or credentials.
    private const val TOP_FRAME_NAV_LISTENER_JS = """
        (function(){
          if (window !== window.top || window.__polslhubNavHooked) return;
          window.__polslhubNavHooked = true;
          var notify = function(painted) {
            try {
              if (typeof window.__polslhub_nav === 'function') {
                window.__polslhub_nav(JSON.stringify({
                  loading: false,
                  painted: !!painted,
                  canGoBack: !!(window.history && window.history.length > 1)
                }));
              }
            } catch (e) {}
          };
          var notifyAfterPaint = function() {
            if (typeof window.requestAnimationFrame === 'function') {
              window.requestAnimationFrame(function() { notify(true); });
            } else {
              notify(true);
            }
          };
          if (document.readyState === 'complete' || document.readyState === 'interactive') {
            notifyAfterPaint();
          }
          window.addEventListener('DOMContentLoaded', notifyAfterPaint);
          window.addEventListener('load', notifyAfterPaint);
          window.addEventListener('pageshow', notifyAfterPaint);
          window.addEventListener('popstate', function() { notify(true); });
          window.addEventListener('hashchange', function() { notify(true); });
        })();
    """

    private const val FIRST_PAINT_FALLBACK_MS = 2_500
    private const val SNAPSHOT_REFRESH_INTERVAL_MS = 3_000
    private const val SNAPSHOT_MIN_REFRESH_GAP_MS = 600L
    private const val SNAPSHOT_INSTANT_MAX_AGE_MS = 10_000L

    var initFailed: Boolean by mutableStateOf(false)
        private set

    var sessionGeneration: Int by mutableIntStateOf(0)
        private set

    private var embedded: EmbeddedWebView? = null
    private var attachAttempted: Boolean = false
    private var loadedInitialUrl: String? = null
    private var navDepth: Int = 0
    private var canGoBackInternal: Boolean = false
    private var isLoadingInternal: Boolean = true

    private var hostPanel: JPanel? = null
    private var canvas: Canvas? = null
    private var attachedWindow: Window? = null
    private var attachedLayeredPane: JLayeredPane? = null
    private var activeSlot: Component? = null

    private var slotActive: Boolean = false
    private var overlayHidden: Boolean = false
    private var hasCompletedFirstPaint: Boolean = false
    private var backingArgb: Int = 0xFF101010.toInt()
    private var backingColor: Color = Color(0x10, 0x10, 0x10)

    private var cachedSnapshot: ImageBitmap? = null
    private var cachedSnapshotAtMs: Long = 0L
    private var backgroundCaptureInFlight: Boolean = false
    private var cancelBackgroundCapture: (() -> Unit)? = null
    private var snapshotRefreshTimer: Timer? = null
    private var firstPaintFallbackTimer: Timer? = null

    private var onLoadingChangedCb: ((Boolean) -> Unit)? = null
    private var onCanGoBackChangedCb: ((Boolean) -> Unit)? = null
    private var onExternalUrlCb: ((String) -> Unit)? = null

    private var loadingFallbackTimer: Timer? = null
    private var globalMouseListener: AWTEventListener? = null
    private var focusOwnerListener: PropertyChangeListener? = null
    private var editingShortcutDispatcher: KeyEventDispatcher? = null
    private var windowCloseListener: WindowAdapter? = null

    @Volatile
    private var disposedProcess: Boolean = false

    fun updateCallbacks(
        onLoadingChanged: (Boolean) -> Unit,
        onCanGoBackChanged: (Boolean) -> Unit,
        onExternalUrl: (String) -> Unit,
    ) {
        onLoadingChangedCb = onLoadingChanged
        onCanGoBackChangedCb = onCanGoBackChanged
        onExternalUrlCb = onExternalUrl
        onLoadingChanged(isLoadingInternal)
        onCanGoBackChanged(canGoBackInternal)
    }

    fun updateThemeBackground(argb: Int) {
        backingArgb = argb
        val color = Color(argb, false)
        backingColor = color
        WebView2Environment.configureDefaultBackgroundColor(argb)
        runOnEdt {
            hostPanel?.background = color
            canvas?.background = color
        }
    }

    fun getCachedSnapshot(): ImageBitmap? = cachedSnapshot

    fun attachSlot(
        slot: Component,
        initialUrl: String,
        hideForOverlay: Boolean,
    ) {
        runOnEdt {
            if (disposedProcess) return@runOnEdt
            activeSlot = slot
            slotActive = true
            overlayHidden = hideForOverlay
            ensureAttachedToWindowOf(slot, initialUrl)
            syncVisibilityAndBounds(initialUrl)
        }
    }

    fun updateSlotVisibility(
        slot: Component,
        initialUrl: String,
        hideForOverlay: Boolean,
        onNativeShown: (() -> Unit)? = null,
    ) {
        runOnEdt {
            if (disposedProcess || activeSlot !== slot) return@runOnEdt
            overlayHidden = hideForOverlay
            // Showing: reveal the interop group first (slot.isShowing depends on it).
            if (!hideForOverlay) applyInteropContainerState(slot, hide = false)
            ensureAttachedToWindowOf(slot, initialUrl)
            val shown = syncVisibilityAndBounds(initialUrl)
            // Hiding: the heavyweight host is already hidden above; now drop the gray interop box.
            if (hideForOverlay) applyInteropContainerState(slot, hide = true)
            if (shown) {
                onNativeShown?.invoke()
            }
        }
    }

    /**
     * Compose's `SwingInteropViewGroup` (the parent of the slot) is an OPAQUE JPanel with the
     * default Swing background (#EEEEEE) that sits above the Skia layer. While the native WebView
     * is replaced by a freeze-frame (or another tab) it must be hidden, otherwise it paints a flat
     * light-gray box over the Compose content. Visible state: non-opaque + theme coloured.
     */
    private fun applyInteropContainerState(slot: Component, hide: Boolean) {
        val group = slot.parent as? javax.swing.JComponent ?: return
        group.isOpaque = false
        group.background = backingColor
        if (hide) {
            if (group.isVisible) {
                group.isVisible = false
                // The Skia layer underneath is a native surface: Swing cannot repaint it, so ask
                // Skia for a new frame right away (otherwise the uncovered area stays blank).
                SwingUtilities.getWindowAncestor(group)?.let { requestSkiaRedraw(it) }
            }
        } else if (!group.isVisible) {
            group.isVisible = true
            group.revalidate()
            group.repaint()
        }
    }

    private fun requestSkiaRedraw(root: java.awt.Container) {
        for (child in root.components) {
            if (child is org.jetbrains.skiko.SkiaLayer) {
                child.needRedraw()
                return
            }
            if (child is java.awt.Container) requestSkiaRedraw(child)
        }
    }

    fun captureFreezeFrame(
        slot: Component,
        onAsyncResult: (ImageBitmap?) -> Unit,
    ): WebViewCaptureAttempt {
        if (!SwingUtilities.isEventDispatchThread() || disposedProcess || activeSlot !== slot) {
            return WebViewCaptureAttempt.Immediate(cachedSnapshot)
        }
        runCatching { embedded?.releaseNativeFocus() }

        val existing = cachedSnapshot
        val ageMs = System.currentTimeMillis() - cachedSnapshotAtMs
        if (existing != null && existing.width > 0 && existing.height > 0 && ageMs <= SNAPSHOT_INSTANT_MAX_AGE_MS) {
            return WebViewCaptureAttempt.Immediate(existing)
        }

        return WebViewSnapshotCapturer.startCapture(
            peer = embedded,
            window = attachedWindow ?: SwingUtilities.getWindowAncestor(slot),
            awtCanvas = canvas,
            onAsyncResult = { bitmap ->
                if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
                    cachedSnapshot = bitmap
                    cachedSnapshotAtMs = System.currentTimeMillis()
                }
                onAsyncResult(bitmap)
            },
        )
    }

    fun releaseFocusForOverlay(slot: Component) {
        runOnEdt {
            if (disposedProcess || activeSlot !== slot) return@runOnEdt
            runCatching { embedded?.releaseNativeFocus() }
        }
    }

    fun detachSlot(slot: Component) {
        runOnEdt {
            if (activeSlot !== slot) return@runOnEdt
            applyInteropContainerState(slot, hide = true)
            activeSlot = null
            slotActive = false
            // Do not hide the native host in the same instant the tab content is swapped: the
            // replacement Compose frame has not been presented yet and the uncovered area would
            // flash white. Keep the last page on screen for a few frames, then hide it
            // (unless a slot has been attached again in the meantime).
            val ticket = ++detachTicket
            val timer = javax.swing.Timer(DETACH_HIDE_DELAY_MS) {
                if (ticket == detachTicket && activeSlot == null) hideHostPanel()
            }
            timer.isRepeats = false
            timer.start()
        }
    }

    private var detachTicket = 0
    private const val DETACH_HIDE_DELAY_MS = 140

    fun reload() {
        runOnEdt {
            val e = embedded ?: return@runOnEdt
            setLoading(true)
            runCatching { e.eval("window.location.reload()") }
                .onFailure { setLoading(false) }
        }
    }

    fun goBack() {
        runOnEdt {
            val e = embedded ?: return@runOnEdt
            if (navDepth > 0) navDepth--
            updateCanGoBack(navDepth > 0)
            runCatching { e.eval("window.history.back()") }
        }
    }

    fun navigate(url: String) {
        runOnEdt {
            val e = embedded ?: return@runOnEdt
            setLoading(true)
            loadedInitialUrl = url
            runCatching { e.navigate(url) }
                .onFailure { setLoading(false) }
        }
    }

    /**
     * Disposes any active WebView2 instance, deletes `%LOCALAPPDATA%\PolslHub\webview2`,
     * and bumps [sessionGeneration] so an open Mail tab starts fresh on the sign-in page.
     */
    fun clearSessionAndReset() {
        runOnEdtAndWaitBestEffort {
            disposePeerOnly()
            navDepth = 0
            canGoBackInternal = false
            isLoadingInternal = true
            initFailed = false
            loadedInitialUrl = null
            attachAttempted = false
        }
        WebView2Environment.clearUserDataDir()
        runOnEdt {
            sessionGeneration++
        }
    }

    fun dispose() {
        disposedProcess = true
        runOnEdtAndWaitBestEffort {
            disposePeerOnly()
            uninstallAwtHooks()
        }
    }

    private fun ensureAttachedToWindowOf(slot: Component, initialUrl: String) {
        val window = SwingUtilities.getWindowAncestor(slot) ?: return
        val rootPane = (window as? RootPaneContainer)?.rootPane ?: return
        val layeredPane = rootPane.layeredPane ?: return

        if (attachedWindow !== window || attachedLayeredPane !== layeredPane) {
            // Re-mounting onto a new Window requires recreating the native child peer safely.
            disposePeerOnly()
            uninstallWindowListener()
            attachedWindow = window
            attachedLayeredPane = layeredPane
            val wl = object : WindowAdapter() {
                override fun windowClosed(e: WindowEvent?) {
                    if (attachedWindow === window) {
                        disposePeerOnly()
                        uninstallAwtHooks()
                        attachedWindow = null
                        attachedLayeredPane = null
                    }
                }
            }
            windowCloseListener = wl
            window.addWindowListener(wl)
        }

        val panel = hostPanel ?: JPanel(BorderLayout()).apply {
            isOpaque = true
            background = backingColor
            isVisible = false
            hostPanel = this
        }
        val awtCanvas = canvas ?: object : Canvas() {
            override fun paint(g: java.awt.Graphics) {
                super.paint(g)
                if (!attachAttempted && isDisplayable && !initFailed && slotActive && !overlayHidden) {
                    attachPeer(this, loadedInitialUrl ?: initialUrl)
                }
            }

            override fun update(g: java.awt.Graphics) {
                paint(g)
            }
        }.apply {
            background = backingColor
            addMouseListener(
                object : MouseAdapter() {
                    override fun mouseExited(e: MouseEvent?) {
                        scheduleBackgroundSnapshotRefresh(force = false)
                    }
                },
            )
            canvas = this
            panel.add(this, BorderLayout.CENTER)
        }

        if (panel.parent !== layeredPane) {
            layeredPane.add(panel, JLayeredPane.PALETTE_LAYER)
        }
        installAwtHooksIfNeeded()
        if (loadedInitialUrl == null) {
            loadedInitialUrl = initialUrl
        }
    }

    private fun syncVisibilityAndBounds(initialUrl: String): Boolean {
        val slot = activeSlot
        val panel = hostPanel
        val layeredPane = attachedLayeredPane
        val awtCanvas = canvas

        val shouldShow = slot != null &&
            panel != null &&
            layeredPane != null &&
            slotActive &&
            !overlayHidden &&
            !initFailed &&
            slot.isShowing &&
            slot.width > 1 &&
            slot.height > 1

        if (!shouldShow) {
            hideHostPanel()
            return false
        }
        val activeSlotRef = slot ?: return false
        val activePanel = panel ?: return false
        val activeLayeredPane = layeredPane ?: return false

        val targetBounds = SwingUtilities.convertRectangle(
            activeSlotRef,
            Rectangle(0, 0, activeSlotRef.width, activeSlotRef.height),
            activeLayeredPane,
        )
        if (activePanel.bounds != targetBounds) {
            activePanel.bounds = targetBounds
            activePanel.validate()
        }
        if (awtCanvas != null && !attachAttempted && awtCanvas.isDisplayable) {
            attachPeer(awtCanvas, loadedInitialUrl ?: initialUrl)
        }
        if (!hasCompletedFirstPaint) {
            // Keep the native HWND and backing panel hidden until first navigation/paint completes
            // so WebView2 never flashes white on initial load.
            if (activePanel.isVisible) {
                activePanel.isVisible = false
            }
            embedded?.let { peer ->
                runCatching {
                    sizeNative(peer)
                    peer.setVisible(false)
                }
            }
            return false
        }
        if (!activePanel.isVisible) {
            activePanel.isVisible = true
        }
        if (awtCanvas != null && !awtCanvas.isVisible) {
            awtCanvas.isVisible = true
        }
        embedded?.let { peer ->
            runCatching {
                sizeNative(peer)
                peer.setVisible(true)
            }
        }
        ensureSnapshotRefreshTimerRunning()
        return true
    }

    private fun hideHostPanel() {
        stopSnapshotRefreshTimer()
        embedded?.let { peer ->
            runCatching { peer.releaseNativeFocus() }
            runCatching { peer.setVisible(false) }
        }
        // The WebView2 peer is hidden right away, but the opaque (theme coloured) backing panel
        // stays for a few frames: hiding both in the same instant lets Win32/Swing expose a
        // white one-frame flash before Skia repaints the freeze-frame underneath.
        hostPanel?.let { panel ->
            if (panel.isVisible && !panelHidePending) {
                panelHidePending = true
                val t = javax.swing.Timer(PANEL_HIDE_DELAY_MS) {
                    panelHidePending = false
                    if (!(slotActive && !overlayHidden) && panel.isVisible) panel.isVisible = false
                }
                t.isRepeats = false
                t.start()
            }
        }
    }

    private var panelHidePending = false
    private const val PANEL_HIDE_DELAY_MS = 100

    private fun attachPeer(awtCanvas: Canvas, url: String) {
        if (attachAttempted || initFailed || disposedProcess) return
        attachAttempted = true
        runCatching {
            WebView2Environment.configureUserDataFolder()
            WebView2Environment.configureDefaultBackgroundColor(backingArgb)
            val peer = EmbeddedWebView.attach(awtCanvas, false, false)
            embedded = peer

            peer.addOnBeforeLoad(TOP_FRAME_NAV_LISTENER_JS)
            peer.addJavascriptCallback(
                "__polslhub_nav",
                WebView.JavascriptCallback { rawArg ->
                    SwingUtilities.invokeLater {
                        handleNavLifecycleMessage(rawArg)
                    }
                },
            )

            peer.setNavigationCallback(
                WebViewNavigationCallback { navUrl, currentUrl, causeOrdinal ->
                    handleNavigationRequested(
                        navUrl = navUrl.orEmpty(),
                        currentUrl = currentUrl.orEmpty(),
                        causeOrdinal = causeOrdinal,
                    )
                },
            )

            peer.setPopupCallback(
                object : WebViewPopupCallback {
                    override fun onPopupRequested(
                        targetUrl: String?,
                        targetName: String?,
                        userGesture: Boolean,
                        width: Int,
                        height: Int,
                        pageUrl: String?,
                    ): Boolean = handlePopupRequested(targetUrl.orEmpty())

                    override fun onPopupDisposition(
                        targetUrl: String?,
                        targetName: String?,
                        userGesture: Boolean,
                        width: Int,
                        height: Int,
                        pageUrl: String?,
                    ): Int = PopupDisposition.BLOCK.ordinal

                    override fun onPopupAdoptable(
                        popupId: Long,
                        targetUrl: String?,
                        targetName: String?,
                        userGesture: Boolean,
                        width: Int,
                        height: Int,
                        pageUrl: String?,
                    ) = Unit

                    override fun onPopupOpened(
                        popupId: Long,
                        targetUrl: String?,
                        targetName: String?,
                        userGesture: Boolean,
                        width: Int,
                        height: Int,
                        pageUrl: String?,
                    ) = Unit

                    override fun onPopupClosed(
                        popupId: Long,
                        targetUrl: String?,
                        pageUrl: String?,
                    ) = Unit
                },
            )

            peer.setClickCallback(
                WebViewClickCallback {
                    SwingUtilities.invokeLater {
                        MenuSelectionManager.defaultManager().clearSelectedPath()
                    }
                },
            )

            peer.addOnAttachComplete(
                object : WebViewAttachListener {
                    override fun onAttached(webView: EmbeddedWebView) {
                        sizeNative(webView)
                        val visibleNow = hasCompletedFirstPaint &&
                            slotActive &&
                            !overlayHidden &&
                            hostPanel?.isShowing == true
                        runCatching { webView.setVisible(visibleNow) }
                    }

                    override fun onAttachFailed(webView: EmbeddedWebView, cause: Throwable?) {
                        initFailed = true
                        setLoading(false)
                        disposePeerOnly()
                    }
                },
            )

            setLoading(true)
            loadedInitialUrl = url
            startFirstPaintFallbackTimer()
            peer.setVisible(false)
            sizeNative(peer)
            peer.navigate(url)
        }.onFailure {
            initFailed = true
            setLoading(false)
            disposePeerOnly()
        }
    }

    private fun sizeNative(peer: EmbeddedWebView) {
        val awtCanvas = canvas ?: return
        val w = awtCanvas.width
        val h = awtCanvas.height
        if (w <= 0 || h <= 0) return
        val window = SwingUtilities.getWindowAncestor(awtCanvas)
        var x = 0
        var y = 0
        if (window != null) {
            val inWindow: Point = SwingUtilities.convertPoint(awtCanvas, 0, 0, window)
            val insets = window.insets
            x = inWindow.x - insets.left
            y = inWindow.y - insets.top
        }
        runCatching { peer.setBounds(x, y, w, h) }
    }

    private fun handleNavigationRequested(
        navUrl: String,
        currentUrl: String,
        causeOrdinal: Int,
    ): Boolean {
        return when (classifyOutlookNavigation(navUrl, isPopup = false)) {
            OutlookNavigationAction.ALLOW_INTERNAL -> {
                val isHttp = navUrl.startsWith("http://", ignoreCase = true) ||
                    navUrl.startsWith("https://", ignoreCase = true)
                if (isHttp) {
                    val cause = NavigationCause.entries.getOrElse(causeOrdinal) { NavigationCause.OTHER }
                    SwingUtilities.invokeLater {
                        if (cause == NavigationCause.LINK ||
                            cause == NavigationCause.FORM ||
                            cause == NavigationCause.RELOAD ||
                            (cause == NavigationCause.OTHER && navUrl != currentUrl)
                        ) {
                            setLoading(true)
                        }
                        if (cause != NavigationCause.RELOAD &&
                            cause != NavigationCause.REDIRECT &&
                            cause != NavigationCause.BACK_FORWARD &&
                            currentUrl.isNotBlank() &&
                            currentUrl != "about:blank" &&
                            navUrl != currentUrl
                        ) {
                            navDepth++
                            updateCanGoBack(true)
                        }
                    }
                }
                true
            }

            OutlookNavigationAction.BLOCK_SILENT -> false

            OutlookNavigationAction.OPEN_EXTERNAL -> {
                SwingUtilities.invokeLater {
                    setLoading(false)
                    onExternalUrlCb?.invoke(navUrl)
                }
                false
            }
        }
    }

    private fun handlePopupRequested(targetUrl: String): Boolean {
        when (classifyOutlookNavigation(targetUrl, isPopup = true)) {
            OutlookNavigationAction.ALLOW_INTERNAL -> {
                SwingUtilities.invokeLater {
                    val peer = embedded ?: return@invokeLater
                    setLoading(true)
                    navDepth++
                    updateCanGoBack(true)
                    runCatching { peer.navigate(targetUrl) }
                        .onFailure { setLoading(false) }
                }
            }

            OutlookNavigationAction.OPEN_EXTERNAL -> {
                SwingUtilities.invokeLater {
                    onExternalUrlCb?.invoke(targetUrl)
                }
            }

            OutlookNavigationAction.BLOCK_SILENT -> Unit
        }
        return false
    }

    private fun handleNavLifecycleMessage(rawArg: String?) {
        if (rawArg.isNullOrBlank()) return
        runCatching {
            val obj = json.parseToJsonElement(rawArg).jsonObject
            val loading = obj["loading"]?.jsonPrimitive?.booleanOrNull ?: false
            val painted = obj["painted"]?.jsonPrimitive?.booleanOrNull ?: !loading
            val historyCanGoBack = obj["canGoBack"]?.jsonPrimitive?.booleanOrNull ?: false
            setLoading(loading)
            updateCanGoBack(historyCanGoBack && navDepth > 0)
            if (painted || !loading) {
                markFirstPaintReady()
                scheduleBackgroundSnapshotRefresh(force = true)
            }
        }
    }

    private fun startFirstPaintFallbackTimer() {
        firstPaintFallbackTimer?.stop()
        firstPaintFallbackTimer = Timer(FIRST_PAINT_FALLBACK_MS) {
            markFirstPaintReady()
        }.apply {
            isRepeats = false
            start()
        }
    }

    private fun markFirstPaintReady() {
        firstPaintFallbackTimer?.stop()
        firstPaintFallbackTimer = null
        if (hasCompletedFirstPaint) return
        hasCompletedFirstPaint = true
        val url = loadedInitialUrl.orEmpty()
        if (url.isNotEmpty()) {
            syncVisibilityAndBounds(url)
        }
        Timer(150) {
            scheduleBackgroundSnapshotRefresh(force = true)
        }.apply {
            isRepeats = false
            start()
        }
    }

    private fun ensureSnapshotRefreshTimerRunning() {
        if (snapshotRefreshTimer != null) return
        snapshotRefreshTimer = Timer(SNAPSHOT_REFRESH_INTERVAL_MS) {
            scheduleBackgroundSnapshotRefresh(force = false)
        }.apply {
            isRepeats = true
            start()
        }
    }

    private fun stopSnapshotRefreshTimer() {
        snapshotRefreshTimer?.stop()
        snapshotRefreshTimer = null
    }

    private fun scheduleBackgroundSnapshotRefresh(force: Boolean) {
        runOnEdt {
            if (disposedProcess || !slotActive || overlayHidden || !hasCompletedFirstPaint) return@runOnEdt
            if (backgroundCaptureInFlight) return@runOnEdt
            val peer = embedded ?: return@runOnEdt
            val panel = hostPanel ?: return@runOnEdt
            val awtCanvas = canvas ?: return@runOnEdt
            if (!panel.isShowing || !awtCanvas.isShowing || awtCanvas.width <= 1 || awtCanvas.height <= 1) {
                return@runOnEdt
            }
            val now = System.currentTimeMillis()
            if (!force && now - cachedSnapshotAtMs < SNAPSHOT_MIN_REFRESH_GAP_MS) {
                return@runOnEdt
            }
            backgroundCaptureInFlight = true
            val cancel = WebViewSnapshotCapturer.capturePreviewAsync(peer) { bitmap ->
                backgroundCaptureInFlight = false
                cancelBackgroundCapture = null
                if (bitmap != null && bitmap.width > 0 && bitmap.height > 0 && !disposedProcess) {
                    cachedSnapshot = bitmap
                    cachedSnapshotAtMs = System.currentTimeMillis()
                }
            }
            if (cancel != null) {
                cancelBackgroundCapture = cancel
            } else {
                backgroundCaptureInFlight = false
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        isLoadingInternal = loading
        onLoadingChangedCb?.invoke(loading)
        loadingFallbackTimer?.stop()
        if (loading) {
            val timer = Timer(5_000) {
                if (isLoadingInternal) {
                    isLoadingInternal = false
                    onLoadingChangedCb?.invoke(false)
                }
            }.apply {
                isRepeats = false
                start()
            }
            loadingFallbackTimer = timer
        }
    }

    private fun updateCanGoBack(canGoBack: Boolean) {
        canGoBackInternal = canGoBack
        onCanGoBackChangedCb?.invoke(canGoBack)
    }

    private fun installAwtHooksIfNeeded() {
        if (globalMouseListener == null) {
            val listener = AWTEventListener { event ->
                if (event.id == MouseEvent.MOUSE_PRESSED && event is MouseEvent) {
                    val peer = embedded ?: return@AWTEventListener
                    val panel = hostPanel ?: return@AWTEventListener
                    if (!panel.isShowing) return@AWTEventListener
                    val src = event.source as? Component ?: return@AWTEventListener
                    if (src === panel || SwingUtilities.isDescendingFrom(src, panel)) return@AWTEventListener
                    val myWin = SwingUtilities.getWindowAncestor(panel)
                    val targetWin = SwingUtilities.getWindowAncestor(src)
                    if (myWin != null && targetWin === myWin) {
                        runCatching { peer.releaseNativeFocus() }
                        scheduleBackgroundSnapshotRefresh(force = false)
                    }
                }
            }
            globalMouseListener = listener
            runCatching {
                Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.MOUSE_EVENT_MASK)
            }
        }

        if (focusOwnerListener == null) {
            val propListener = PropertyChangeListener { evt ->
                val peer = embedded ?: return@PropertyChangeListener
                val panel = hostPanel ?: return@PropertyChangeListener
                if (!panel.isShowing) return@PropertyChangeListener
                val owner = evt.newValue as? Component ?: return@PropertyChangeListener
                if (owner === panel || SwingUtilities.isDescendingFrom(owner, panel)) return@PropertyChangeListener
                val myWin = SwingUtilities.getWindowAncestor(panel)
                val ownerWin = SwingUtilities.getWindowAncestor(owner)
                if (myWin != null && ownerWin === myWin) {
                    runCatching { peer.releaseNativeFocus() }
                }
            }
            focusOwnerListener = propListener
            runCatching {
                KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    .addPropertyChangeListener("focusOwner", propListener)
            }
        }

        if (editingShortcutDispatcher == null) {
            val dispatcher = KeyEventDispatcher { e ->
                if (e.id != KeyEvent.KEY_PRESSED) return@KeyEventDispatcher false
                if ((e.modifiersEx and shortcutMaskEx) != shortcutMaskEx) return@KeyEventDispatcher false
                val peer = embedded ?: return@KeyEventDispatcher false
                val panel = hostPanel ?: return@KeyEventDispatcher false
                if (!panel.isShowing) return@KeyEventDispatcher false
                val win = SwingUtilities.getWindowAncestor(panel)
                if (win == null || !win.isFocused) return@KeyEventDispatcher false
                val focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner
                val focusInWebView = focusOwner != null &&
                    (focusOwner === panel || SwingUtilities.isDescendingFrom(focusOwner, panel))
                if (!focusInWebView) return@KeyEventDispatcher false
                val cmd = when (e.keyCode) {
                    KeyEvent.VK_C -> EditingCommand.COPY
                    KeyEvent.VK_V -> EditingCommand.PASTE
                    KeyEvent.VK_X -> EditingCommand.CUT
                    KeyEvent.VK_A -> EditingCommand.SELECT_ALL
                    else -> return@KeyEventDispatcher false
                }
                runCatching { peer.executeEditingCommand(cmd) }
                true
            }
            editingShortcutDispatcher = dispatcher
            runCatching {
                KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    .addKeyEventDispatcher(dispatcher)
            }
        }
    }

    private fun uninstallAwtHooks() {
        globalMouseListener?.let { listener ->
            runCatching { Toolkit.getDefaultToolkit().removeAWTEventListener(listener) }
            globalMouseListener = null
        }
        focusOwnerListener?.let { listener ->
            runCatching {
                KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    .removePropertyChangeListener("focusOwner", listener)
            }
            focusOwnerListener = null
        }
        editingShortcutDispatcher?.let { dispatcher ->
            runCatching {
                KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    .removeKeyEventDispatcher(dispatcher)
            }
            editingShortcutDispatcher = null
        }
        uninstallWindowListener()
    }

    private fun uninstallWindowListener() {
        val win = attachedWindow
        val wl = windowCloseListener
        if (win != null && wl != null) {
            runCatching { win.removeWindowListener(wl) }
        }
        windowCloseListener = null
    }

    private fun disposePeerOnly() {
        loadingFallbackTimer?.stop()
        loadingFallbackTimer = null
        firstPaintFallbackTimer?.stop()
        firstPaintFallbackTimer = null
        stopSnapshotRefreshTimer()
        cancelBackgroundCapture?.invoke()
        cancelBackgroundCapture = null
        backgroundCaptureInFlight = false
        cachedSnapshot = null
        cachedSnapshotAtMs = 0L
        hasCompletedFirstPaint = false
        embedded?.let { peer ->
            embedded = null
            runCatching { peer.releaseNativeFocus() }
            runCatching { peer.dispose() }
        }
        hostPanel?.let { panel ->
            panel.isVisible = false
            panel.removeAll()
            panel.parent?.let { parent ->
                parent.remove(panel)
                parent.repaint()
            }
        }
        hostPanel = null
        canvas = null
        attachAttempted = false
    }

    private fun runOnEdt(block: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) {
            block()
        } else {
            SwingUtilities.invokeLater(block)
        }
    }

    private fun runOnEdtAndWaitBestEffort(block: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) {
            block()
        } else {
            runCatching { SwingUtilities.invokeAndWait(block) }
                .onFailure { SwingUtilities.invokeLater(block) }
        }
    }
}
