package pl.polslhub.platform

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import java.util.concurrent.TimeUnit

/** Reads the OS light/dark preference on desktop platforms. */
internal object DesktopSystemTheme {
    private const val WIN_PERSONALIZE_KEY =
        "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize"
    private const val WIN_APPS_USE_LIGHT_THEME = "AppsUseLightTheme"

    fun isDark(): Boolean = when {
        DesktopOs.isWindows -> readWindowsIsDark() ?: true
        DesktopOs.isMac -> readMacIsDark() ?: false
        DesktopOs.isLinux -> readLinuxIsDark() ?: true
        else -> true
    }

    internal fun parseWindowsAppsUseLightTheme(value: Int?): Boolean? =
        value?.let { it == 0 }

    internal fun parseLinuxColorScheme(output: String?): Boolean? {
        val text = output?.lowercase()?.trim().orEmpty()
        return when {
            "prefer-dark" in text -> true
            "prefer-light" in text || text == "'default'" || text == "default" -> false
            else -> null
        }
    }

    internal fun parseMacInterfaceStyle(output: String?, exitCode: Int): Boolean? =
        if (exitCode == 0 && output?.contains("dark", ignoreCase = true) == true) true else false

    private fun readWindowsIsDark(): Boolean? = runCatching {
        val value = Advapi32Util.registryGetIntValue(
            WinReg.HKEY_CURRENT_USER,
            WIN_PERSONALIZE_KEY,
            WIN_APPS_USE_LIGHT_THEME,
        )
        parseWindowsAppsUseLightTheme(value)
    }.getOrNull()

    private fun readMacIsDark(): Boolean? = runCatching {
        val (code, out) = runCommand("defaults", "read", "-g", "AppleInterfaceStyle")
        parseMacInterfaceStyle(out, code)
    }.getOrNull()

    private fun readLinuxIsDark(): Boolean? = runCatching {
        val (code, out) = runCommand("gsettings", "get", "org.gnome.desktop.interface", "color-scheme")
        if (code == 0) {
            parseLinuxColorScheme(out)?.let { return@runCatching it }
        }
        val (gtkCode, gtkOut) = runCommand("gsettings", "get", "org.gnome.desktop.interface", "gtk-theme")
        if (gtkCode == 0 && gtkOut.contains("dark", ignoreCase = true)) true else null
    }.getOrNull()

    private fun runCommand(vararg command: String): Pair<Int, String> {
        val process = ProcessBuilder(*command)
            .redirectErrorStream(true)
            .start()
        val finished = process.waitFor(1_500L, TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroyForcibly()
            return -1 to ""
        }
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return process.exitValue() to output
    }
}
