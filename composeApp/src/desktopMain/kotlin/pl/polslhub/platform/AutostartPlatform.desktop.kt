package pl.polslhub.platform

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit

actual object DesktopAutostart {
    internal const val WINDOWS_RUN_KEY = """HKCU\Software\Microsoft\Windows\CurrentVersion\Run"""
    internal const val VALUE_NAME = "PolslHub"
    private const val LINUX_DESKTOP_FILE_NAME = "polslhub.desktop"
    private const val REG_TIMEOUT_SECONDS = 5L

    actual val isSupported: Boolean
        get() = PlatformInfo.supportsAutostart

    actual val isAvailable: Boolean
        get() = isSupported && resolveInstalledLauncherPath() != null

    actual fun isEnabled(): Boolean = when {
        DesktopOs.isWindows -> isWindowsAutostartEnabled()
        else -> false
    }

    actual fun setEnabled(enabled: Boolean): Boolean = when {
        DesktopOs.isWindows -> setWindowsAutostart(enabled)
        else -> false
    }

    internal fun resolveInstalledLauncherPath(
        jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
    ): String? = resolveExecutablePath(jpackageAppPath)

    internal fun buildRegistryValueData(launcherPath: String): String =
        "\"$launcherPath\" --minimized"

    internal fun buildRegQueryCommand(): List<String> =
        listOf("reg", "query", WINDOWS_RUN_KEY, "/v", VALUE_NAME)

    internal fun buildRegAddCommand(launcherPath: String): List<String> {
        val cleanPath = launcherPath.replace("\"", "")
        // Windows ProcessBuilder wraps args containing spaces in "..." without escaping inner quotes,
        // so explicit \" escaping is required for reg.exe to store a quoted path + --minimized.
        val escapedData = """\"$cleanPath\" --minimized"""
        return listOf("reg", "add", WINDOWS_RUN_KEY, "/v", VALUE_NAME, "/t", "REG_SZ", "/d", escapedData, "/f")
    }

    internal fun buildRegDeleteCommand(): List<String> =
        listOf("reg", "delete", WINDOWS_RUN_KEY, "/v", VALUE_NAME, "/f")

    internal fun isWindowsAutostartEnabled(
        runner: (List<String>) -> Pair<Int, String> = ::runProcess,
    ): Boolean {
        val (exitCode, output) = runner(buildRegQueryCommand())
        return exitCode == 0 && output.contains(VALUE_NAME, ignoreCase = true)
    }

    internal fun setWindowsAutostart(
        enabled: Boolean,
        launcherPath: String? = resolveInstalledLauncherPath(),
        runner: (List<String>) -> Pair<Int, String> = ::runProcess,
    ): Boolean {
        return if (enabled) {
            val exePath = launcherPath ?: return false
            val (exitCode, _) = runner(buildRegAddCommand(exePath))
            exitCode == 0
        } else {
            if (!isWindowsAutostartEnabled(runner)) return true
            val (exitCode, _) = runner(buildRegDeleteCommand())
            exitCode == 0
        }
    }

    private fun runProcess(command: List<String>): Pair<Int, String> = runCatching {
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val finished = process.waitFor(REG_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            return -1 to ""
        }
        process.exitValue() to output
    }.getOrDefault(-1 to "")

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
