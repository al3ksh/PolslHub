package pl.polslhub.platform

/**
 * Saves and optionally opens exported or downloaded files (e.g., Moodle resources, ICS exports).
 */
interface FileSaver {
    suspend fun saveAndOpenFile(
        filename: String,
        bytes: ByteArray,
        mimeType: String? = null,
    ): Boolean

    /**
     * Saves [bytes] straight into the user's Downloads folder (no dialog, never overwrites an
     * existing file) and returns where it landed, or null when saving is unsupported or failed.
     */
    suspend fun saveToDownloads(
        filename: String,
        bytes: ByteArray,
        mimeType: String? = null,
    ): SavedDownload? = null

    /** Shows the saved file in the system file manager (Explorer selects it). */
    fun revealDownload(saved: SavedDownload): Boolean = false

    /** Opens the saved file with the system's default app. */
    fun openDownload(saved: SavedDownload): Boolean = false
}

/** Result of [FileSaver.saveToDownloads]. [location] is a file path (desktop) or a content Uri string (Android). */
data class SavedDownload(
    val displayName: String,
    val location: String,
    val mimeType: String? = null,
)

/**
 * Returns [desired] if [exists] says it is free, otherwise "name (1).ext", "name (2).ext", ...
 * Only the last extension is split off, so "a.tar.gz" becomes "a.tar (1).gz".
 */
fun uniqueFileName(desired: String, exists: (String) -> Boolean): String {
    if (!exists(desired)) return desired
    val dot = desired.lastIndexOf('.')
    val hasExt = dot > 0
    val stem = if (hasExt) desired.substring(0, dot) else desired
    val ext = if (hasExt) desired.substring(dot) else ""
    var n = 1
    while (true) {
        val candidate = "$stem ($n)$ext"
        if (!exists(candidate)) return candidate
        n++
    }
}
