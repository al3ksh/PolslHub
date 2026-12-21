package pl.polslhub.platform

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import pl.polslhub.model.Lesson
import pl.polslhub.ui.util.DateTimeFormatters
import java.awt.CheckboxMenuItem
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Font
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import javax.swing.SwingUtilities
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Windows / JVM Desktop implementation of [PlatformBridge], [FileSaver],
 * [NotificationBridge], and [InAppNotificationSource].
 */
class DesktopPlatformBridge :
    PlatformBridge,
    FileSaver,
    NotificationBridge,
    InAppNotificationSource,
    LessonReminderScheduler,
    pl.polslhub.update.UpdateInstaller {

    /** Set by Main.kt: gracefully quits the app after the OS installer has been launched. */
    @Volatile
    var onExitRequested: (() -> Unit)? = null

    private val updateInstaller = DesktopUpdateInstaller { onExitRequested?.invoke() }
    override val installExtension: String? get() = updateInstaller.installExtension
    override fun createSink(fileName: String) = updateInstaller.createSink(fileName)
    override fun install(path: String) = updateInstaller.install(path)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val clearOutlookSessionHook: suspend () -> Unit = {
        withContext(Dispatchers.IO) {
            pl.polslhub.platform.webview2.DesktopOutlookWebViewHost.clearSessionAndReset()
        }
    }

    init {
        OutlookWebViewSession.onClearSession = clearOutlookSessionHook
        if (!supportsEmbeddedOutlookWebView && OutlookWebViewSession.fallbackNotice == null) {
            OutlookWebViewSession.fallbackNotice = desktopFallbackNoticeText()
        }
    }
    private var periodicSyncJob: Job? = null
    private var dailySyncJob: Job? = null

    private val _notifications = MutableSharedFlow<InAppNotification>(
        replay = 0,
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val notifications: Flow<InAppNotification> = _notifications.asSharedFlow()

    private val _toasts = MutableSharedFlow<InAppNotification>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Notifications for the app's own desktop toast window (replaces the OS tray balloon). */
    val toasts: Flow<InAppNotification> = _toasts.asSharedFlow()

    @Volatile
    private var trayIcon: TrayIcon? = null

    @Volatile
    private var currentIsLightTheme: Boolean = false

    private data class TrayMenuConfig(
        val onOpen: () -> Unit,
        val nextLessonLabelProvider: () -> String,
        val onSyncNow: () -> Unit,
        val onResetWindowBounds: () -> Unit,
        val autostartStateProvider: () -> Pair<Boolean, Boolean>,
        val onToggleAutostart: (Boolean) -> Unit,
        val onQuit: () -> Unit,
    )

    @Volatile
    private var trayMenuConfig: TrayMenuConfig? = null

    private val reminderJobs = mutableListOf<Job>()

    /** True when the OS has a notification area we can live in after the window closes. */
    val isTraySupported: Boolean
        get() = PlatformInfo.supportsTray

    /** True only when a tray icon is actually installed so hiding the main window is reversible. */
    val canMinimizeToTray: Boolean
        get() = isTraySupported && trayIcon != null

    /**
     * Creates (or refreshes) the tray icon. On Windows, uses pure Win32 `HMENU` via
     * [WindowsNativeTrayMenu] (with `popupMenu = null` so AWT never shows its legacy Win98 menu);
     * on other platforms falls back to AWT [PopupMenu]. Left click opens the app.
     */
    @Synchronized
    fun installTray(
        image: BufferedImage,
        isLightTheme: Boolean = false,
        onOpen: () -> Unit,
        nextLessonLabelProvider: () -> String,
        onSyncNow: () -> Unit,
        onResetWindowBounds: () -> Unit,
        autostartStateProvider: () -> Pair<Boolean, Boolean>,
        onToggleAutostart: (Boolean) -> Unit,
        onQuit: () -> Unit,
    ) {
        currentIsLightTheme = isLightTheme
        val config = TrayMenuConfig(
            onOpen = onOpen,
            nextLessonLabelProvider = nextLessonLabelProvider,
            onSyncNow = onSyncNow,
            onResetWindowBounds = onResetWindowBounds,
            autostartStateProvider = autostartStateProvider,
            onToggleAutostart = onToggleAutostart,
            onQuit = onQuit,
        )
        trayMenuConfig = config
        if (!isTraySupported) return
        runCatching {
            val isWindows = WindowsNativeTrayMenu.isWindows
            val popup = if (isWindows) null else buildAwtPopupMenu(config)
            val showNativeMenu = {
                val activeConfig = trayMenuConfig ?: config
                WindowsNativeTrayMenu.show(
                    isLight = currentIsLightTheme,
                    items = buildNativeMenuItems(activeConfig),
                )
            }
            val listener = object : MouseAdapter() {
                private var popupTriggeredForPress = false

                override fun mouseClicked(e: MouseEvent) {
                    if (e.button == MouseEvent.BUTTON1) onOpen()
                }

                override fun mousePressed(e: MouseEvent) {
                    popupTriggeredForPress = false
                    if (isWindows && e.isPopupTrigger) {
                        popupTriggeredForPress = true
                        showNativeMenu()
                    }
                }

                override fun mouseReleased(e: MouseEvent) {
                    if (isWindows && e.isPopupTrigger && !popupTriggeredForPress) {
                        popupTriggeredForPress = true
                        showNativeMenu()
                    }
                }
            }
            val existing = trayIcon
            if (existing != null) {
                existing.image = image
                existing.popupMenu = popup
                existing.mouseListeners.forEach { existing.removeMouseListener(it) }
                existing.addMouseListener(listener)
            } else {
                val created = TrayIcon(image, "PolslHub", popup).apply {
                    isImageAutoSize = true
                    addMouseListener(listener)
                }
                SystemTray.getSystemTray().add(created)
                trayIcon = created
            }
        }
    }

    /** Refreshes the non-Windows AWT [PopupMenu] so the next-lesson line stays current. */
    fun refreshTrayMenu() {
        if (!isTraySupported || WindowsNativeTrayMenu.isWindows) return
        val icon = trayIcon ?: return
        val config = trayMenuConfig ?: return
        SwingUtilities.invokeLater {
            runCatching {
                icon.popupMenu = buildAwtPopupMenu(config)
            }
        }
    }

    private fun buildNativeMenuItems(config: TrayMenuConfig): List<NativeTrayMenuItem> {
        val (autostartAvailable, autostartEnabled) = config.autostartStateProvider()
        return buildTrayMenuItems(
            nextLessonLine = config.nextLessonLabelProvider(),
            autostartAvailable = autostartAvailable,
            autostartEnabled = autostartEnabled,
            onOpen = config.onOpen,
            onSyncNow = config.onSyncNow,
            onResetWindowBounds = config.onResetWindowBounds,
            onToggleAutostart = config.onToggleAutostart,
            onQuit = config.onQuit,
        )
    }

    private fun buildAwtPopupMenu(config: TrayMenuConfig): PopupMenu {
        val (autostartAvailable, autostartEnabled) = config.autostartStateProvider()
        val items = buildTrayMenuItems(
            nextLessonLine = config.nextLessonLabelProvider(),
            autostartAvailable = autostartAvailable,
            autostartEnabled = autostartEnabled,
            onOpen = config.onOpen,
            onSyncNow = config.onSyncNow,
            onResetWindowBounds = config.onResetWindowBounds,
            onToggleAutostart = config.onToggleAutostart,
            onQuit = config.onQuit,
        )
        return PopupMenu().apply {
            for (item in items) {
                when (item) {
                    NativeTrayMenuItem.Separator -> addSeparator()
                    is NativeTrayMenuItem.Action -> {
                        val awtItem = MenuItem(item.label).apply {
                            isEnabled = item.enabled
                            if (item.isDefault) {
                                font = Font(Font.DIALOG, Font.BOLD, 12)
                            }
                            if (item.enabled) {
                                addActionListener { item.onClick() }
                            }
                        }
                        add(awtItem)
                    }
                    is NativeTrayMenuItem.Checkbox -> {
                        val awtCheck = CheckboxMenuItem(item.label, item.checked).apply {
                            isEnabled = item.enabled
                            if (item.enabled) {
                                addItemListener { item.onClick() }
                            }
                        }
                        add(awtCheck)
                    }
                }
            }
        }
    }

    @Synchronized
    override fun replaceLessonReminders(reminders: List<LessonReminder>) {
        reminderJobs.forEach { it.cancel() }
        reminderJobs.clear()
        for (reminder in reminders) {
            reminderJobs += scope.launch {
                val waitMs = reminder.fireAtEpochMs - System.currentTimeMillis()
                if (waitMs > 0) delay(waitMs)
                showNotification(
                    title = reminder.title,
                    body = reminder.body,
                    notificationId = reminder.notificationId,
                    channel = NotificationChannelKind.LESSONS,
                    targetId = reminder.lessonId,
                )
            }
        }
    }

    override fun openBrowser(url: String) {
        val uri = runCatching { URI(url) }.getOrNull() ?: return
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return
        }

        // On Linux (especially Wayland/Hyprland), AWT Desktop.browse often fails or blocks on GTK;
        // prefer xdg-open first and fall back to AWT Desktop.
        if (DesktopOs.isLinux) {
            val xdgOpened = runCatching {
                ProcessBuilder("xdg-open", url).start()
                true
            }.getOrDefault(false)
            if (xdgOpened) return
        }

        val openedWithDesktop = runCatching {
            if (!GraphicsEnvironment.isHeadless() &&
                Desktop.isDesktopSupported() &&
                Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
            ) {
                Desktop.getDesktop().browse(uri)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        if (openedWithDesktop) return

        when {
            DesktopOs.isWindows -> {
                val rundllOk = runCatching {
                    ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start()
                    true
                }.getOrDefault(false)
                if (!rundllOk) {
                    runCatching {
                        buildWindowsOpenUrlProcessBuilder(url).start()
                    }
                }
            }
            DesktopOs.isMac -> {
                runCatching { ProcessBuilder("open", url).start() }
            }
        }
    }

    override suspend fun exportIcs(filename: String, icsContent: String): Boolean {
        val safeName = if (filename.endsWith(".ics", ignoreCase = true)) {
            filename
        } else {
            "$filename.ics"
        }
        return saveAndOpenFile(
            filename = safeName,
            bytes = icsContent.toByteArray(Charsets.UTF_8),
            mimeType = "text/calendar",
        )
    }

    override suspend fun saveAndOpenFile(
        filename: String,
        bytes: ByteArray,
        mimeType: String?,
    ): Boolean {
        val safeName = sanitizeFilename(filename)
        val targetFile: File = if (!GraphicsEnvironment.isHeadless()) {
            val chosen = chooseSaveFileWithDialog(safeName) ?: return false
            chosen
        } else {
            defaultDownloadsDirectory().resolve(safeName).toFile()
        }

        val written = withContext(Dispatchers.IO) {
            runCatching {
                targetFile.parentFile?.mkdirs()
                targetFile.writeBytes(bytes)
                true
            }.getOrDefault(false)
        }
        if (!written) return false

        if (!GraphicsEnvironment.isHeadless()) {
            val openedViaDesktop = runCatching {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(targetFile)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (!openedViaDesktop && DesktopOs.isLinux) {
                runCatching { ProcessBuilder("xdg-open", targetFile.absolutePath).start() }
            } else if (!openedViaDesktop && DesktopOs.isMac) {
                runCatching { ProcessBuilder("open", targetFile.absolutePath).start() }
            }
        }
        return true
    }

    override suspend fun saveToDownloads(
        filename: String,
        bytes: ByteArray,
        mimeType: String?,
    ): SavedDownload? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(resolveDownloadsDir()).apply { mkdirs() }
            val name = uniqueFileName(DownloadsFolder.safeFileName(filename)) { File(dir, it).exists() }
            val target = File(dir, name)
            target.writeBytes(bytes)
            SavedDownload(displayName = name, location = target.absolutePath, mimeType = mimeType)
        }.getOrNull()
    }

    override fun revealDownload(saved: SavedDownload): Boolean = runCatching {
        val file = File(saved.location)
        when {
            DesktopOs.isWindows -> ProcessBuilder("explorer.exe", "/select,${file.absolutePath}").start()
            DesktopOs.isMac -> ProcessBuilder("open", "-R", file.absolutePath).start()
            else -> ProcessBuilder("xdg-open", file.parentFile?.absolutePath ?: ".").start()
        }
        true
    }.getOrDefault(false)

    override fun openDownload(saved: SavedDownload): Boolean = runCatching {
        val file = File(saved.location)
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(file)
            true
        } else if (DesktopOs.isLinux) {
            ProcessBuilder("xdg-open", file.absolutePath).start(); true
        } else false
    }.getOrDefault(false)

    /** Windows: the real (possibly redirected) Downloads Known Folder via the registry, else USERPROFILE\Downloads. */
    private fun resolveDownloadsDir(): String {
        val registryValue = if (DesktopOs.isWindows) {
            runCatching {
                val result = runProcessWithTimeout(
                    command = listOf(
                        "reg", "query",
                        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\User Shell Folders",
                        "/v", DownloadsFolder.WINDOWS_KNOWN_FOLDER_ID,
                    ),
                    timeoutSeconds = PROCESS_TIMEOUT_SECONDS,
                )
                if (result.timedOut) null else DownloadsFolder.parseRegQueryValue(result.output)
            }.getOrNull()
        } else null
        return DownloadsFolder.resolve(registryValue, System.getenv(), System.getProperty("user.home", "."))
    }

    /**
     * Dispatches a native freedesktop desktop notification on Linux (`notify-send` with a
     * `gdbus` org.freedesktop.Notifications fallback) so tiling Wayland compositors like
     * Hyprland/Omarchy render notifications in mako/swaync/dunst instead of tiling a toast window.
     */
    fun sendLinuxSystemNotification(notification: InAppNotification) {
        if (!DesktopOs.isLinux) return
        scope.launch {
            val notifySendOk = runCatching {
                val result = runProcessWithTimeout(
                    command = buildLinuxNotifySendCommand(notification.title, notification.body),
                    timeoutSeconds = PROCESS_TIMEOUT_SECONDS,
                )
                !result.timedOut && result.exitCode == 0
            }.getOrDefault(false)
            if (!notifySendOk) {
                runCatching {
                    runProcessWithTimeout(
                        command = buildLinuxGdbusNotifyCommand(notification.title, notification.body),
                        timeoutSeconds = PROCESS_TIMEOUT_SECONDS,
                    )
                }
            }
        }
    }

    /** Dispatches a native Windows toast notification off the UI thread. Returns false if it fails. */
    internal suspend fun sendWindowsSystemNotification(notification: InAppNotification): Boolean =
        withContext(Dispatchers.IO) {
            WindowsToastManager.showNativeToast(notification)
        }

    override fun showNotification(title: String, body: String, notificationId: Int) {
        showNotification(
            title = title,
            body = body,
            notificationId = notificationId,
            channel = inferChannel(title),
            targetId = null,
        )
    }

    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
    ) {
        showNotification(
            title = title,
            body = body,
            notificationId = notificationId,
            channel = channel,
            targetId = null,
        )
    }

    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
        targetId: String?,
    ) {
        val notification = InAppNotification(
            id = notificationId,
            title = title,
            body = body,
            channel = channel,
            timestampEpochMs = System.currentTimeMillis(),
            targetId = targetId,
        )
        _notifications.tryEmit(notification)
        _toasts.tryEmit(notification)
    }

    override fun scheduleBackgroundSync(intervalHours: Long) {
        val safeIntervalMs = intervalHours.coerceAtLeast(1L) * 3_600_000L
        cancelBackgroundSync()

        periodicSyncJob = scope.launch {
            runBackgroundSyncSafely(SyncTrigger.PERIODIC_SCHEDULE)
            while (isActive) {
                delay(safeIntervalMs)
                runBackgroundSyncSafely(SyncTrigger.PERIODIC_SCHEDULE)
            }
        }

        // Light check hourly 06:00-24:00 (jittered, backoff-aware) while the app (or its tray icon) is running.
        dailySyncJob = scope.launch {
            while (isActive) {
                delay(BackgroundSyncRegistry.millisUntilNextLightCheck(System.currentTimeMillis()))
                runBackgroundSyncSafely(SyncTrigger.PERIODIC_DAILY)
            }
        }
    }

    private suspend fun runBackgroundSyncSafely(trigger: SyncTrigger) {
        try {
            BackgroundSyncRegistry.triggerSync(trigger)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Keep the scheduler loop alive after a transient sync failure.
        }
    }

    override fun cancelBackgroundSync() {
        periodicSyncJob?.cancel()
        periodicSyncJob = null
        dailySyncJob?.cancel()
        dailySyncJob = null
    }

    fun dispose() {
        cancelBackgroundSync()
        synchronized(this) {
            reminderJobs.forEach { it.cancel() }
            reminderJobs.clear()
        }
        val icon = trayIcon
        if (icon != null) {
            runCatching {
                if (SystemTray.isSupported()) {
                    SystemTray.getSystemTray().remove(icon)
                }
            }
            trayIcon = null
        }
        WindowsNativeTrayMenu.dispose()
        pl.polslhub.platform.webview2.DesktopOutlookWebViewHost.dispose()
        if (OutlookWebViewSession.onClearSession === clearOutlookSessionHook) {
            OutlookWebViewSession.onClearSession = null
        }
    }

    private suspend fun chooseSaveFileWithDialog(defaultFilename: String): File? =
        withContext(Dispatchers.Swing) {
            val defaultDir = defaultDownloadsDirectory().toFile()
            val dialog = FileDialog(null as Frame?, "Zapisz plik", FileDialog.SAVE).apply {
                directory = defaultDir.absolutePath
                file = defaultFilename
                isVisible = true
            }
            val selectedDir = dialog.directory
            val selectedFile = dialog.file
            dialog.dispose()
            if (selectedDir != null && selectedFile != null) {
                File(selectedDir, selectedFile)
            } else {
                null
            }
        }

    private fun defaultDownloadsDirectory(): Path {
        val userHome = System.getProperty("user.home", ".")
        val dir = Paths.get(userHome, "Downloads", "PolslHub")
        runCatching { Files.createDirectories(dir) }
        return dir
    }

    private fun inferChannel(title: String): NotificationChannelKind {
        val lower = title.lowercase()
        return when {
            "poczt" in lower || "wiadomoś" in lower || "mail" in lower -> NotificationChannelKind.MAIL
            "ocen" in lower -> NotificationChannelKind.GRADES
            "termin" in lower || "zadani" in lower -> NotificationChannelKind.DEADLINES
            else -> NotificationChannelKind.PLAN_CHANGES
        }
    }

    private fun sanitizeFilename(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace("..", "_")
            .replace(Regex("[^a-zA-Z0-9._\\-() ]"), "_")
            .trim()
        return base.ifEmpty { "polslhub_export.bin" }
    }

    companion object {
        private const val LINUX_NOTIFY_EXPIRE_MS = 6_500
        private const val PROCESS_TIMEOUT_SECONDS = 5L

        internal fun buildWindowsOpenUrlProcessBuilder(url: String): ProcessBuilder =
            ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-WindowStyle",
                "Hidden",
                "-Command",
                "Start-Process -FilePath \$env:POLSLHUB_OPEN_URL",
            ).apply {
                environment()["POLSLHUB_OPEN_URL"] = url
            }

        internal fun formatTrayNextLessonLine(
            lessons: List<Lesson>,
            nowMs: Long = DateTimeFormatters.nowMs(),
        ): String {
            val today = DateTimeFormatters.today(nowMs)
            val weekEnd = DateTimeFormatters.weekMonday(today).plus(6, DateTimeUnit.DAY)
            val nextToday = lessons
                .filter { lesson ->
                    DateTimeFormatters.toLocalDate(lesson.startEpochMs) == today &&
                        lesson.startEpochMs > nowMs
                }
                .minByOrNull { it.startEpochMs }

            if (nextToday != null) {
                val time = DateTimeFormatters.formatTime(nextToday.startEpochMs)
                val title = nextToday.courseName.trim().let {
                    if (it.length > 42) it.take(41).trimEnd() + "…" else it
                }
                val room = nextToday.room?.trim()?.takeIf { it.isNotEmpty() }?.let { " · s. $it" }.orEmpty()
                return "Następne: $time $title$room"
            }

            val hasLaterThisWeek = lessons.any { lesson ->
                val date = DateTimeFormatters.toLocalDate(lesson.startEpochMs)
                date > today && date <= weekEnd
            }
            return if (hasLaterThisWeek) {
                "Dziś brak zajęć"
            } else {
                "Brak zajęć do końca tygodnia"
            }
        }

        internal fun buildTrayMenuItems(
            nextLessonLine: String,
            autostartAvailable: Boolean,
            autostartEnabled: Boolean,
            onOpen: () -> Unit,
            onSyncNow: () -> Unit,
            onResetWindowBounds: () -> Unit,
            onToggleAutostart: (Boolean) -> Unit,
            onQuit: () -> Unit,
        ): List<NativeTrayMenuItem> = buildList {
            add(NativeTrayMenuItem.Action(label = "Pokaż PolslHub", isDefault = true, onClick = onOpen))
            add(NativeTrayMenuItem.Separator)
            add(NativeTrayMenuItem.Action(label = nextLessonLine, enabled = false, onClick = {}))
            add(NativeTrayMenuItem.Action(label = "Odśwież teraz", onClick = onSyncNow))
            add(NativeTrayMenuItem.Action(label = "Przywróć pozycję okna", onClick = onResetWindowBounds))
            add(NativeTrayMenuItem.Separator)
            if (autostartAvailable) {
                add(
                    NativeTrayMenuItem.Checkbox(
                        label = "Uruchamiaj z systemem",
                        checked = autostartEnabled,
                        onClick = { onToggleAutostart(!autostartEnabled) },
                    ),
                )
                add(NativeTrayMenuItem.Separator)
            }
            add(NativeTrayMenuItem.Action(label = "Zakończ", onClick = onQuit))
        }

        internal fun buildLinuxNotifySendCommand(title: String, body: String): List<String> = listOf(
            "notify-send",
            "--app-name=PolslHub",
            "--icon=polslhub",
            "--expire-time=$LINUX_NOTIFY_EXPIRE_MS",
            "--urgency=normal",
            "--",
            title.ifBlank { "PolslHub" },
            body,
        )

        internal fun buildLinuxGdbusNotifyCommand(title: String, body: String): List<String> = listOf(
            "gdbus",
            "call",
            "--session",
            "--dest",
            "org.freedesktop.Notifications",
            "--object-path",
            "/org/freedesktop/Notifications",
            "--method",
            "org.freedesktop.Notifications.Notify",
            "PolslHub",
            "0",
            "polslhub",
            title.ifBlank { "PolslHub" },
            body,
            "[]",
            "{}",
            LINUX_NOTIFY_EXPIRE_MS.toString(),
        )
    }
}
