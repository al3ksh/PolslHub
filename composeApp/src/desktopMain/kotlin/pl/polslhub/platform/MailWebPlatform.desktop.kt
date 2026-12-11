package pl.polslhub.platform

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.polslhub.platform.webview2.DesktopOutlookWebViewHost
import pl.polslhub.platform.webview2.WebView2Environment
import pl.polslhub.platform.webview2.WebViewCaptureAttempt
import pl.polslhub.platform.webview2.WebViewFreezeFrameController
import pl.polslhub.platform.webview2.WebViewFreezeState
import pl.polslhub.platform.webview2.isAllowedOutlookAppUrl as policyIsAllowedOutlookAppUrl
import pl.polslhub.ui.components.rememberShouldHideHeavyweightWebView
import pl.polslhub.ui.theme.LocalPolslColors
import java.awt.GraphicsEnvironment
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.HierarchyBoundsAdapter
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import java.io.File
import javax.swing.JPanel
import javax.swing.SwingUtilities

actual val supportsEmbeddedOutlookWebView: Boolean by lazy {
    val available = WebView2Environment.isRuntimeAvailable()
    if (!available && OutlookWebViewSession.fallbackNotice == null) {
        OutlookWebViewSession.fallbackNotice = desktopFallbackNoticeText()
    }
    available
}

internal fun desktopFallbackNoticeText(): String =
    if (!WebView2Environment.isWindowsOs()) {
        "Wbudowany podgląd poczty wymaga środowiska WebView2 na Windows — możesz otworzyć Outlooka w osobnym oknie lub przeglądarce."
    } else {
        "Nie wykryto środowiska Microsoft Edge WebView2 — otwórz Outlooka w osobnym oknie lub przeglądarce."
    }

