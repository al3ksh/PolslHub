package pl.polslhub.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopAutostartTest {

    @Test
    fun resolvesPackagedExeAndRejectsDevJavaAndNonExe() {
        assertEquals(
            """C:\Program Files\PolslHub\PolslHub.exe""",
            DesktopAutostart.resolveExecutablePath("""C:\Program Files\PolslHub\PolslHub.exe"""),
        )
        assertNull(DesktopAutostart.resolveExecutablePath("""C:\Program Files\Android\Android Studio\jbr\bin\java.exe"""))
        assertNull(DesktopAutostart.resolveExecutablePath("""C:\Program Files\Java\jdk-21\bin\javaw.exe"""))
        assertNull(DesktopAutostart.resolveExecutablePath("/usr/bin/java"))
        assertNull(DesktopAutostart.resolveExecutablePath("   "))
        assertNull(DesktopAutostart.resolveExecutablePath(null))
    }

    @Test
    fun resolvesInstalledLauncherFromJpackageAppPathProperty() {
        assertEquals(
            """C:\Program Files\PolslHub\PolslHub.exe""",
            DesktopAutostart.resolveInstalledLauncherPath("""C:\Program Files\PolslHub\PolslHub.exe"""),
        )
        assertNull(DesktopAutostart.resolveInstalledLauncherPath(null))
        assertNull(DesktopAutostart.resolveInstalledLauncherPath(" "))
        assertNull(DesktopAutostart.resolveInstalledLauncherPath("""C:\Java\bin\javaw.exe"""))
    }

    @Test
    fun buildsExpectedRegCommandsForHkcuRunKey() {
        assertEquals(
            listOf("reg", "query", """HKCU\Software\Microsoft\Windows\CurrentVersion\Run""", "/v", "PolslHub"),
            DesktopAutostart.buildRegQueryCommand(),
        )
        assertEquals(
            listOf(
                "reg",
                "add",
                """HKCU\Software\Microsoft\Windows\CurrentVersion\Run""",
                "/v",
                "PolslHub",
                "/t",
                "REG_SZ",
                "/d",
                """\"C:\Program Files\PolslHub\PolslHub.exe\" --minimized""",
                "/f",
            ),
            DesktopAutostart.buildRegAddCommand("""C:\Program Files\PolslHub\PolslHub.exe"""),
        )
        assertEquals(
            listOf("reg", "delete", """HKCU\Software\Microsoft\Windows\CurrentVersion\Run""", "/v", "PolslHub", "/f"),
            DesktopAutostart.buildRegDeleteCommand(),
        )
    }

    @Test
    fun readsAndUpdatesRegistryStateViaRegCommands() {
        var present = false
        val recorded = mutableListOf<List<String>>()
        val fakeRunner: (List<String>) -> Pair<Int, String> = { cmd ->
            recorded += cmd
            when (cmd[1]) {
                "query" -> if (present) {
                    0 to "HKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Run\n    PolslHub    REG_SZ    \"C:\\Program Files\\PolslHub\\PolslHub.exe\" --minimized"
                } else {
                    1 to "ERROR: The system was unable to find the specified registry key or value."
                }
                "add" -> {
                    present = true
                    0 to "The operation completed successfully."
                }
                "delete" -> {
                    present = false
                    0 to "The operation completed successfully."
                }
                else -> 1 to ""
            }
        }

        assertFalse(DesktopAutostart.isWindowsAutostartEnabled(fakeRunner))
        assertFalse(DesktopAutostart.setWindowsAutostart(true, launcherPath = null, runner = fakeRunner))
        assertFalse(present)

        assertTrue(
            DesktopAutostart.setWindowsAutostart(
                enabled = true,
                launcherPath = """C:\Program Files\PolslHub\PolslHub.exe""",
                runner = fakeRunner,
            ),
        )
        assertTrue(DesktopAutostart.isWindowsAutostartEnabled(fakeRunner))

        assertTrue(DesktopAutostart.setWindowsAutostart(enabled = false, runner = fakeRunner))
        assertFalse(DesktopAutostart.isWindowsAutostartEnabled(fakeRunner))
        assertTrue(recorded.any { it[1] == "add" })
        assertTrue(recorded.any { it[1] == "delete" })
    }
}
