package pl.polslhub.platform

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

actual object DesktopAutostart {
    private const val RUN_KEY = """Software\Microsoft\Windows\CurrentVersion\Run"""
    private const val VALUE_NAME = "PolslHub"
    private const val LINUX_DESKTOP_FILE_NAME = "polslhub.desktop"

    actual val isSupported: Boolean
        get() = DesktopOs.isWindows || DesktopOs.isLinux

    actual fun isEnabled(): Boolean = when {
        DesktopOs.isWindows -> runCatching {
            Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, RUN_KEY) &&
                Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE_NAME)
        }.getOrDefault(false)
        DesktopOs.isLinux -> runCatching {
            Files.isRegularFile(linuxAutostartFile())
        }.getOrDefault(false)
        else -> false
    }

    actual fun setEnabled(enabled: Boolean): Boolean = when {
        DesktopOs.isWindows -> setWindowsAutostart(enabled)
        DesktopOs.isLinux -> setLinuxAutostart(enabled)
        else -> false
    }

    private fun setWindowsAutostart(enabled: Boolean): Boolean {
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

    private fun setLinuxAutostart(
        enabled: Boolean,
        targetFile: Path = linuxAutostartFile(),
        executablePath: String? = resolveLinuxExecutablePath(ProcessHandle.current().info().command().orElse(null)),
        startMinimized: Boolean = PlatformInfo.supportsTray,
    ): Boolean {
        return if (enabled) {
            val exec = executablePath ?: return false
            runCatching {
                targetFile.parent?.let { Files.createDirectories(it) }
                Files.writeString(
                    targetFile,
                    buildLinuxDesktopEntry(executablePath = exec, startMinimized = startMinimized),
                    Charsets.UTF_8,
                )
                true
            }.getOrDefault(false)
        } else {
            runCatching {
                Files.deleteIfExists(targetFile)
                true
            }.getOrDefault(false)
        }
    }

    internal fun linuxAutostartFile(
        xdgConfigHome: String? = System.getenv("XDG_CONFIG_HOME"),
        userHome: String = System.getProperty("user.home", "."),
    ): Path {
        val configBase = xdgConfigHome?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { Paths.get(it) }
            ?: Paths.get(userHome, ".config")
        return configBase.resolve("autostart").resolve(LINUX_DESKTOP_FILE_NAME)
    }

    internal fun buildLinuxDesktopEntry(
        executablePath: String,
        startMinimized: Boolean,
    ): String {
        val escapedPath = executablePath
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        val execLine = if (startMinimized) "\"$escapedPath\" --minimized" else "\"$escapedPath\""
        return buildString {
            appendLine("[Desktop Entry]")
            appendLine("Type=Application")
            appendLine("Name=PolslHub")
            appendLine("Comment=Plan zajęć, oceny i Moodle Politechniki Śląskiej")
            appendLine("Exec=$execLine")
            appendLine("Icon=polslhub")
            appendLine("Terminal=false")
            appendLine("Categories=Education;Utility;")
            appendLine("X-GNOME-Autostart-enabled=true")
        }
    }

    internal fun resolveExecutablePath(command: String?): String? {
        val trimmed = command?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val fileName = trimmed.substringAfterLast('\\').substringAfterLast('/')
        if (!fileName.endsWith(".exe", ignoreCase = true)) return null
        if (fileName.equals("java.exe", ignoreCase = true) || fileName.equals("javaw.exe", ignoreCase = true)) {
            return null
        }
        return trimmed
    }

    internal fun resolveLinuxExecutablePath(command: String?): String? {
        val trimmed = command?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val fileName = trimmed.substringAfterLast('/').substringAfterLast('\\')
        if (fileName.isEmpty()) return null
        if (fileName.equals("java", ignoreCase = true) ||
            fileName.equals("javaw", ignoreCase = true) ||
            fileName.equals("java.exe", ignoreCase = true) ||
            fileName.equals("javaw.exe", ignoreCase = true)
        ) {
            return null
        }
        return trimmed
    }
}
