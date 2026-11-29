package pl.polslhub.update

/** Writable target for a downloaded update file; computes SHA-256 while streaming. */
interface UpdateSink {
    val path: String
    fun write(buffer: ByteArray, offset: Int, length: Int)

    /** Flushes and closes the file. Must be called before [sha256Hex] or install. */
    fun close()
    fun sha256Hex(): String
    fun delete()
}

sealed interface InstallOutcome {
    /** Installer started (app may be about to exit / system dialog shown). */
    data object Started : InstallOutcome

    /** User must grant a permission first; [message] explains it. Retrying afterwards is expected. */
    data class NeedsPermission(val message: String) : InstallOutcome
    data class Failed(val message: String) : InstallOutcome
}

/**
 * Platform side of the in-app updater. Implemented by the platform bridges
 * (Windows: msiexec, Android: PackageInstaller, Linux: no self-install).
 */
interface UpdateInstaller {
    /** File extension of the asset this platform can install itself (".msi", ".apk"); null = open the release page. */
    val installExtension: String?

    fun createSink(fileName: String): UpdateSink

    /** Hands the verified file to the OS installer. */
    fun install(path: String): InstallOutcome
}
