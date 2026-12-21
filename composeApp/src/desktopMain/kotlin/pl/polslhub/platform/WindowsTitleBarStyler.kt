package pl.polslhub.platform

import pl.polslhub.ui.theme.presetBackgroundColor
import androidx.compose.ui.graphics.toArgb
import com.sun.jna.Function
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinDef.HMODULE
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.ptr.IntByReference
import pl.polslhub.app.ThemePreset
import java.awt.Window

/**
 * Styles the native Windows 10/11 window title bar (dark mode, caption background color,
 * and caption text color) via `dwmapi.dll` and native Win32 popup menus via `uxtheme.dll`
 * so they match the active [ThemePreset].
 *
 * Gracefully no-ops on non-Windows platforms and older Windows builds where newer DWM
 * attributes (35/36) or uxtheme dark mode ordinals are unsupported.
 */
object WindowsTitleBarStyler {
    private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
    private const val DWMWA_CAPTION_COLOR = 35
    private const val DWMWA_TEXT_COLOR = 36

    private const val UXTHEME_ORDINAL_ALLOW_DARK_MODE_FOR_WINDOW = 133L
    private const val UXTHEME_ORDINAL_SET_PREFERRED_APP_MODE = 135L
    private const val UXTHEME_ORDINAL_FLUSH_MENU_THEMES = 136L
    private const val PREFERRED_APP_MODE_FORCE_DARK = 2
    private const val PREFERRED_APP_MODE_FORCE_LIGHT = 3

    private interface Dwmapi : Library {
        fun DwmSetWindowAttribute(
            hwnd: HWND,
            dwAttribute: Int,
            pvAttribute: Pointer,
            cbAttribute: Int,
        ): Int
    }

    private interface Kernel32Ordinal : Library {
        fun GetProcAddress(hModule: HMODULE, lpProcName: Pointer): Pointer?
    }

    private data class UxThemeMenuFunctions(
        val allowDarkModeForWindow: Function?,
        val setPreferredAppMode: Function?,
        val flushMenuThemes: Function?,
    )

    private val isWindows: Boolean by lazy {
        System.getProperty("os.name")?.lowercase()?.contains("win") == true
    }

    private val dwmapi: Dwmapi? by lazy {
        if (!isWindows) return@lazy null
        runCatching { Native.load("dwmapi", Dwmapi::class.java) }.getOrNull()
    }

    private val uxthemeLibrary: NativeLibrary? by lazy {
        if (!isWindows) return@lazy null
        runCatching { NativeLibrary.getInstance("uxtheme") }.getOrNull()
    }

    private val uxthemeFunctions: UxThemeMenuFunctions? by lazy {
        if (!isWindows) return@lazy null
        runCatching {
            uxthemeLibrary ?: return@runCatching null
            val hMod = Kernel32.INSTANCE.GetModuleHandle("uxtheme.dll")
                ?: return@runCatching null
            val kernel32 = Native.load("kernel32", Kernel32Ordinal::class.java)
            val allowWindowPtr = kernel32.GetProcAddress(hMod, Pointer.createConstant(UXTHEME_ORDINAL_ALLOW_DARK_MODE_FOR_WINDOW))
            val setPreferredPtr = kernel32.GetProcAddress(hMod, Pointer.createConstant(UXTHEME_ORDINAL_SET_PREFERRED_APP_MODE))
            val flushPtr = kernel32.GetProcAddress(hMod, Pointer.createConstant(UXTHEME_ORDINAL_FLUSH_MENU_THEMES))
            UxThemeMenuFunctions(
                allowDarkModeForWindow = allowWindowPtr?.let { Function.getFunction(it, Function.ALT_CONVENTION) },
                setPreferredAppMode = setPreferredPtr?.let { Function.getFunction(it, Function.ALT_CONVENTION) },
                flushMenuThemes = flushPtr?.let { Function.getFunction(it, Function.ALT_CONVENTION) },
            )
        }.getOrNull()
    }

    fun apply(window: Window, preset: ThemePreset) {
        // Match the AWT/Swing backing frame to the active theme so startup and shutdown never flash white.
        runCatching {
            val bg = awtBackgroundColorFor(preset)
            window.background = bg
            if (window is javax.swing.RootPaneContainer) {
                window.rootPane?.background = bg
                window.contentPane?.background = bg
            }
        }
        if (!isWindows) return
        val hwnd = runCatching { Native.getComponentPointer(window)?.let(::HWND) }.getOrNull()
        applyNativeMenuThemeForWindow(hwnd = hwnd, isLight = preset.isLight)
        val api = dwmapi ?: return
        val targetHwnd = hwnd ?: return
        runCatching {
            val isDark = !preset.isLight
            setIntAttribute(api, targetHwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, if (isDark) 1 else 0)
            setIntAttribute(api, targetHwnd, DWMWA_CAPTION_COLOR, captionColorRefFor(preset))
            setIntAttribute(api, targetHwnd, DWMWA_TEXT_COLOR, textColorRefFor(preset))
        }
    }

    internal fun awtBackgroundColorFor(preset: ThemePreset): java.awt.Color =
        java.awt.Color(presetBackgroundColor(preset).toArgb())

    /**
     * Switches native Windows Win32 popup/context menu theming (`uxtheme.dll` ordinals #133/#135/#136)
     * between ForceLight (`3`) and ForceDark (`2`) and flushes menu themes immediately.
     */
    fun applyNativeMenuTheme(isLight: Boolean) {
        applyNativeMenuThemeForWindow(hwnd = null, isLight = isLight)
    }

    /**
     * Applies `SetPreferredAppMode` (#135), optional `AllowDarkModeForWindow` (#133),
     * and `FlushMenuThemes` (#136) for a specific Win32 owner window right before showing a popup menu.
     */
    fun applyNativeMenuThemeForWindow(hwnd: HWND?, isLight: Boolean) {
        if (!isWindows) return
        val fns = uxthemeFunctions ?: return
        runCatching {
            val mode = if (isLight) PREFERRED_APP_MODE_FORCE_LIGHT else PREFERRED_APP_MODE_FORCE_DARK
            fns.setPreferredAppMode?.invokeInt(arrayOf(mode))
            if (hwnd != null) {
                fns.allowDarkModeForWindow?.invokeInt(arrayOf(hwnd, if (isLight) 0 else 1))
            }
            fns.flushMenuThemes?.invokeVoid(emptyArray())
        }
    }

    private fun setIntAttribute(api: Dwmapi, hwnd: HWND, attribute: Int, value: Int) {
        runCatching {
            val ref = IntByReference(value)
            api.DwmSetWindowAttribute(hwnd, attribute, ref.pointer, 4)
        }
    }

    internal fun captionColorRefFor(preset: ThemePreset): Int {
        val bg = awtBackgroundColorFor(preset)
        return rgbToColorRef(bg.red, bg.green, bg.blue)
    }

    private fun textColorRefFor(preset: ThemePreset): Int = when {
        preset.isLight -> rgbToColorRef(0x0F, 0x17, 0x2A)
        else -> rgbToColorRef(0xF4, 0xF4, 0xF5)
    }

    /**
     * Converts 8-bit RGB channels to Windows GDI `COLORREF` (`0x00BBGGRR`).
     */
    private fun rgbToColorRef(red: Int, green: Int, blue: Int): Int =
        ((blue and 0xFF) shl 16) or ((green and 0xFF) shl 8) or (red and 0xFF)
}
