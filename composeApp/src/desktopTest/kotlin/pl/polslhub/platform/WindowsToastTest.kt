package pl.polslhub.platform

import pl.polslhub.AppDestination
import java.io.File
import java.nio.file.Files
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsToastTest {

    @Test
    fun buildsWellFormedToastXmlWithActionsPerChannel() {
        val cases = listOf(
            NotificationChannelKind.PLAN_CHANGES to ("plan" to "Otwórz plan"),
            NotificationChannelKind.GRADES to ("grades" to "Pokaż oceny"),
            NotificationChannelKind.DEADLINES to ("deadlines" to "Pokaż termin"),
            NotificationChannelKind.MAIL to ("mail" to "Otwórz pocztę"),
            NotificationChannelKind.LESSONS to ("plan" to "Otwórz plan"),
        )

        val factory = DocumentBuilderFactory.newInstance()
        for ((channel, expected) in cases) {
            val (expectedTab, expectedButton) = expected
            val notif = InAppNotification(
                id = 1001,
                title = "Tytuł ąęćłńóśźż",
                body = "Treść powiadomienia",
                channel = channel,
                timestampEpochMs = 1_700_000_000_000L,
                targetId = "item-42",
            )
            val xml = WindowsToastXml.buildToastXml(notif)
            val doc = factory.newDocumentBuilder().parse(xml.byteInputStream(Charsets.UTF_8))

            val toastEl = doc.documentElement
            assertEquals("toast", toastEl.tagName)
            assertEquals("protocol", toastEl.getAttribute("activationType"))
            assertEquals("polslhub://open?tab=$expectedTab&id=item-42", toastEl.getAttribute("launch"))

            val texts = doc.getElementsByTagName("text")
            assertEquals(2, texts.length)
            assertEquals("Tytuł ąęćłńóśźż", texts.item(0).textContent)
            assertEquals("Treść powiadomienia", texts.item(1).textContent)

            val actions = doc.getElementsByTagName("action")
            assertEquals(1, actions.length)
            val actionEl = actions.item(0).attributes
            assertEquals(expectedButton, actionEl.getNamedItem("content").nodeValue)
            assertEquals("protocol", actionEl.getNamedItem("activationType").nodeValue)
            assertEquals(
                "polslhub://open?tab=$expectedTab&id=item-42",
                actionEl.getNamedItem("arguments").nodeValue,
            )
        }
    }

    @Test
    fun trayHintToastOmitsActionButtonAndEscapesXmlCharacters() {
        val hint = InAppNotification(
            id = WindowsToastXml.TRAY_HINT_NOTIFICATION_ID,
            title = "PolslHub <działa> & \"chroni\" 'plan'\u0000\u0007",
            body = "A & B < C > D",
            channel = NotificationChannelKind.PLAN_CHANGES,
            timestampEpochMs = 1_000L,
        )
        val xml = WindowsToastXml.buildToastXml(hint)
        assertTrue(xml.contains("&lt;działa&gt; &amp; &quot;chroni&quot; &apos;plan&apos;"))
        assertFalse(xml.contains('\u0000'))
        assertFalse(xml.contains('\u0007'))

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(xml.byteInputStream(Charsets.UTF_8))
        assertEquals(0, doc.getElementsByTagName("action").length)
        assertEquals("PolslHub <działa> & \"chroni\" 'plan'", doc.getElementsByTagName("text").item(0).textContent)
        assertEquals("A & B < C > D", doc.getElementsByTagName("text").item(1).textContent)
    }

    @Test
    fun protocolUriParsesWhitelistedTabsAndRejectsUnsafeInputs() {
        val built = PolslHubProtocolUri.buildUri(AppDestination.DEADLINES, "moodle1:assign:99")
        val parsed = PolslHubProtocolUri.parse(built)
        assertEquals(ProtocolOpenTarget(AppDestination.DEADLINES, "moodle1:assign:99"), parsed)

        assertEquals(
            ProtocolOpenTarget(AppDestination.TIMETABLE, null),
            PolslHubProtocolUri.parse("polslhub://open?tab=plan"),
        )
        assertEquals(
            ProtocolOpenTarget(AppDestination.TIMETABLE, null),
            PolslHubProtocolUri.parse("polslhub://open?tab=timetable"),
        )
        assertEquals(
            ProtocolOpenTarget(AppDestination.GRADES, null),
            PolslHubProtocolUri.parse("POLSLHUB://OPEN?tab=grades"),
        )
        assertEquals(
            ProtocolOpenTarget(AppDestination.MAIL, "AAMkAGI2-_+=/1"),
            PolslHubProtocolUri.parse(PolslHubProtocolUri.buildUri(AppDestination.MAIL, "AAMkAGI2-_+=/1")),
        )

        // Malicious or malformed URIs must all return null.
        assertNull(PolslHubProtocolUri.parse(null))
        assertNull(PolslHubProtocolUri.parse(""))
        assertNull(PolslHubProtocolUri.parse("https://polslhub.pl/open?tab=plan"))
        assertNull(PolslHubProtocolUri.parse("javascript:alert(1)"))
        assertNull(PolslHubProtocolUri.parse("polslhub://evil?tab=plan"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open/../../cmd?tab=plan"))
        assertNull(PolslHubProtocolUri.parse("polslhub://user@open?tab=plan"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open:8080?tab=plan"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open?tab=unknown"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open?tab=plan&cmd=calc.exe"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open?tab=plan&id=foo%20bar"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open?tab=plan&id=%3Cscript%3E"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open?tab=plan\nopen"))
        assertNull(PolslHubProtocolUri.parse("polslhub://open?tab=plan&id=" + "a".repeat(200)))
    }

    @Test
    fun styleSelectionMatrixHandlesFocusVisibilityStyleAndPackaging() {
        // Unpackaged (Gradle) or non-Windows -> always in-app toast regardless of style/focus.
        for (style in DesktopNotificationStyle.entries) {
            assertEquals(
                WindowsNotificationDelivery.IN_APP_TOAST,
                WindowsToastManager.selectDelivery(
                    style = style,
                    windowVisible = false,
                    windowMinimized = false,
                    windowFocused = false,
                    isWindows = true,
                    isPackaged = false,
                ),
            )
            assertEquals(
                WindowsNotificationDelivery.IN_APP_TOAST,
                WindowsToastManager.selectDelivery(
                    style = style,
                    windowVisible = false,
                    windowMinimized = false,
                    windowFocused = false,
                    isWindows = false,
                    isPackaged = true,
                ),
            )
        }

        // AUTO when packaged on Windows:
        assertEquals(
            WindowsNotificationDelivery.IN_APP_TOAST,
            WindowsToastManager.selectDelivery(
                style = DesktopNotificationStyle.AUTO,
                windowVisible = true,
                windowMinimized = false,
                windowFocused = true,
                isWindows = true,
                isPackaged = true,
            ),
        )
        assertEquals(
            WindowsNotificationDelivery.NATIVE_WINDOWS,
            WindowsToastManager.selectDelivery(
                style = DesktopNotificationStyle.AUTO,
                windowVisible = true,
                windowMinimized = false,
                windowFocused = false,
                isWindows = true,
                isPackaged = true,
            ),
        )
        assertEquals(
            WindowsNotificationDelivery.NATIVE_WINDOWS,
            WindowsToastManager.selectDelivery(
                style = DesktopNotificationStyle.AUTO,
                windowVisible = true,
                windowMinimized = true,
                windowFocused = true,
                isWindows = true,
                isPackaged = true,
            ),
        )
        assertEquals(
            WindowsNotificationDelivery.NATIVE_WINDOWS,
            WindowsToastManager.selectDelivery(
                style = DesktopNotificationStyle.AUTO,
                windowVisible = false,
                windowMinimized = false,
                windowFocused = false,
                isWindows = true,
                isPackaged = true,
            ),
        )

        // SYSTEM when packaged on Windows -> always native even when focused & visible.
        assertEquals(
            WindowsNotificationDelivery.NATIVE_WINDOWS,
            WindowsToastManager.selectDelivery(
                style = DesktopNotificationStyle.SYSTEM,
                windowVisible = true,
                windowMinimized = false,
                windowFocused = true,
                isWindows = true,
                isPackaged = true,
            ),
        )

        // IN_APP when packaged on Windows -> always in-app even when hidden in tray.
        assertEquals(
            WindowsNotificationDelivery.IN_APP_TOAST,
            WindowsToastManager.selectDelivery(
                style = DesktopNotificationStyle.IN_APP,
                windowVisible = false,
                windowMinimized = false,
                windowFocused = false,
                isWindows = true,
                isPackaged = true,
            ),
        )
    }

    @Test
    fun singleInstanceProtocolForwardsOnlyValidUris() {
        assertEquals("show", SingleInstance.buildCommandForArgs(emptyArray()))
        assertEquals("show", SingleInstance.buildCommandForArgs(arrayOf("--minimized", "https://evil.com")))
        assertEquals(
            "open polslhub://open?tab=grades",
            SingleInstance.buildCommandForArgs(arrayOf("polslhub://open?tab=grades")),
        )

        assertEquals(SingleInstanceCommand.Show, SingleInstance.parseCommandLine("show"))
        assertEquals(
            SingleInstanceCommand.Open(ProtocolOpenTarget(AppDestination.MAIL, "msg-7")),
            SingleInstance.parseCommandLine("open polslhub://open?tab=mail&id=msg-7"),
        )
        assertNull(SingleInstance.parseCommandLine("open javascript:alert(1)"))
        assertNull(SingleInstance.parseCommandLine("open polslhub://open?tab=invalid"))
        assertNull(SingleInstance.parseCommandLine("exec calc"))
    }

    @Test
    fun registersHkcuAumidAndProtocolOnlyWhenPackaged() {
        val tempDir = Files.createTempDirectory("polslhub-toast-test-").toFile()
        try {
            val iconFile = File(tempDir, "toast-icon.png")
            val calls = mutableListOf<Triple<String, String?, String>>()
            val fakeRegistry = object : WindowsRegistryWriter {
                override fun ensureKey(subKey: String) = Unit
                override fun setStringValue(subKey: String, valueName: String?, value: String) {
                    calls += Triple(subKey, valueName, value)
                }
            }

            // Unpackaged (null or java.exe) must not register anything.
            assertFalse(
                WindowsToastManager.registerIfPackaged(
                    variant = AppIconVariant.DEFAULT,
                    jpackageAppPath = null,
                    iconFile = iconFile,
                    registryWriter = fakeRegistry,
                    isWindows = true,
                ),
            )
            assertFalse(
                WindowsToastManager.registerIfPackaged(
                    variant = AppIconVariant.DEFAULT,
                    jpackageAppPath = """C:\Java\bin\javaw.exe""",
                    iconFile = iconFile,
                    registryWriter = fakeRegistry,
                    isWindows = true,
                ),
            )
            assertTrue(calls.isEmpty())

            // Packaged app registers AUMID + protocol + writes icon PNG.
            assertTrue(
                WindowsToastManager.registerIfPackaged(
                    variant = AppIconVariant.EMERALD,
                    jpackageAppPath = """C:\Program Files\PolslHub\PolslHub.exe""",
                    iconFile = iconFile,
                    registryWriter = fakeRegistry,
                    isWindows = true,
                ),
            )
            assertTrue(iconFile.isFile && iconFile.length() > 100)
            assertTrue(Triple(WindowsToastManager.HKCU_AUMID_KEY, "DisplayName", "PolslHub") in calls)
            assertTrue(Triple(WindowsToastManager.HKCU_AUMID_KEY, "IconUri", iconFile.absolutePath) in calls)
            assertTrue(Triple(WindowsToastManager.HKCU_PROTOCOL_KEY, null, "URL:PolslHub Protocol") in calls)
            assertTrue(Triple(WindowsToastManager.HKCU_PROTOCOL_KEY, "URL Protocol", "") in calls)
            assertTrue(
                Triple(
                    WindowsToastManager.HKCU_PROTOCOL_COMMAND_KEY,
                    null,
                    "\"C:\\Program Files\\PolslHub\\PolslHub.exe\" \"%1\"",
                ) in calls,
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun powerShellCommandTargetsWindowsPowerShell51AndNotificationPreferencesRoundTrip() {
        val cmd = WindowsToastManager.buildPowerShellCommand()
        assertEquals("powershell.exe", cmd.first())
        assertTrue("-NoProfile" in cmd)
        assertTrue("-NonInteractive" in cmd)
        assertTrue(cmd.last().contains("CreateToastNotifier('pl.polslhub.PolslHub')"))
        assertTrue(cmd.last().contains("\$b64"))
        assertTrue(cmd.last().contains("FromBase64String"))

        val prefs = NotificationPreferences(desktopStyle = DesktopNotificationStyle.SYSTEM)
        assertEquals(prefs, NotificationPreferences.parse(prefs.serialize()))
        val inAppPrefs = NotificationPreferences(desktopStyle = DesktopNotificationStyle.IN_APP)
        assertEquals(inAppPrefs, NotificationPreferences.parse(inAppPrefs.serialize()))
        assertEquals(
            DesktopNotificationStyle.AUTO,
            NotificationPreferences.parse("style=bogus").desktopStyle,
        )
        assertNotNull(DesktopNotificationStyle.entries.find { it.label == "Automatycznie" })
    }
}
