package pl.polslhub.platform

import com.sun.jna.Native
import com.sun.jna.WString
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import pl.polslhub.AppDestination
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO

internal enum class WindowsNotificationDelivery {
    NATIVE_WINDOWS,
    IN_APP_TOAST,
}

internal data class ProtocolOpenTarget(
    val destination: AppDestination,
    val itemId: String? = null,
)

internal interface WindowsRegistryWriter {
    fun ensureKey(subKey: String)
    fun setStringValue(subKey: String, valueName: String?, value: String)
}

private object Advapi32RegistryWriter : WindowsRegistryWriter {
    override fun ensureKey(subKey: String) {
        Advapi32Util.registryCreateKey(WinReg.HKEY_CURRENT_USER, subKey)
    }

    override fun setStringValue(subKey: String, valueName: String?, value: String) {
        Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, subKey, valueName, value)
    }
}

private interface Shell32AppUserModelId : StdCallLibrary {
    fun SetCurrentProcessExplicitAppUserModelID(appID: WString): Int
}

internal object PolslHubProtocolUri {
    const val SCHEME = "polslhub"
    const val HOST_OPEN = "open"
    private const val MAX_URI_LENGTH = 512
    private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9._:=+/-]{1,160}$")

    private val TAB_TO_DESTINATION: Map<String, AppDestination> = mapOf(
        "plan" to AppDestination.TIMETABLE,
        "timetable" to AppDestination.TIMETABLE,
        "changes" to AppDestination.CHANGES,
        "grades" to AppDestination.GRADES,
        "deadlines" to AppDestination.DEADLINES,
        "mail" to AppDestination.MAIL,
        "courses" to AppDestination.COURSES,
        "notes" to AppDestination.NOTES,
        "settings" to AppDestination.SETTINGS,
    )

    fun destinationForChannel(channel: NotificationChannelKind): AppDestination = when (channel) {
        NotificationChannelKind.PLAN_CHANGES, NotificationChannelKind.LESSONS -> AppDestination.TIMETABLE
        NotificationChannelKind.GRADES -> AppDestination.GRADES
        NotificationChannelKind.DEADLINES -> AppDestination.DEADLINES
        NotificationChannelKind.MAIL -> AppDestination.MAIL
    }

    fun tabNameForDestination(destination: AppDestination): String = when (destination) {
        AppDestination.TIMETABLE -> "plan"
        AppDestination.CHANGES -> "changes"
        AppDestination.GRADES -> "grades"
        AppDestination.DEADLINES -> "deadlines"
        AppDestination.MAIL -> "mail"
        AppDestination.COURSES -> "courses"
        AppDestination.NOTES -> "notes"
        AppDestination.SETTINGS -> "settings"
    }

    fun sanitizeItemId(itemId: String?): String? {
        val trimmed = itemId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return trimmed.takeIf { SAFE_ID_REGEX.matches(it) }
    }

    fun buildUri(destination: AppDestination, itemId: String? = null): String {
        val tab = tabNameForDestination(destination)
        val safeId = sanitizeItemId(itemId)
        return if (safeId != null) {
            val encodedId = URLEncoder.encode(safeId, Charsets.UTF_8.name())
            "$SCHEME://$HOST_OPEN?tab=$tab&id=$encodedId"
        } else {
            "$SCHEME://$HOST_OPEN?tab=$tab"
        }
    }

    /**
     * Validates and parses a `polslhub://open?tab=...&id=...` URI against a strict whitelist.
     * Returns null for unknown schemes, hosts, paths, tabs, malformed IDs, or control characters.
     */
    fun parse(raw: String?): ProtocolOpenTarget? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (trimmed.length > MAX_URI_LENGTH) return null
        if (trimmed.any { it.code < 0x20 || it.code == 0x7F }) return null

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!uri.scheme.equals(SCHEME, ignoreCase = true)) return null
        if (!uri.host.equals(HOST_OPEN, ignoreCase = true)) return null
        val path = uri.rawPath.orEmpty()
        if (path.isNotEmpty() && path != "/") return null
        if (!uri.rawUserInfo.isNullOrEmpty() || uri.port != -1 || uri.rawFragment != null) return null

        val query = uri.rawQuery?.takeIf { it.isNotEmpty() } ?: return null
        var destination: AppDestination? = null
        var itemId: String? = null

        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
            val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
            val key = runCatching { URLDecoder.decode(rawKey, Charsets.UTF_8.name()) }.getOrNull()?.lowercase()
                ?: return null
            val value = runCatching { URLDecoder.decode(rawVal, Charsets.UTF_8.name()) }.getOrNull()
                ?: return null

            when (key) {
                "tab" -> {
                    destination = TAB_TO_DESTINATION[value.lowercase()] ?: return null
                }
                "id" -> {
                    if (value.isNotEmpty()) {
                        itemId = sanitizeItemId(value) ?: return null
                    }
                }
                else -> return null
            }
        }

        val resolvedDest = destination ?: return null
        return ProtocolOpenTarget(destination = resolvedDest, itemId = itemId)
    }

    fun findInArgs(args: Array<String>): ProtocolOpenTarget? =
        args.firstNotNullOfOrNull { parse(it) }
}

