package pl.polslhub.platform

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinDef.HINSTANCE
import com.sun.jna.platform.win32.WinDef.HMENU
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.POINT
import com.sun.jna.platform.win32.WinDef.UINT_PTR
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.SwingUtilities

sealed class NativeTrayMenuItem {
    data class Action(
        val label: String,
        val enabled: Boolean = true,
        val isDefault: Boolean = false,
        val onClick: () -> Unit,
    ) : NativeTrayMenuItem()

    data class Checkbox(
        val label: String,
        val checked: Boolean,
        val enabled: Boolean = true,
        val onClick: () -> Unit,
    ) : NativeTrayMenuItem()

    data object Separator : NativeTrayMenuItem()
}

internal data class MappedNativeTrayMenuItem(
    val commandId: Int,
    val flags: Int,
    val label: String?,
    val isDefault: Boolean = false,
    val onClick: (() -> Unit)?,
)

/**
 * Pure Win32 `HMENU` context menu for Windows 11 system tray icons.
 *
 * Java AWT's `PopupMenu` relies on legacy `MF_OWNERDRAW` GDI menus that ignore
 * `uxtheme.dll` dark mode and Windows 11 rounded corners. Using `CreatePopupMenu()` +
 * `AppendMenuW(MF_STRING)` + `TrackPopupMenuEx()` on a persistent hidden top-level
 * `"STATIC"` window lets Windows 11 render its native rounded light/dark menu.
 */
object WindowsNativeTrayMenu {
    internal const val MF_STRING = 0x0000
    internal const val MF_GRAYED = 0x0001
    internal const val MF_UNCHECKED = 0x0000
    internal const val MF_CHECKED = 0x0008
    internal const val MF_SEPARATOR = 0x0800

    private const val TPM_RIGHTBUTTON = 0x0002
    private const val TPM_BOTTOMALIGN = 0x0020
    private const val TPM_NONOTIFY = 0x0080
    private const val TPM_RETURNCMD = 0x0100

    private const val WS_EX_TOOLWINDOW = 0x00000080
    private const val WS_POPUP = 0x80000000.toInt()
    private const val WM_NULL = 0x0000
    private const val PM_REMOVE = 0x0001

    private interface User32Menu : StdCallLibrary {
        fun CreatePopupMenu(): HMENU?

        fun AppendMenuW(
            hMenu: HMENU,
            uFlags: Int,
            uIDNewItem: UINT_PTR,
            lpNewItem: WString?,
        ): Boolean

        fun SetMenuDefaultItem(
            hMenu: HMENU,
            uItem: Int,
            fByPos: Int,
        ): Boolean

        fun TrackPopupMenuEx(
            hMenu: HMENU,
            uFlags: Int,
            x: Int,
            y: Int,
            hwnd: HWND,
            lptpm: Pointer?,
        ): Int

        fun DestroyMenu(hMenu: HMENU): Boolean

        fun CreateWindowExW(
            dwExStyle: Int,
            lpClassName: WString,
            lpWindowName: WString,
            dwStyle: Int,
            x: Int,
            y: Int,
            nWidth: Int,
            nHeight: Int,
            hWndParent: HWND?,
            hMenu: HMENU?,
            hInstance: HINSTANCE?,
            lpParam: Pointer?,
        ): HWND?

        fun DestroyWindow(hWnd: HWND): Boolean

        fun SetForegroundWindow(hWnd: HWND): Boolean

        fun PostMessageW(
            hWnd: HWND,
            msg: Int,
            wParam: WPARAM,
            lParam: LPARAM,
        ): Boolean

        fun GetCursorPos(lpPoint: POINT): Boolean

        fun PeekMessageW(
            lpMsg: WinUser.MSG,
            hWnd: HWND?,
            wMsgFilterMin: Int,
            wMsgFilterMax: Int,
            wRemoveMsg: Int,
        ): Boolean

        fun TranslateMessage(lpMsg: WinUser.MSG): Boolean

        fun DispatchMessageW(lpMsg: WinUser.MSG): LRESULT
    }

    internal val isWindows: Boolean by lazy {
        System.getProperty("os.name")?.lowercase()?.contains("win") == true
    }

