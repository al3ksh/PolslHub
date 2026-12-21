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
}