@Composable
actual fun EmbeddedOutlookWebView(
    url: String,
    reloadTrigger: Int,
    backTrigger: Int,
    modifier: Modifier,
    onLoadingChanged: (Boolean) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onExternalUrl: (String) -> Unit,
) {
    val colors = LocalPolslColors.current
    val latestOnLoadingChanged by rememberUpdatedState(onLoadingChanged)
    val latestOnCanGoBackChanged by rememberUpdatedState(onCanGoBackChanged)
    val latestOnExternalUrl by rememberUpdatedState(onExternalUrl)
    val hideForOverlay = rememberShouldHideHeavyweightWebView()
    val latestUrl by rememberUpdatedState(url)
    val sessionGeneration = DesktopOutlookWebViewHost.sessionGeneration

    if (DesktopOutlookWebViewHost.initFailed) {
        LaunchedEffect(Unit) {
            OutlookWebViewSession.isRuntimeInitFailed = true
            OutlookWebViewSession.fallbackNotice =
                "Nie udało się uruchomić wbudowanego widoku WebView2 — otwórz Outlooka w osobnym oknie lub przeglądarce."
        }
    }

    if (GraphicsEnvironment.isHeadless() ||
        !supportsEmbeddedOutlookWebView ||
        DesktopOutlookWebViewHost.initFailed ||
        !hasSwingInteropContainer()
    ) {
        Box(
            modifier = modifier
                .background(colors.surfaceCard)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (hideForOverlay) {
                OverlayHiddenPlaceholder(
                    iconTint = colors.textTertiary,
                    textColor = colors.textSecondary,
                )
            }
        }
        return
    }

    DisposableEffect(Unit) {
        DesktopOutlookWebViewHost.updateCallbacks(
            onLoadingChanged = { latestOnLoadingChanged(it) },
            onCanGoBackChanged = { latestOnCanGoBackChanged(it) },
            onExternalUrl = { latestOnExternalUrl(it) },
        )
        onDispose { }
    }

    // Apply theme surface color synchronously before attachSlot/attachPeer so
    // WEBVIEW2_DEFAULT_BACKGROUND_COLOR is already configured before WebView2 initializes.
    remember(colors.surfaceCard) {
        DesktopOutlookWebViewHost.updateThemeBackground(colors.surfaceCard.toArgb())
        colors.surfaceCard
    }

    LaunchedEffect(colors.surfaceCard) {
        DesktopOutlookWebViewHost.updateThemeBackground(colors.surfaceCard.toArgb())
    }

    var lastHandledReload by remember { mutableIntStateOf(reloadTrigger) }
    var lastHandledBack by remember { mutableIntStateOf(backTrigger) }

    LaunchedEffect(reloadTrigger) {
        if (reloadTrigger != lastHandledReload) {
            lastHandledReload = reloadTrigger
            DesktopOutlookWebViewHost.reload()
        }
    }

    LaunchedEffect(backTrigger) {
        if (backTrigger != lastHandledBack) {
            lastHandledBack = backTrigger
            DesktopOutlookWebViewHost.goBack()
        }
    }

    val slotPanelHolder = remember(sessionGeneration) { arrayOfNulls<JPanel>(1) }
    var slotLaidOut by remember(sessionGeneration) { mutableStateOf(false) }
    val latestSlotLaidOut by rememberUpdatedState(slotLaidOut)
    val freezeController = remember(sessionGeneration) {
        WebViewFreezeFrameController(
            startCapture = { onAsyncResult ->
                val panel = slotPanelHolder[0]
                if (panel == null) {
                    WebViewCaptureAttempt.Immediate(null)
                } else {
                    DesktopOutlookWebViewHost.captureFreezeFrame(panel, onAsyncResult)
                }
            },
            fallbackCachedSnapshot = { DesktopOutlookWebViewHost.getCachedSnapshot() },
            onShowNativeWebView = {
                val panel = slotPanelHolder[0] ?: return@WebViewFreezeFrameController
                DesktopOutlookWebViewHost.updateSlotVisibility(
                    slot = panel,
                    initialUrl = latestUrl,
                    hideForOverlay = !latestSlotLaidOut,
                )
            },
            onHideNativeWebView = {
                val panel = slotPanelHolder[0] ?: return@WebViewFreezeFrameController
                DesktopOutlookWebViewHost.updateSlotVisibility(
                    slot = panel,
                    initialUrl = latestUrl,
                    hideForOverlay = true,
                )
            },
        )
    }
    val freezeState = freezeController.state
    val hideNativeWebView = freezeState.hideNativeWebView
    val effectiveHideNative = hideNativeWebView || !slotLaidOut
    val latestHideNativeWebView by rememberUpdatedState(effectiveHideNative)

    val slotPanel = remember(sessionGeneration) {
        JPanel().apply {
            isOpaque = false
            layout = null
            addComponentListener(
                object : ComponentAdapter() {
                    override fun componentResized(e: ComponentEvent?) {
                        DesktopOutlookWebViewHost.updateSlotVisibility(this@apply, latestUrl, latestHideNativeWebView)
                    }

                    override fun componentMoved(e: ComponentEvent?) {
                        DesktopOutlookWebViewHost.updateSlotVisibility(this@apply, latestUrl, latestHideNativeWebView)
                    }
                },
            )
            addHierarchyBoundsListener(
                object : HierarchyBoundsAdapter() {
                    override fun ancestorMoved(e: HierarchyEvent?) {
                        DesktopOutlookWebViewHost.updateSlotVisibility(this@apply, latestUrl, latestHideNativeWebView)
                    }

                    override fun ancestorResized(e: HierarchyEvent?) {
                        DesktopOutlookWebViewHost.updateSlotVisibility(this@apply, latestUrl, latestHideNativeWebView)
                    }
                },
            )
            addHierarchyListener(
                HierarchyListener { e ->
                    if ((e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong()) != 0L) {
                        if (isShowing) {
                            DesktopOutlookWebViewHost.attachSlot(this@apply, latestUrl, latestHideNativeWebView)
                        } else {
                            DesktopOutlookWebViewHost.updateSlotVisibility(this@apply, latestUrl, latestHideNativeWebView)
                        }
                    }
                },
            )
        }.also { slotPanelHolder[0] = it }
    }

    DisposableEffect(slotPanel) {
        DesktopOutlookWebViewHost.attachSlot(slotPanel, latestUrl, latestHideNativeWebView)
        onDispose {
            DesktopOutlookWebViewHost.detachSlot(slotPanel)
            freezeController.reset()
        }
    }

    LaunchedEffect(freezeController, hideForOverlay) {
        freezeController.onOverlayVisibilityChanged(hideForOverlay)
    }

    LaunchedEffect(slotPanel, effectiveHideNative, url, sessionGeneration) {
        DesktopOutlookWebViewHost.updateSlotVisibility(slotPanel, url, effectiveHideNative)
    }

    if (freezeState is WebViewFreezeState.Frozen && !freezeState.nativeHidden) {
        LaunchedEffect(freezeState) {
            // Hide the native WebView only after Skia has really presented the snapshot (a few
            // frames), otherwise the uncovered area flashes white for one frame.
            repeat(3) { withFrameNanos { } }
            kotlinx.coroutines.delay(60)
            freezeController.onSnapshotDrawn()
        }
    } else if (freezeState is WebViewFreezeState.Restoring) {
        LaunchedEffect(freezeState) {
            withFrameNanos { }
            withFrameNanos { }
            freezeController.onNativeWebViewRestored()
        }
    }

    Box(
        modifier = modifier
            .background(colors.surfaceCard)
            .onGloballyPositioned { coords ->
                if (!slotLaidOut && coords.size.width > 1 && coords.size.height > 1) {
                    slotLaidOut = true
                }
            },
    ) {
        // While the freeze-frame replaces the native WebView, the whole interop container is
        // removed from composition: Compose's SwingPanel keeps punching a transparent hole (and
        // its opaque Swing group stays visible) which would otherwise paint over the snapshot.
        if (!hideNativeWebView) {
            SwingPanel(
                background = colors.surfaceCard,
                modifier = Modifier.fillMaxSize(),
                factory = { slotPanel },
                update = { panel ->
                    val shouldBeVisible = !latestHideNativeWebView
                    if (panel.isVisible != shouldBeVisible) {
                        panel.isVisible = shouldBeVisible
                    }
                    DesktopOutlookWebViewHost.updateSlotVisibility(panel, url, latestHideNativeWebView)
                },
            )
        }
        WebViewFreezeFrameSurface(
            freezeState = freezeState,
            cardBackground = colors.surfaceCard,
            iconTint = colors.textTertiary,
            textColor = colors.textSecondary,
            onSnapshotFrameDrawn = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun WebViewFreezeFrameSurface(
    freezeState: WebViewFreezeState,
    cardBackground: Color,
    iconTint: Color,
    textColor: Color,
    onSnapshotFrameDrawn: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snapshot = freezeState.activeSnapshot
    if (snapshot != null) {
        val pendingDrawNotify = freezeState is WebViewFreezeState.Frozen && !freezeState.nativeHidden
        val drawnDispatched = remember(snapshot, pendingDrawNotify) { booleanArrayOf(false) }
        Image(
            bitmap = snapshot,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = modifier.drawWithContent {
                drawContent()
                if (pendingDrawNotify && !drawnDispatched[0]) {
                    drawnDispatched[0] = true
                    SwingUtilities.invokeLater { onSnapshotFrameDrawn() }
                }
            },
        )
    } else if (freezeState.showPlaceholder) {
        Box(
            modifier = modifier
                .background(cardBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            OverlayHiddenPlaceholder(
                iconTint = iconTint,
                textColor = textColor,
            )
        }
    }
}

@Composable
private fun OverlayHiddenPlaceholder(
    iconTint: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Mail,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = "Podgląd poczty jest tymczasowo ukryty, gdy otwarte jest okno lub menu.",
            style = MaterialTheme.typography.bodyMedium.copy(color = textColor),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun hasSwingInteropContainer(): Boolean {
    val compositionLocals = currentComposer.currentCompositionLocalMap
    return remember(compositionLocals) {
        runCatching {
            val clazz = Class.forName("androidx.compose.ui.viewinterop.InteropContainer_skikoKt")
            val getter = clazz.getDeclaredMethod("getLocalInteropContainer")
            val local = getter.invoke(null) as? androidx.compose.runtime.CompositionLocal<*>
            local != null && compositionLocals[local] != null
        }.getOrDefault(false)
    }
}

actual fun openOutlookStandaloneWindow(
    url: String,
    fallbackOpenBrowser: (String) -> Unit,
) {
    val trimmed = url.trim()
    if (!isAllowedOutlookAppUrl(trimmed)) {
        fallbackOpenBrowser(url)
        return
    }

    val isWindows = System.getProperty("os.name", "").contains("Windows", ignoreCase = true)
    if (!isWindows) {
        fallbackOpenBrowser(trimmed)
        return
    }

    val browserExe = findWindowsAppBrowserExecutable()
    if (browserExe == null) {
        fallbackOpenBrowser(trimmed)
        return
    }

    val launched = runCatching {
        ProcessBuilder(browserExe.absolutePath, "--app=$trimmed").start()
        true
    }.getOrDefault(false)

    if (!launched) {
        fallbackOpenBrowser(trimmed)
    }
}

internal fun isAllowedOutlookAppUrl(url: String): Boolean =
    policyIsAllowedOutlookAppUrl(url)

private fun findWindowsAppBrowserExecutable(): File? {
    val programFilesX86 = System.getenv("ProgramFiles(x86)")?.takeIf { it.isNotBlank() } ?: "C:\\Program Files (x86)"
    val programFiles = System.getenv("ProgramFiles")?.takeIf { it.isNotBlank() } ?: "C:\\Program Files"
    val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }

    val candidates = buildList {
        add(File(programFilesX86, "Microsoft\\Edge\\Application\\msedge.exe"))
        add(File(programFiles, "Microsoft\\Edge\\Application\\msedge.exe"))
        if (localAppData != null) {
            add(File(localAppData, "Microsoft\\Edge\\Application\\msedge.exe"))
        }
        add(File(programFiles, "Google\\Chrome\\Application\\chrome.exe"))
        add(File(programFilesX86, "Google\\Chrome\\Application\\chrome.exe"))
        if (localAppData != null) {
            add(File(localAppData, "Google\\Chrome\\Application\\chrome.exe"))
        }
    }
    return candidates.firstOrNull { it.isFile }
}
