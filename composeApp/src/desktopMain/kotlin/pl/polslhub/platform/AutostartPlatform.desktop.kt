package pl.polslhub.platform

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import java.io.File

actual object DesktopAutostart {
    private const val RUN_KEY = """Software\Microsoft\Windows\CurrentVersion\Run"""
    private const val VALUE_NAME = "PolslHub"

    private val isWindows: Boolean by lazy {
        System.getProperty("os.name")?.lowercase()?.contains("win") == true
    }

    actual val isSupported: Boolean
        get() = isWindows

    actual fun isEnabled(): Boolean {
        if (!isWindows) return false
        return runCatching {
            Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, RUN_KEY) &&
                Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)
        }.getOrDefault(false)
    }

    actual fun setEnabled(enabled: Boolean): Boolean {
        if (!isWindows) return false
        return if (enabled) {
            val exePath = resolveExecutablePath(ProcessHandle.current().info().command().orElse(null))
                ?: return false
            runCatching {
                if (!Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, RUN_KEY)) {
                    Advapi32Util.registryCreateKey(WinReg.HKEY_CURRENT_USER, RUN_KEY)
                }
                Advapi32Util.registrySetStringValue(
                    WinReg.HKEY_CURRENT_USER,
                    RUN_KEY,
                    VALUE_NAME,
                    "\"$exePath\" --minimized",
                )
                true
            }.getOrDefault(false)
        } else {
            runCatching {
                if (Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)) {
                    Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)
                }
                true
            }.getOrDefault(false)
        }
    }

    internal fun resolveExecutablePath(command: String?): String? {
        val trimmed = command?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val fileName = File(trimmed).name
        if (!fileName.endsWith(".exe", ignoreCase = true)) return null
        if (fileName.equals("java.exe", ignoreCase = true) || fileName.equals("javaw.exe", ignoreCase = true)) {
            return null
        }
        return trimmed
    }
}
