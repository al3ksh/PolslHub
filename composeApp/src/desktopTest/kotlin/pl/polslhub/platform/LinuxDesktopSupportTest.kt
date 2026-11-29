package pl.polslhub.platform

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LinuxDesktopSupportTest {

    private val tempDirs = mutableListOf<Path>()

    @AfterTest
    fun cleanup() {
        for (dir in tempDirs) {
            runCatching { dir.toFile().deleteRecursively() }
        }
        tempDirs.clear()
    }

    @Test
    fun detectsLinuxWaylandFromEnvForHyprlandAndOmarchy() {
        assertTrue(DesktopOs.isLinuxWayland(linux = true, waylandDisplay = "wayland-1", xdgSessionType = null))
        assertTrue(DesktopOs.isLinuxWayland(linux = true, waylandDisplay = null, xdgSessionType = "wayland"))
        assertFalse(DesktopOs.isLinuxWayland(linux = true, waylandDisplay = "", xdgSessionType = "x11"))
        assertFalse(DesktopOs.isLinuxWayland(linux = false, waylandDisplay = "wayland-1", xdgSessionType = "wayland"))
    }

    @Test
    fun buildsValidXdgAutostartPathAndDesktopEntry() {
        val defaultPath = DesktopAutostart.linuxAutostartFile(xdgConfigHome = null, userHome = "/home/alex")
        assertTrue(defaultPath.toString().replace('\\', '/').endsWith("/home/alex/.config/autostart/polslhub.desktop"))

        val customPath = DesktopAutostart.linuxAutostartFile(xdgConfigHome = "/home/alex/.xdg", userHome = "/home/alex")
        assertTrue(customPath.toString().replace('\\', '/').endsWith("/home/alex/.xdg/autostart/polslhub.desktop"))

        val withTray = DesktopAutostart.buildLinuxDesktopEntry("/opt/polslhub/bin/PolslHub", startMinimized = true)
        assertTrue(withTray.contains("[Desktop Entry]"))
        assertTrue(withTray.contains("""Exec="/opt/polslhub/bin/PolslHub" --minimized"""))
        assertTrue(withTray.contains("X-GNOME-Autostart-enabled=true"))

        val withoutTray = DesktopAutostart.buildLinuxDesktopEntry("/opt/polslhub/bin/PolslHub", startMinimized = false)
        assertTrue(withoutTray.contains("""Exec="/opt/polslhub/bin/PolslHub""""))
        assertFalse(withoutTray.contains("--minimized"))

        assertEquals("/opt/polslhub/bin/PolslHub", DesktopAutostart.resolveLinuxExecutablePath("/opt/polslhub/bin/PolslHub"))
        assertNull(DesktopAutostart.resolveLinuxExecutablePath("/usr/lib/jvm/java-21/bin/java"))
        assertNull(DesktopAutostart.resolveLinuxExecutablePath("   "))
    }

    @Test
    fun buildsSafeLinuxNotifySendAndGdbusCommands() {
        val cmd = DesktopPlatformBridge.buildLinuxNotifySendCommand("-Zmiana w planie", "Sala 4001")
        assertEquals("notify-send", cmd.first())
        val sepIdx = cmd.indexOf("--")
        assertTrue(sepIdx > 0, "Expected '--' flag terminator before user text")
        assertEquals("-Zmiana w planie", cmd[sepIdx + 1])
        assertEquals("Sala 4001", cmd[sepIdx + 2])

        val gdbus = DesktopPlatformBridge.buildLinuxGdbusNotifyCommand("Nowa ocena", "5.0")
        assertEquals("gdbus", gdbus.first())
        assertTrue(gdbus.contains("org.freedesktop.Notifications.Notify"))
        assertTrue(gdbus.contains("Nowa ocena"))
    }

    @Test
    fun localAesGcmProtectorFallbackWorksWithoutSecretServiceOrDpapi() = runBlocking {
        val tempDir = Files.createTempDirectory("polslhub-linux-vault-")
        tempDirs.add(tempDir)
        val fallbackFile = tempDir.resolve("secrets.enc.json")
        val keyFile = tempDir.resolve(".vault.key")

        val unavailableSecretService = object : KeyringClient {
            override fun getPassword(service: String, account: String): String? =
                error("No org.freedesktop.secrets daemon")

            override fun setPassword(service: String, account: String, password: String) =
                error("No org.freedesktop.secrets daemon")

            override fun deletePassword(service: String, account: String) =
                error("No org.freedesktop.secrets daemon")
        }

        val store = DesktopSecretStore(
            serviceName = "PolslHubTest-Linux-${UUID.randomUUID()}",
            fallbackFile = fallbackFile,
            keyringClient = unavailableSecretService,
            dpapiProtector = LocalAesGcmProtector(keyFile),
        )

        val secret = "oauth-secret-linux-hyprland-999"
        store.put("usos_token", secret)

        assertTrue(Files.isRegularFile(fallbackFile))
        assertTrue(Files.isRegularFile(keyFile))
        assertFalse(Files.readString(fallbackFile, Charsets.UTF_8).contains(secret))
        assertEquals(secret, store.get("usos_token"))

        // Re-opening store reads the same key file and decrypts cleanly
        val reopened = DesktopSecretStore(
            serviceName = "PolslHubTest-Linux-${UUID.randomUUID()}",
            fallbackFile = fallbackFile,
            keyringClient = unavailableSecretService,
            dpapiProtector = LocalAesGcmProtector(keyFile),
        )
        assertEquals(secret, reopened.get("usos_token"))

        reopened.delete("usos_token")
        assertNull(reopened.get("usos_token"))
    }

    @Test
    fun resolvesXdgConfigPathForLinuxFallbackSecrets() {
        val linuxDefault = DesktopSecretStore.defaultFallbackFileFor(
            isWindows = false,
            isMac = false,
            appData = null,
            xdgConfigHome = null,
            userHome = "/home/alex",
        )
        assertTrue(linuxDefault.toString().replace('\\', '/').endsWith("/home/alex/.config/PolslHub/secrets.enc.json"))

        val linuxXdg = DesktopSecretStore.defaultFallbackFileFor(
            isWindows = false,
            isMac = false,
            appData = null,
            xdgConfigHome = "/home/alex/.cfg",
            userHome = "/home/alex",
        )
        assertTrue(linuxXdg.toString().replace('\\', '/').endsWith("/home/alex/.cfg/PolslHub/secrets.enc.json"))
    }
}
