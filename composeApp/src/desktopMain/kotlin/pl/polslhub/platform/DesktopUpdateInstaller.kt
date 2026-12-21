package pl.polslhub.platform

import pl.polslhub.update.InstallOutcome
import pl.polslhub.update.UpdateInstaller
import pl.polslhub.update.UpdateSink
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.swing.SwingUtilities

/** File sink in the temp dir hashing bytes while writing. */
internal class FileUpdateSink(private val file: File) : UpdateSink {
    private val digest = MessageDigest.getInstance("SHA-256")
    private val out = FileOutputStream(file)
    private var closed = false

    override val path: String get() = file.absolutePath

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        out.write(buffer, offset, length)
        digest.update(buffer, offset, length)
    }

    override fun close() {
        if (closed) return
        closed = true
        out.flush()
        out.close()
    }

    override fun sha256Hex(): String = digest.clone().let { d ->
        (d as MessageDigest).digest().joinToString("") { "%02x".format(it) }
    }

    override fun delete() {
        runCatching { file.delete() }
    }
}

/**
 * Windows: downloads the .msi and runs `msiexec /i ... /passive`, then asks the app to exit so files are not locked;
 * a small script waits for the installer and starts the updated app again.
 * Other systems: no self-install (the UI opens the release page).
 */
internal class DesktopUpdateInstaller(
    /** Invoked (on the EDT) after the installer process started. */
    private val onExitRequested: () -> Unit,
) : UpdateInstaller {

    private val isWindows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

    override val installExtension: String? = if (isWindows) ".msi" else null

    override fun createSink(fileName: String): UpdateSink {
        val dir = File(System.getProperty("java.io.tmpdir"), "PolslHub-updates")
        dir.mkdirs()
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return FileUpdateSink(File(dir, safe))
    }

    override fun install(path: String): InstallOutcome {
        if (!isWindows) return InstallOutcome.Failed("Instalacja automatyczna jest dostępna tylko w systemie Windows.")
        return try {
            startInstallerAndRelaunch(path)
            SingleInstance.release()
            SwingUtilities.invokeLater { onExitRequested() }
            InstallOutcome.Started
        } catch (t: Throwable) {
            InstallOutcome.Failed("Nie udało się uruchomić instalatora: ${t.message ?: "nieznany błąd"}")
        }
    }

    /**
     * Runs msiexec and relaunches the app via a detached PowerShell process with paths passed
     * through environment variables so spaces and shell metacharacters are never interpreted.
     */
    private fun startInstallerAndRelaunch(msiPath: String) {
        val launcher = System.getProperty("jpackage.app-path")?.takeIf { File(it).isFile }
        buildUpdateProcessBuilder(msiPath, launcher).start()
    }

    internal companion object {
        internal fun buildUpdateProcessBuilder(msiPath: String, launcherPath: String?): ProcessBuilder {
            val command = buildString {
                append("Start-Process -Wait -FilePath 'msiexec.exe' -ArgumentList '/i', ")
                append("('\"' + \$env:POLSLHUB_MSI_PATH + '\"'), '/passive'")
                if (launcherPath != null) {
                    append("; Start-Process -FilePath \$env:POLSLHUB_LAUNCHER_PATH")
                }
            }
            return ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-WindowStyle",
                "Hidden",
                "-ExecutionPolicy",
                "Bypass",
                "-Command",
                command,
            ).apply {
                environment()["POLSLHUB_MSI_PATH"] = msiPath
                if (launcherPath != null) {
                    environment()["POLSLHUB_LAUNCHER_PATH"] = launcherPath
                } else {
                    environment().remove("POLSLHUB_LAUNCHER_PATH")
                }
            }
        }
    }
}
