package pl.polslhub.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProcessRunnerTest {

    @Test
    fun capturesOutputFromFastProcess() {
        val cmd = if (DesktopOs.isWindows) {
            listOf("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", "Write-Output 'ok-marker'")
        } else {
            listOf("sh", "-c", "echo ok-marker")
        }
        val result = runProcessWithTimeout(cmd, timeoutSeconds = 5L)
        assertFalse(result.timedOut)
        assertEquals(0, result.exitCode)
        assertTrue(result.output.contains("ok-marker"))
    }

    @Test
    fun killsHangingProcessAfterTimeout() {
        val cmd = if (DesktopOs.isWindows) {
            listOf("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", "Start-Sleep -Seconds 30")
        } else {
            listOf("sh", "-c", "sleep 30")
        }
        val startMs = System.currentTimeMillis()
        val result = runProcessWithTimeout(cmd, timeoutSeconds = 1L)
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue(result.timedOut)
        assertEquals(-1, result.exitCode)
        assertTrue(elapsedMs < 10_000L, "Expected timeout kill well under 10s, took ${elapsedMs}ms")
    }

    @Test
    fun windowsUpdateAndBrowserLaunchersAvoidCmdAndPassValuesViaEnv() {
        val trickyMsi = """C:\Temp\a & b's %TEMP% ${'$'}1\PolslHub.msi"""
        val trickyExe = """C:\Program Files\Polsl & Hub's\PolslHub.exe"""
        val updatePb = DesktopUpdateInstaller.buildUpdateProcessBuilder(trickyMsi, trickyExe)
        assertFalse(updatePb.command().first().equals("cmd", ignoreCase = true))
        assertFalse(updatePb.command().first().equals("cmd.exe", ignoreCase = true))
        assertTrue(updatePb.command().none { it.contains(trickyMsi) || it.contains(trickyExe) })
        assertEquals(trickyMsi, updatePb.environment()["POLSLHUB_MSI_PATH"])
        assertEquals(trickyExe, updatePb.environment()["POLSLHUB_LAUNCHER_PATH"])

        val noLauncherPb = DesktopUpdateInstaller.buildUpdateProcessBuilder(trickyMsi, null)
        assertTrue("POLSLHUB_LAUNCHER_PATH" !in noLauncherPb.environment())

        val trickyUrl = "https://example.com/a?x=1&y=2%203&z='q'"
        val urlPb = DesktopPlatformBridge.buildWindowsOpenUrlProcessBuilder(trickyUrl)
        assertFalse(urlPb.command().first().equals("cmd", ignoreCase = true))
        assertFalse(urlPb.command().first().equals("cmd.exe", ignoreCase = true))
        assertTrue(urlPb.command().none { it.contains(trickyUrl) })
        assertEquals(trickyUrl, urlPb.environment()["POLSLHUB_OPEN_URL"])
    }
}