internal object WindowsToastXml {
    const val TRAY_HINT_NOTIFICATION_ID = 1998
    const val TEST_NOTIFICATION_ID = 1999

    fun actionLabelFor(notification: InAppNotification): String? {
        if (notification.id == TRAY_HINT_NOTIFICATION_ID) return null
        return when (notification.channel) {
            NotificationChannelKind.PLAN_CHANGES, NotificationChannelKind.LESSONS -> "Otwórz plan"
            NotificationChannelKind.GRADES -> "Pokaż oceny"
            NotificationChannelKind.DEADLINES -> "Pokaż termin"
            NotificationChannelKind.MAIL -> "Otwórz pocztę"
        }
    }

    fun escapeXml(text: String): String = buildString(text.length) {
        for (ch in text) {
            val code = ch.code
            val validXmlChar = code == 0x09 ||
                code == 0x0A ||
                code == 0x0D ||
                (code in 0x20..0xD7FF) ||
                (code in 0xE000..0xFFFD)
            if (!validXmlChar) continue
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    fun buildToastXml(notification: InAppNotification): String {
        val destination = PolslHubProtocolUri.destinationForChannel(notification.channel)
        val launchUri = PolslHubProtocolUri.buildUri(destination, notification.targetId)
        val escapedLaunch = escapeXml(launchUri)
        val escapedTitle = escapeXml(notification.title.ifBlank { WindowsToastManager.DISPLAY_NAME })
        val escapedBody = escapeXml(notification.body)
        val actionLabel = actionLabelFor(notification)

        return buildString {
            append("<toast launch=\"").append(escapedLaunch).append("\" activationType=\"protocol\">")
            append("<visual><binding template=\"ToastGeneric\">")
            append("<text>").append(escapedTitle).append("</text>")
            append("<text>").append(escapedBody).append("</text>")
            append("</binding></visual>")
            if (actionLabel != null) {
                append("<actions>")
                append("<action content=\"").append(escapeXml(actionLabel))
                append("\" activationType=\"protocol\" arguments=\"").append(escapedLaunch).append("\" />")
                append("</actions>")
            }
            append("</toast>")
        }
    }
}

internal object WindowsToastManager {
    const val APP_USER_MODEL_ID = "pl.polslhub.PolslHub"
    const val DISPLAY_NAME = "PolslHub"
    const val HKCU_AUMID_KEY = """Software\Classes\AppUserModelId\pl.polslhub.PolslHub"""
    const val HKCU_PROTOCOL_KEY = """Software\Classes\polslhub"""
    const val HKCU_PROTOCOL_COMMAND_KEY = """Software\Classes\polslhub\shell\open\command"""
    private const val TOAST_TIMEOUT_SECONDS = 10L

    internal val TOAST_POWERSHELL_SCRIPT: String = listOf(
        "${'$'}ErrorActionPreference = 'Stop'",
        "${'$'}b64 = [Console]::In.ReadToEnd().Trim()",
        "if (-not ${'$'}b64) { throw 'Empty toast XML payload' }",
        "${'$'}xmlText = [System.Text.Encoding]::UTF8.GetString([System.Convert]::FromBase64String(${'$'}b64))",
        "[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null",
        "[Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] | Out-Null",
        "${'$'}xml = New-Object Windows.Data.Xml.Dom.XmlDocument",
        "${'$'}xml.LoadXml(${'$'}xmlText)",
        "${'$'}toast = New-Object Windows.UI.Notifications.ToastNotification ${'$'}xml",
        "[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('$APP_USER_MODEL_ID').Show(${'$'}toast)",
    ).joinToString("; ")

    fun isPackagedApp(jpackageAppPath: String? = System.getProperty("jpackage.app-path")): Boolean =
        DesktopOs.isWindows && DesktopAutostart.resolveInstalledLauncherPath(jpackageAppPath) != null

    fun selectDelivery(
        style: DesktopNotificationStyle,
        windowVisible: Boolean,
        windowMinimized: Boolean,
        windowFocused: Boolean,
        isWindows: Boolean = DesktopOs.isWindows,
        isPackaged: Boolean = isPackagedApp(),
    ): WindowsNotificationDelivery {
        if (!isWindows || !isPackaged) return WindowsNotificationDelivery.IN_APP_TOAST
        return when (style) {
            DesktopNotificationStyle.IN_APP -> WindowsNotificationDelivery.IN_APP_TOAST
            DesktopNotificationStyle.SYSTEM -> WindowsNotificationDelivery.NATIVE_WINDOWS
            DesktopNotificationStyle.AUTO -> {
                val lookingAtApp = windowVisible && !windowMinimized && windowFocused
                if (lookingAtApp) {
                    WindowsNotificationDelivery.IN_APP_TOAST
                } else {
                    WindowsNotificationDelivery.NATIVE_WINDOWS
                }
            }
        }
    }

    fun toastIconFile(
        appData: String? = System.getenv("APPDATA"),
        userHome: String = System.getProperty("user.home", "."),
    ): File {
        val dir = if (!appData.isNullOrBlank()) {
            File(appData, "PolslHub")
        } else {
            File(userHome, ".polslhub")
        }
        return File(dir, "toast-icon.png")
    }

    fun setCurrentProcessAppUserModelId(
        jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
    ): Boolean {
        if (!isPackagedApp(jpackageAppPath)) return false
        return runCatching {
            val shell32 = Native.load("shell32", Shell32AppUserModelId::class.java, W32APIOptions.DEFAULT_OPTIONS)
            shell32.SetCurrentProcessExplicitAppUserModelID(WString(APP_USER_MODEL_ID)) == 0
        }.getOrDefault(false)
    }

    fun syncToastIcon(
        variant: AppIconVariant,
        targetFile: File = toastIconFile(),
    ): Boolean = runCatching {
        targetFile.parentFile?.mkdirs()
        val image = loadDesktopIconImage(variant, tray = false)
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        ImageIO.write(image, "PNG", tmpFile)
        Files.move(tmpFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        true
    }.getOrDefault(false)

    fun registerIfPackaged(
        variant: AppIconVariant,
        jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
        iconFile: File = toastIconFile(),
        registryWriter: WindowsRegistryWriter = Advapi32RegistryWriter,
        isWindows: Boolean = DesktopOs.isWindows,
        iconSync: (AppIconVariant, File) -> Boolean = ::syncToastIcon,
    ): Boolean {
        if (!isWindows) return false
        val exePath = DesktopAutostart.resolveInstalledLauncherPath(jpackageAppPath) ?: return false
        val cleanExePath = exePath.replace("\"", "")
        iconSync(variant, iconFile)

        return runCatching {
            registryWriter.ensureKey(HKCU_AUMID_KEY)
            registryWriter.setStringValue(HKCU_AUMID_KEY, "DisplayName", DISPLAY_NAME)
            registryWriter.setStringValue(HKCU_AUMID_KEY, "IconUri", iconFile.absolutePath)

            registryWriter.ensureKey(HKCU_PROTOCOL_KEY)
            registryWriter.setStringValue(HKCU_PROTOCOL_KEY, null, "URL:PolslHub Protocol")
            registryWriter.setStringValue(HKCU_PROTOCOL_KEY, "URL Protocol", "")

            registryWriter.ensureKey(HKCU_PROTOCOL_COMMAND_KEY)
            registryWriter.setStringValue(HKCU_PROTOCOL_COMMAND_KEY, null, "\"$cleanExePath\" \"%1\"")
            true
        }.getOrDefault(false)
    }

    fun buildPowerShellCommand(): List<String> = listOf(
        "powershell.exe",
        "-NoProfile",
        "-NonInteractive",
        "-WindowStyle",
        "Hidden",
        "-ExecutionPolicy",
        "Bypass",
        "-Command",
        TOAST_POWERSHELL_SCRIPT,
    )

    fun showNativeToast(
        notification: InAppNotification,
        isPackaged: Boolean = isPackagedApp(),
    ): Boolean {
        if (!DesktopOs.isWindows || !isPackaged) return false
        val xml = WindowsToastXml.buildToastXml(notification)
        val b64 = Base64.getEncoder().encodeToString(xml.toByteArray(Charsets.UTF_8))
        return runCatching {
            val process = ProcessBuilder(buildPowerShellCommand())
                .redirectErrorStream(true)
                .start()
            process.outputStream.use { out ->
                out.write(b64.toByteArray(Charsets.US_ASCII))
                out.flush()
            }
            // Drain combined stdout/stderr so PowerShell cannot block on a full pipe buffer.
            process.inputStream.bufferedReader().use { it.readText() }
            val finished = process.waitFor(TOAST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return false
            }
            process.exitValue() == 0
        }.getOrDefault(false)
    }
}