    private val user32: User32Menu? by lazy {
        if (!isWindows) return@lazy null
        runCatching {
            Native.load("user32", User32Menu::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }.getOrNull()
    }

    private val menuOpen = AtomicBoolean(false)

    @Volatile
    private var executor: ExecutorService? = null

    // Accessed exclusively on the dedicated "polslhub-win32-tray-menu" thread.
    private var ownerHwnd: HWND? = null

    @Synchronized
    private fun ensureExecutor(): ExecutorService {
        val existing = executor
        if (existing != null && !existing.isShutdown) return existing
        val created = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "polslhub-win32-tray-menu").apply { isDaemon = true }
        }
        executor = created
        return created
    }

    internal fun mapMenuItems(items: List<NativeTrayMenuItem>): List<MappedNativeTrayMenuItem> {
        var nextCommandId = 1
        return items.map { item ->
            when (item) {
                NativeTrayMenuItem.Separator -> MappedNativeTrayMenuItem(
                    commandId = 0,
                    flags = MF_SEPARATOR,
                    label = null,
                    onClick = null,
                )

                is NativeTrayMenuItem.Action -> {
                    val cmdId = nextCommandId++
                    MappedNativeTrayMenuItem(
                        commandId = cmdId,
                        flags = if (item.enabled) MF_STRING else (MF_STRING or MF_GRAYED),
                        label = item.label,
                        isDefault = item.isDefault && item.enabled,
                        onClick = if (item.enabled) item.onClick else null,
                    )
                }

                is NativeTrayMenuItem.Checkbox -> {
                    val cmdId = nextCommandId++
                    val checkFlag = if (item.checked) MF_CHECKED else MF_UNCHECKED
                    val enableFlag = if (item.enabled) 0 else MF_GRAYED
                    MappedNativeTrayMenuItem(
                        commandId = cmdId,
                        flags = MF_STRING or checkFlag or enableFlag,
                        label = item.label,
                        isDefault = false,
                        onClick = if (item.enabled) item.onClick else null,
                    )
                }
            }
        }
    }

    fun show(isLight: Boolean, items: List<NativeTrayMenuItem>) {
        if (!isWindows || items.isEmpty()) return
        val api = user32 ?: return
        if (!menuOpen.compareAndSet(false, true)) return

        val exec = runCatching { ensureExecutor() }.getOrElse {
            menuOpen.set(false)
            return
        }
        runCatching {
            exec.execute {
                try {
                    showOnWin32Thread(api = api, isLight = isLight, items = items)
                } finally {
                    menuOpen.set(false)
                }
            }
        }.onFailure {
            menuOpen.set(false)
        }
    }

    /**
     * Ensures the hidden Win32 owner window can be created/themed on the menu thread.
     * Primarily useful in tests and warm-up paths.
     */
    internal fun warmUpForTheme(isLight: Boolean) {
        if (!isWindows) return
        val api = user32 ?: return
        val exec = ensureExecutor()
        val future = exec.submit {
            val hwnd = getOrCreateOwnerWindow(api)
            WindowsTitleBarStyler.applyNativeMenuThemeForWindow(hwnd = hwnd, isLight = isLight)
            pumpMessages(api)
        }
        runCatching { future.get(2, TimeUnit.SECONDS) }
    }

    fun dispose() {
        val execToClose: ExecutorService?
        synchronized(this) {
            execToClose = executor
            executor = null
        }
        if (execToClose != null && !execToClose.isShutdown) {
            val api = user32
            runCatching {
                execToClose.execute {
                    val hwnd = ownerHwnd
                    ownerHwnd = null
                    if (hwnd != null && api != null) {
                        runCatching { api.DestroyWindow(hwnd) }
                        pumpMessages(api)
                    }
                }
                execToClose.shutdown()
                execToClose.awaitTermination(500, TimeUnit.MILLISECONDS)
            }
        }
        menuOpen.set(false)
    }

    private fun showOnWin32Thread(
        api: User32Menu,
        isLight: Boolean,
        items: List<NativeTrayMenuItem>,
    ) {
        val hwnd = getOrCreateOwnerWindow(api) ?: return
        WindowsTitleBarStyler.applyNativeMenuThemeForWindow(hwnd = hwnd, isLight = isLight)

        val pt = POINT()
        if (!api.GetCursorPos(pt)) return

        val hMenu = api.CreatePopupMenu() ?: return
        val mapped = mapMenuItems(items)
        try {
            for (entry in mapped) {
                api.AppendMenuW(
                    hMenu = hMenu,
                    uFlags = entry.flags,
                    uIDNewItem = UINT_PTR(entry.commandId.toLong()),
                    lpNewItem = entry.label?.let(::WString),
                )
            }
            val defaultEntry = mapped.firstOrNull { it.isDefault && it.commandId > 0 }
            if (defaultEntry != null) {
                api.SetMenuDefaultItem(hMenu, defaultEntry.commandId, 0)
            }

            api.SetForegroundWindow(hwnd)
            val flags = TPM_RETURNCMD or TPM_RIGHTBUTTON or TPM_NONOTIFY or TPM_BOTTOMALIGN
            val selectedId = api.TrackPopupMenuEx(hMenu, flags, pt.x, pt.y, hwnd, null)
            api.PostMessageW(hwnd, WM_NULL, WPARAM(0), LPARAM(0))
            pumpMessages(api)

            if (selectedId > 0) {
                val action = mapped.firstOrNull { it.commandId == selectedId }?.onClick
                if (action != null) {
                    SwingUtilities.invokeLater { action() }
                }
            }
        } finally {
            runCatching { api.DestroyMenu(hMenu) }
        }
    }

    private fun getOrCreateOwnerWindow(api: User32Menu): HWND? {
        ownerHwnd?.let { return it }
        val hInstance = runCatching { Kernel32.INSTANCE.GetModuleHandle(null) }.getOrNull()
        val created = runCatching {
            api.CreateWindowExW(
                dwExStyle = WS_EX_TOOLWINDOW,
                lpClassName = WString("STATIC"),
                lpWindowName = WString("PolslHubTrayMenuOwner"),
                dwStyle = WS_POPUP,
                x = 0,
                y = 0,
                nWidth = 0,
                nHeight = 0,
                hWndParent = null,
                hMenu = null,
                hInstance = hInstance,
                lpParam = null,
            )
        }.getOrNull()
        ownerHwnd = created
        return created
    }

    private fun pumpMessages(api: User32Menu) {
        val msg = WinUser.MSG()
        while (api.PeekMessageW(msg, null, 0, 0, PM_REMOVE)) {
            api.TranslateMessage(msg)
            api.DispatchMessageW(msg)
        }
    }
}
