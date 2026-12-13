package pl.polslhub.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DownloadsFolderTest {
    private val env = mapOf("USERPROFILE" to "C:\\Users\\Ola")

    @Test fun expandsEnvCaseInsensitively() =
        assertEquals("C:\\Users\\Ola\\Downloads", DownloadsFolder.expandEnv("%userprofile%\\Downloads", env))

    @Test fun unknownVariableStays() =
        assertEquals("%FOO%\\x", DownloadsFolder.expandEnv("%FOO%\\x", env))

    @Test fun parsesRegOutput() {
        val out = "\r\nHKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\User Shell Folders\r\n" +
            "    {374DE290-123F-4565-9164-39C4925E467B}    REG_EXPAND_SZ    D:\\Moje Pobrane\r\n"
        assertEquals("D:\\Moje Pobrane", DownloadsFolder.parseRegQueryValue(out))
    }

    @Test fun parseRegGarbageIsNull() = assertNull(DownloadsFolder.parseRegQueryValue("ERROR: not found"))

    @Test fun prefersRedirectedKnownFolder() {
        val r = DownloadsFolder.resolve("D:\\Pobrane", env, "C:\\Users\\Ola") { true }
        assertEquals("D:\\Pobrane", r)
    }

    @Test fun expandsRegistryValueWithUserprofile() {
        val r = DownloadsFolder.resolve("%USERPROFILE%\\Downloads", env, "C:\\x") { true }
        assertEquals("C:\\Users\\Ola\\Downloads", r)
    }

    @Test fun skipsMissingDirectoryFallsBackToUserProfile() {
        val r = DownloadsFolder.resolve("D:\\Gone", env, "C:\\home") { it.startsWith("C:\\Users") }
        assertEquals("C:\\Users\\Ola\\Downloads", r.replace('/', '\\'))
    }

    @Test fun fallsBackToUserHomeWithoutEnv() {
        val r = DownloadsFolder.resolve(null, emptyMap(), "/home/ola") { false }
        assertEquals("/home/ola/Downloads".replace('/', java.io.File.separatorChar), r)
    }

    @Test fun safeFileNameKeepsPolishLettersAndStripsReserved() {
        assertEquals("Instrukcja ćw 9.pdf", DownloadsFolder.safeFileName("Instrukcja ćw 9.pdf"))
        assertEquals("a_b_c.pdf", DownloadsFolder.safeFileName("a:b?c.pdf"))
        assertEquals("x.pdf", DownloadsFolder.safeFileName("../../x.pdf"))
        assertEquals("plik", DownloadsFolder.safeFileName(".."))
    }
}
