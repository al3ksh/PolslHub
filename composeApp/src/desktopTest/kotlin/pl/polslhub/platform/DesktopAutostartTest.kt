package pl.polslhub.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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
}
