package pl.polslhub.platform

import androidx.compose.ui.graphics.ImageBitmap

/**
 * A PDF opened for in-app viewing. Rendering is serialised internally; [close] waits for an
 * in-flight render, so call it off the main thread.
 */
interface PdfDocument : AutoCloseable {
    val pageCount: Int

    /** Page height divided by page width (used to lay pages out before they are rendered). */
    fun pageAspectRatio(index: Int): Float

    /** Renders [index] to a bitmap [widthPx] pixels wide, on a background thread. */
    suspend fun renderPage(index: Int, widthPx: Int): ImageBitmap
}

/** Opens [bytes] as a PDF; throws if the data is not a readable PDF. Call off the main thread. */
expect fun openPdfDocument(bytes: ByteArray): PdfDocument

/** Cheap check used to decide whether a downloaded file can go to the in-app viewer. */
fun looksLikePdf(fileName: String?, mimeType: String?, bytes: ByteArray): Boolean {
    val magic = bytes.size >= 5 &&
        bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
        bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte() && bytes[4] == '-'.code.toByte()
    if (magic) return true
    return mimeType.equals("application/pdf", ignoreCase = true) && bytes.isNotEmpty() &&
        fileName.orEmpty().endsWith(".pdf", ignoreCase = true)
}
