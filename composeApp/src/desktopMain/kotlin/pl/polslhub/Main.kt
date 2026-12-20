package pl.polslhub

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import pl.polslhub.platform.InAppNotification
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.DesktopDatabaseDriverFactory
import pl.polslhub.demo.DemoDataSeeder
import pl.polslhub.demo.DemoModeSession
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.demo.DemoPlatformBridge
import pl.polslhub.demo.InMemorySecretStore
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.platform.AppIconVariant
import pl.polslhub.platform.applyDesktopWindowIcon
import pl.polslhub.platform.createDesktopWindowPainter
import pl.polslhub.platform.loadDesktopTrayIconImage
import pl.polslhub.platform.DesktopBackDispatcher
import pl.polslhub.platform.DesktopOAuthCallbackProvider
import pl.polslhub.platform.DesktopPlatformBridge
import pl.polslhub.platform.DesktopSecretStore
import pl.polslhub.platform.WindowsTitleBarStyler
import pl.polslhub.ui.ScheduleViewMode
import pl.polslhub.ui.UsosOAuthDialogState
import pl.polslhub.ui.components.ActiveTextFieldTracker
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Dimension
import java.awt.RenderingHints
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TEST_NOTIFICATION_ID = 1999
private const val DEFAULT_WINDOW_WIDTH = 1220
private const val DEFAULT_WINDOW_HEIGHT = 820

fun main(args: Array<String>) {
    // Must be set before AWT creates any window: stops Win32 from erasing exposed areas with the
    // white window-class brush while the native WebView is hidden/removed.
    System.setProperty("sun.awt.noerasebackground", "true")
    System.setProperty("sun.awt.erasebackgroundonresize", "false")
    pl.polslhub.ui.theme.PerfFlags.noBlur = System.getenv("POLSLHUB_NO_BLUR") == "1"
    installTouchpadDiagnostics()
    // A second launch only brings the running window to the front (or forwards a polslhub:// URI).
    if (!pl.polslhub.platform.SingleInstance.acquire(args)) return
    pl.polslhub.platform.WindowsToastManager.setCurrentProcessAppUserModelId()
    runApp(args)
}

