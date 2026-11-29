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
}