private fun runApp(args: Array<String>) = application {
    val platformBridge = remember { DesktopPlatformBridge() }
    var isDemoMode by remember { mutableStateOf(DemoModeSupport.autoStart) }
    val container = remember(isDemoMode) {
        val demoActive = isDemoMode && DemoModeSupport.isAvailable
        DemoModeSession.isDemoActive = demoActive
        if (demoActive) {
            val demoBridge = DemoPlatformBridge(platformBridge)
            val demoSecrets = InMemorySecretStore()
            kotlinx.coroutines.runBlocking { DemoDataSeeder.seedCredentials(demoSecrets) }
            val demoDbPath = DesktopDatabaseDriverFactory.defaultDbPath().resolveSibling("polslhub-demo.db")
            AppContainer(
                driverFactory = DesktopDatabaseDriverFactory(demoDbPath),
                secretStore = demoSecrets,
                platformBridge = demoBridge,
                fileSaver = demoBridge,
                oauthCallbackProvider = DesktopOAuthCallbackProvider(),
                isDemoMode = true,
            ).also { demoContainer ->
                DemoDataSeeder.seedDatabase(demoContainer.database)
                demoContainer.notificationHistory.reload()
            }
        } else {
            AppContainer(
                driverFactory = DesktopDatabaseDriverFactory(),
                secretStore = DesktopSecretStore(),
                platformBridge = platformBridge,
                fileSaver = platformBridge,
                oauthCallbackProvider = DesktopOAuthCallbackProvider(),
            )
        }
    }
    val viewModel = remember(container) {
        container.createViewModel().also { vm ->
            // Desktop always opens wide (1220x820), so start directly in WEEK mode with no DAY->WEEK flash.
            vm.applyResponsiveDefaultScheduleMode(isWide = true)
        }
    }
    // Collect only the theme here: collecting the whole UiState would recompose the Window on every state change.
    val themePreset by remember(viewModel) {
        viewModel.uiState.map { it.themePreset }.distinctUntilChanged()
    }.collectAsState(initial = viewModel.uiState.value.themePreset)
    val iconVariant by AppIconPlatform.selectedState
    val windowIcon = remember(iconVariant) { createDesktopWindowPainter(iconVariant) }

    val toastQueue = remember { mutableStateListOf<InAppNotification>() }

    LaunchedEffect(container) {
        toastQueue.clear()
        if (container.isDemoMode) {
            platformBridge.cancelBackgroundSync()
            platformBridge.replaceLessonReminders(emptyList())
        } else {
            container.scheduleConfiguredBackgroundSync()
        }
    }

    DisposableEffect(container, viewModel) {
        onDispose {
            viewModel.close()
            container.close()
        }
    }
    DisposableEffect(platformBridge) {
        onDispose {
            platformBridge.dispose()
        }
    }

    val startMinimized = remember { "--minimized" in args && pl.polslhub.platform.PlatformInfo.supportsTray }
    val initialOpenTarget = remember { pl.polslhub.platform.PolslHubProtocolUri.findInArgs(args) }
    var windowVisible by remember { mutableStateOf(!startMinimized || initialOpenTarget != null) }
    var bringToFrontRequest by remember { mutableStateOf(0) }
    var trayHintShown by remember { mutableStateOf(false) }
    var nativeWindow by remember { mutableStateOf<java.awt.Window?>(null) }
    val quitApp: () -> Unit = {
        // Hide the native AWT window immediately before Skiko tears down its surface,
        // preventing the classic Swing/Skiko white frame flash on full exit.
        windowVisible = false
        runCatching {
            val win = nativeWindow
            if (win != null) {
                if (javax.swing.SwingUtilities.isEventDispatchThread()) {
                    win.isVisible = false
                } else {
                    javax.swing.SwingUtilities.invokeAndWait { win.isVisible = false }
                }
            }
        }
        viewModel.close()
        container.close()
        platformBridge.dispose()
        exitApplication()
    }
    platformBridge.onExitRequested = quitApp

    val windowState = rememberWindowState(width = DEFAULT_WINDOW_WIDTH.dp, height = DEFAULT_WINDOW_HEIGHT.dp)
    val openMainWindow: () -> Unit = {
        windowVisible = true
        bringToFrontRequest++
    }
    val resetWindowBounds: () -> Unit = {
        windowState.placement = WindowPlacement.Floating
        windowState.isMinimized = false
        windowState.size = DpSize(DEFAULT_WINDOW_WIDTH.dp, DEFAULT_WINDOW_HEIGHT.dp)
        windowState.position = WindowPosition.Aligned(Alignment.Center)
        nativeWindow?.let { win ->
            javax.swing.SwingUtilities.invokeLater {
                if (win is java.awt.Frame) {
                    win.extendedState = java.awt.Frame.NORMAL
                }
                val area = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
                val w = DEFAULT_WINDOW_WIDTH.coerceAtMost(area.width)
                val h = DEFAULT_WINDOW_HEIGHT.coerceAtMost(area.height)
                win.setSize(w, h)
                win.setLocation(
                    area.x + (area.width - w) / 2,
                    area.y + (area.height - h) / 2,
                )
            }
        }
        openMainWindow()
    }
    DisposableEffect(viewModel) {
        pl.polslhub.platform.SingleInstance.onShowRequested = {
            javax.swing.SwingUtilities.invokeLater { openMainWindow() }
        }
        pl.polslhub.platform.SingleInstance.onOpenTargetRequested = { target ->
            javax.swing.SwingUtilities.invokeLater {
                openMainWindow()
                viewModel.openNotificationTarget(target.destination, target.itemId)
            }
        }
        onDispose {
            pl.polslhub.platform.SingleInstance.onShowRequested = null
            pl.polslhub.platform.SingleInstance.onOpenTargetRequested = null
        }
    }
    LaunchedEffect(viewModel, initialOpenTarget) {
        if (initialOpenTarget != null) {
            openMainWindow()
            viewModel.openNotificationTarget(initialOpenTarget.destination, initialOpenTarget.itemId)
        }
    }
    LaunchedEffect(iconVariant) {
        if (pl.polslhub.platform.WindowsToastManager.isPackagedApp()) {
            withContext(Dispatchers.IO) {
                pl.polslhub.platform.WindowsToastManager.registerIfPackaged(iconVariant)
            }
        }
    }
    var mainWindowFocused by remember { mutableStateOf(!startMinimized) }

    LaunchedEffect(viewModel, themePreset, iconVariant) {
        WindowsTitleBarStyler.applyNativeMenuTheme(isLight = themePreset.isLight)
        platformBridge.installTray(
            image = loadDesktopTrayIconImage(iconVariant),
            isLightTheme = themePreset.isLight,
            onOpen = { openMainWindow() },
            nextLessonLabelProvider = {
                DesktopPlatformBridge.formatTrayNextLessonLine(viewModel.uiState.value.activePlanLessons)
            },
            onSyncNow = { viewModel.syncAllNow() },
            onResetWindowBounds = { resetWindowBounds() },
            autostartStateProvider = {
                val ui = viewModel.uiState.value
                ui.autostartAvailable to ui.autostartEnabled
            },
            onToggleAutostart = { enabled -> viewModel.setAutostartEnabled(enabled) },
            onQuit = { quitApp() },
        )
    }

    val trayStateKey by remember(viewModel) {
        viewModel.uiState.map {
            Triple(it.activePlanLessons, it.autostartAvailable, it.autostartEnabled)
        }.distinctUntilChanged()
    }.collectAsState(
        initial = Triple(
            viewModel.uiState.value.activePlanLessons,
            viewModel.uiState.value.autostartAvailable,
            viewModel.uiState.value.autostartEnabled,
        ),
    )
    LaunchedEffect(trayStateKey, themePreset, iconVariant) {
        platformBridge.refreshTrayMenu()
    }
    LaunchedEffect(platformBridge) {
        while (true) {
            delay(60_000L)
            platformBridge.refreshTrayMenu()
        }
    }

    // Windows (packaged): route via selected notification style (Auto = native when unfocused/hidden,
    // DesktopToastHost when focused and visible). Gradle runs and non-Windows keep in-app toasts.
    // On Linux (e.g. Hyprland/Omarchy), dispatch native notify-send / D-Bus notifications instead
    // of a floating utility ComposeWindow that tiling compositors would tile.
    val useLinuxNativeNotifications = remember { pl.polslhub.platform.DesktopOs.isLinux }
    val isWindows = remember { pl.polslhub.platform.DesktopOs.isWindows }
    val enqueueInAppToast: (InAppNotification) -> Unit = { toast ->
        toastQueue.removeAll { it.id == toast.id && it !== toastQueue.firstOrNull() }
        if (toastQueue.size < 5) toastQueue.add(toast)
    }
    LaunchedEffect(platformBridge, viewModel, useLinuxNativeNotifications, isWindows) {
        platformBridge.toasts.collect { toast ->
            val forceDeliverWhenFocused = toast.id == TEST_NOTIFICATION_ID ||
                DemoDataSeeder.isSimulatedNotificationId(toast.id)
            when {
                useLinuxNativeNotifications -> {
                    if (forceDeliverWhenFocused || !windowVisible || !mainWindowFocused) {
                        platformBridge.sendLinuxSystemNotification(toast)
                    }
                }
                isWindows -> {
                    val style = viewModel.uiState.value.notificationPreferences.desktopStyle
                    val delivery = pl.polslhub.platform.WindowsToastManager.selectDelivery(
                        style = style,
                        windowVisible = windowVisible,
                        windowMinimized = windowState.isMinimized,
                        windowFocused = mainWindowFocused,
                    )
                    if (delivery == pl.polslhub.platform.WindowsNotificationDelivery.NATIVE_WINDOWS) {
                        launch {
                            val sent = platformBridge.sendWindowsSystemNotification(toast)
                            if (!sent) {
                                enqueueInAppToast(toast)
                            }
                        }
                    } else {
                        enqueueInAppToast(toast)
                    }
                }
                else -> {
                    if (forceDeliverWhenFocused || !windowVisible || !mainWindowFocused) {
                        enqueueInAppToast(toast)
                    }
                }
            }
        }
    }

    if (!useLinuxNativeNotifications) {
        DesktopToastHost(
            queue = toastQueue,
            preset = themePreset,
            onOpen = { toast ->
                openMainWindow()
                if (toast.id != TEST_NOTIFICATION_ID &&
                    toast.id != pl.polslhub.platform.WindowsToastXml.TRAY_HINT_NOTIFICATION_ID
                ) {
                    val dest = pl.polslhub.platform.PolslHubProtocolUri.destinationForChannel(toast.channel)
                    viewModel.openNotificationTarget(dest, toast.targetId, channel = toast.channel)
                }
            },
        )
    }

    Window(
        visible = windowVisible,
        onCloseRequest = {
            if (viewModel.uiState.value.closeToTray && platformBridge.canMinimizeToTray) {
                windowVisible = false
                if (!trayHintShown) {
                    trayHintShown = true
                    platformBridge.showNotification(
                        title = "PolslHub działa w tle",
                        body = "Przypomnienia i synchronizacja dalej działają. Kliknij ikonę w zasobniku, aby wrócić.",
                        notificationId = 1998,
                    )
                }
            } else {
                quitApp()
            }
        },
        title = "PolslHub",
        icon = windowIcon,
        state = windowState,
        onPreviewKeyEvent = { keyEvent ->
            if (keyEvent.type != KeyEventType.KeyDown) {
                false
            } else {
                val state = viewModel.uiState.value
                val hasOpenModal = state.showAddPlanDialog ||
                    state.showMoodleLoginDialog ||
                    state.showCommandPalette ||
                    state.oauthDialogState !is UsosOAuthDialogState.Hidden
                val typingInField = ActiveTextFieldTracker.isFocused

                when {
                    keyEvent.isAltPressed && keyEvent.key == Key.DirectionLeft && !typingInField -> {
                        DesktopBackDispatcher.dispatch()
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.K -> {
                        if (state.showCommandPalette) {
                            viewModel.closeCommandPalette()
                        } else {
                            viewModel.openCommandPalette()
                        }
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.One -> {
                        viewModel.selectDestination(AppDestination.TIMETABLE)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Two -> {
                        viewModel.selectDestination(AppDestination.CHANGES)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Three -> {
                        viewModel.selectDestination(AppDestination.DEADLINES)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Four -> {
                        viewModel.selectDestination(AppDestination.GRADES)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Five -> {
                        viewModel.selectDestination(AppDestination.COURSES)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Six -> {
                        viewModel.selectDestination(AppDestination.NOTES)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Seven -> {
                        viewModel.selectDestination(AppDestination.MAIL)
                        true
                    }
                    keyEvent.isCtrlPressed && keyEvent.key == Key.Comma -> {
                        viewModel.selectDestination(AppDestination.SETTINGS)
                        true
                    }
                    state.showCommandPalette && keyEvent.key == Key.Escape -> {
                        viewModel.closeCommandPalette()
                        true
                    }
                    !typingInField && !hasOpenModal && keyEvent.key == Key.DirectionLeft &&
                        state.currentDestination == AppDestination.TIMETABLE -> {
                        viewModel.shiftDate(if (state.scheduleMode == ScheduleViewMode.WEEK) -7 else -1)
                        true
                    }
                    !typingInField && !hasOpenModal && keyEvent.key == Key.DirectionRight &&
                        state.currentDestination == AppDestination.TIMETABLE -> {
                        viewModel.shiftDate(if (state.scheduleMode == ScheduleViewMode.WEEK) 7 else 1)
                        true
                    }
                    !typingInField && !hasOpenModal && !keyEvent.isCtrlPressed && keyEvent.key == Key.T -> {
                        viewModel.jumpToToday()
                        if (state.currentDestination != AppDestination.TIMETABLE) {
                            viewModel.selectDestination(AppDestination.TIMETABLE)
                        }
                        true
                    }
                    !typingInField && !hasOpenModal && !keyEvent.isCtrlPressed && keyEvent.key == Key.R -> {
                        viewModel.syncAllNow()
                        true
                    }
                    !hasOpenModal && keyEvent.key == Key.Escape &&
                        state.currentDestination == AppDestination.TIMETABLE &&
                        state.inspectedLesson != null -> {
                        viewModel.inspectLesson(null)
                        true
                    }
                    else -> false
                }
            }
        },
    ) {
        LaunchedEffect(window) {
            window.minimumSize = Dimension(920, 620)
        }
        DisposableEffect(window) {
            nativeWindow = window
            WindowsTitleBarStyler.apply(window, themePreset)
            val listener = object : WindowAdapter() {
                override fun windowGainedFocus(e: WindowEvent?) { mainWindowFocused = true }
                override fun windowLostFocus(e: WindowEvent?) { mainWindowFocused = false }
            }
            window.addWindowFocusListener(listener)
            onDispose {
                window.removeWindowFocusListener(listener)
                if (nativeWindow === window) nativeWindow = null
            }
        }
        // Mouse "Back" side button (XButton1 = AWT button 4) mirrors the Android back gesture.
        DisposableEffect(window) {
            val toolkit = java.awt.Toolkit.getDefaultToolkit()
            val mouseListener = java.awt.event.AWTEventListener { event ->
                if (event is java.awt.event.MouseEvent && event.id == java.awt.event.MouseEvent.MOUSE_PRESSED &&
                    event.button == 4
                ) {
                    val src = event.source as? java.awt.Component
                    if (src != null && javax.swing.SwingUtilities.getWindowAncestor(src) === window) {
                        DesktopBackDispatcher.dispatch()
                    }
                }
            }
            toolkit.addAWTEventListener(mouseListener, java.awt.AWTEvent.MOUSE_EVENT_MASK)
            onDispose { toolkit.removeAWTEventListener(mouseListener) }
        }
        LaunchedEffect(bringToFrontRequest) {
            if (bringToFrontRequest > 0) {
                if (!window.isVisible) window.isVisible = true
                if (window.isMinimized) window.isMinimized = false
                window.toFront()
                window.requestFocus()
            }
        }
        DisposableEffect(window, themePreset) {
            val bgArgb = pl.polslhub.ui.theme.presetBackgroundColor(themePreset).toArgb()
            val awtBg = Color(bgArgb, true)
            window.background = awtBg
            window.contentPane.background = awtBg
            onDispose { }
        }
        LaunchedEffect(window, themePreset) {

            WindowsTitleBarStyler.apply(window, themePreset)

        }
        LaunchedEffect(window, iconVariant) {
            applyDesktopWindowIcon(window, iconVariant)
        }
        if (DesktopPerf.fpsEnabled) {
            LaunchedEffect(window) { DesktopPerf.logRenderInfo(window) }
            FpsLogger()
        }
        key(container) {
            App(
                container = container,
                viewModelOverride = viewModel,
                onEnterDemoMode = if (DemoModeSupport.isAvailable) ({ isDemoMode = true }) else null,
                onExitDemoMode = if (DemoModeSupport.isAvailable) ({ isDemoMode = false }) else null,
            )
        }
    }
}

private data class WindowIconColors(
    val bg: Color,
    val fg: Color,
    val pivot: Color,
    val border: Color? = null,
)

private fun windowIconColorsFor(preset: ThemePreset): WindowIconColors = when (preset) {
    ThemePreset.LIGHT -> WindowIconColors(Color(0x1D, 0x4E, 0xD8), Color.WHITE, Color(0xF5, 0x9E, 0x0B))
    ThemePreset.LIGHT_PEACH -> WindowIconColors(Color(0xEA, 0x58, 0x0C), Color(0xFF, 0xFB, 0xF7), Color(0xFD, 0xE0, 0x47))
    ThemePreset.LIGHT_MINT -> WindowIconColors(Color(0x05, 0x96, 0x69), Color(0xF7, 0xFC, 0xFA), Color(0xFC, 0xD3, 0x4D))
    ThemePreset.LIGHT_LAVENDER -> WindowIconColors(Color(0x7C, 0x3A, 0xED), Color(0xFA, 0xF8, 0xFF), Color(0xFD, 0xE0, 0x47))
    ThemePreset.LIGHT_PAPER -> WindowIconColors(Color(0xB4, 0x53, 0x09), Color(0xFF, 0xFD, 0xF8), Color(0xFD, 0xE6, 0x8A))
    ThemePreset.OBSIDIAN -> WindowIconColors(
        Color(0x12, 0x16, 0x20),
        Color(0xE2, 0xE8, 0xF0),
        Color(0x60, 0xA5, 0xFA),
        border = Color(0x2A, 0x33, 0x46),
    )
    ThemePreset.GRAPHITE -> WindowIconColors(Color(0x20, 0x20, 0x20), Color(0xF4, 0xF4, 0xF5), Color(0xD4, 0xD4, 0xD8))
    ThemePreset.MIDNIGHT -> WindowIconColors(Color(0x0F, 0x21, 0x44), Color(0xF1, 0xF5, 0xF9), Color(0x60, 0xA5, 0xFA))
    ThemePreset.EMERALD -> WindowIconColors(Color(0x0C, 0x29, 0x23), Color(0xEC, 0xFD, 0xF5), Color(0x34, 0xD3, 0x99))
    ThemePreset.AMETHYST -> WindowIconColors(Color(0x1D, 0x11, 0x38), Color(0xF5, 0xF3, 0xFF), Color(0xA7, 0x8B, 0xFA))
}

internal fun renderPolslHubIconImage(
    preset: ThemePreset,
    size: Int,
    variant: AppIconVariant = AppIconVariant.DEFAULT,
): BufferedImage {
    val palette = if (variant == AppIconVariant.DEFAULT) {
        windowIconColorsFor(preset)
    } else {
        WindowIconColors(
            Color(variant.background.toInt(), false),
            Color(variant.gear.toInt(), false),
            Color(variant.pivot.toInt(), false),
        )
    }
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)

        val s = size.toFloat()
        val pad = s * 0.04f
        val rectSize = s - pad * 2f
        val arc = rectSize * 0.46f // 23% corner radius = 46% arc diameter
        val squircle = RoundRectangle2D.Float(pad, pad, rectSize, rectSize, arc, arc)

        g.paint = palette.bg
        g.fill(squircle)

        palette.border?.let { borderColor ->
            val strokeW = (s * 0.028f).coerceAtLeast(1f)
            g.paint = borderColor
            g.stroke = BasicStroke(strokeW)
            g.draw(squircle)
        }

        val cx = s * 0.5f
        val cy = s * 0.5f
        val rOuter = rectSize * 0.395f
        val rRoot = rectSize * 0.335f
        val rInner = rectSize * 0.255f
        val toothHalfAngle = 6.2
        val baseHalfAngle = 8.2

        val gearPath = Path2D.Float(Path2D.WIND_EVEN_ODD)
        for (k in 0 until 12) {
            val centerDeg = -90.0 + k * 30.0
            val a1 = centerDeg - baseHalfAngle
            val a2 = centerDeg - toothHalfAngle
            val a3 = centerDeg + toothHalfAngle
            val a4 = centerDeg + baseHalfAngle

            val p1x = cx + (rRoot * cos(a1 * PI / 180.0)).toFloat()
            val p1y = cy + (rRoot * sin(a1 * PI / 180.0)).toFloat()
            if (k == 0) {
                gearPath.moveTo(p1x, p1y)
            } else {
                val prevEnd = centerDeg - 30.0 + baseHalfAngle
                gearPath.append(
                    Arc2D.Float(
                        cx - rRoot,
                        cy - rRoot,
                        rRoot * 2f,
                        rRoot * 2f,
                        (-prevEnd).toFloat(),
                        (-(30.0 - 2.0 * baseHalfAngle)).toFloat(),
                        Arc2D.OPEN,
                    ),
                    true,
                )
            }

            val p2x = cx + (rOuter * cos(a2 * PI / 180.0)).toFloat()
            val p2y = cy + (rOuter * sin(a2 * PI / 180.0)).toFloat()
            gearPath.lineTo(p2x, p2y)

            gearPath.append(
                Arc2D.Float(
                    cx - rOuter,
                    cy - rOuter,
                    rOuter * 2f,
                    rOuter * 2f,
                    (-a2).toFloat(),
                    (-(a3 - a2)).toFloat(),
                    Arc2D.OPEN,
                ),
                true,
            )

            val p4x = cx + (rRoot * cos(a4 * PI / 180.0)).toFloat()
            val p4y = cy + (rRoot * sin(a4 * PI / 180.0)).toFloat()
            gearPath.lineTo(p4x, p4y)
        }
        gearPath.append(
            Arc2D.Float(
                cx - rRoot,
                cy - rRoot,
                rRoot * 2f,
                rRoot * 2f,
                (-(-90.0 + 11 * 30.0 + baseHalfAngle)).toFloat(),
                (-(30.0 - 2.0 * baseHalfAngle)).toFloat(),
                Arc2D.OPEN,
            ),
            true,
        )
        gearPath.closePath()
        gearPath.append(Ellipse2D.Float(cx - rInner, cy - rInner, rInner * 2f, rInner * 2f), false)

        g.paint = palette.fg
        g.fill(gearPath)

        // Subtle 60° pie wedge (12 o'clock to 2 o'clock)
        val wedgePath = Path2D.Float().apply {
            moveTo(cx, cy)
            lineTo(cx, cy - rInner)
            append(
                Arc2D.Float(
                    cx - rInner,
                    cy - rInner,
                    rInner * 2f,
                    rInner * 2f,
                    90f,
                    -60f,
                    Arc2D.OPEN,
                ),
                true,
            )
            closePath()
        }
        g.paint = Color(palette.fg.red, palette.fg.green, palette.fg.blue, 51)
        g.fill(wedgePath)

        // Clock hands
        g.paint = palette.fg
        g.stroke = BasicStroke(rectSize * 0.044f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(cx, cy, cx, cy - rectSize * 0.165f))
        g.draw(Line2D.Float(cx, cy, cx + rectSize * 0.135f, cy - rectSize * 0.075f))

        // Solid accent pivot dot
        val rPivot = rectSize * 0.042f
        g.paint = palette.pivot
        g.fill(Ellipse2D.Float(cx - rPivot, cy - rPivot, rPivot * 2f, rPivot * 2f))
    } finally {
        g.dispose()
    }
    return image
}

/**
 * Opt-in touchpad diagnostics: `POLSLHUB_TOUCHPAD_LOG=1` (env var or -D system property) appends to
 * `%TEMP%/polslhub-touchpad.log` what AWT delivers (wheel/motion) and what the Compose pager sees.
 */
private fun installTouchpadDiagnostics() {
    val on = System.getenv("POLSLHUB_TOUCHPAD_LOG") == "1" || System.getProperty("POLSLHUB_TOUCHPAD_LOG") == "1"
    if (!on) return
    val file = java.io.File(System.getProperty("java.io.tmpdir"), "polslhub-touchpad.log")
    val fmt = java.text.SimpleDateFormat("HH:mm:ss.SSS")
    val lock = Any()
    pl.polslhub.ui.screens.TouchpadLog.sink = { line ->
        synchronized(lock) {
            runCatching {
                file.appendText("${fmt.format(java.util.Date())} [${Thread.currentThread().name}] $line\n")
            }
        }
    }
    pl.polslhub.ui.screens.TouchpadLog.log { "=== touchpad log started ===" }
    var lastMotion = 0L
    java.awt.Toolkit.getDefaultToolkit().addAWTEventListener({ event ->
        when (event) {
            is java.awt.event.MouseWheelEvent -> pl.polslhub.ui.screens.TouchpadLog.log {
                "[awt] wheel rot=${event.wheelRotation} precise=${event.preciseWheelRotation} " +
                    "shift=${event.isShiftDown} scrollType=${event.scrollType} amount=${event.scrollAmount} " +
                    "pos=${event.x},${event.y} src=${event.source?.javaClass?.simpleName}"
            }
            is java.awt.event.MouseEvent -> if (event.id == java.awt.event.MouseEvent.MOUSE_MOVED) {
                val now = System.currentTimeMillis()
                if (now - lastMotion > 250) {
                    lastMotion = now
                    pl.polslhub.ui.screens.TouchpadLog.log { "[awt] mouse moved pos=${event.x},${event.y}" }
                }
            }
        }
    }, java.awt.AWTEvent.MOUSE_WHEEL_EVENT_MASK or java.awt.AWTEvent.MOUSE_MOTION_EVENT_MASK)
}
